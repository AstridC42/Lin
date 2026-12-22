/*
 * Copyright 2026 The Yoru Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.lin.agent.core.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What came of trying to read a document. */
sealed interface DocRead {
  data class Ok(val name: String, val text: String) : DocRead

  /** [why] is for the user and for the model, so it says what to do rather than what failed. */
  data class Failed(val why: String) : DocRead
}

/**
 * Reads documents the user has pointed at.
 *
 * Nothing is copied. A document stays where its owner put it and is read through its URI each
 * time, which keeps one copy of somebody's contract on their phone rather than two - and means
 * deleting it in their file manager actually deletes it.
 *
 * All of it off the main thread. A fifty-page PDF takes seconds to extract, and a document is
 * always opened in response to a tap.
 */
class Documents(private val context: Context) {

  /**
   * The text of a document, or why not.
   *
   * [forReading] is applied here rather than left to the caller, because every caller is about
   * to put this in front of a model with a few thousand tokens of context, and one that forgot
   * would fail as "the model is broken" rather than "your file is long".
   */
  suspend fun read(uri: Uri): DocRead =
    withContext(Dispatchers.IO) {
      val name = nameOf(uri)
      try {
        when (val kind = kindOf(name, context.contentResolver.getType(uri))) {
          DocKind.TEXT -> DocRead.Ok(name, forReading(tidy(readBytes(uri).decodeToString())))
          DocKind.DOCX -> DocRead.Ok(name, forReading(textFromDocx(readBytes(uri))))
          DocKind.PDF -> DocRead.Ok(name, forReading(textFromPdf(uri)))
          DocKind.UNKNOWN ->
            DocRead.Failed(
              "\"$name\" is not a kind of document this can read. It reads PDF, Word (.docx) " +
                "and plain text. An older .doc has to be saved as .docx first."
            ).also { Log.i(TAG, "Not readable: $name ($kind)") }
        }
      } catch (e: TooBig) {
        // Said plainly, because "damaged or password-protected" is the wrong advice for a file
        // that is simply enormous, and the person can do something about this one.
        Log.i(TAG, "Too big to read: $name (${e.message})")
        DocRead.Failed(
          "\"$name\" is too big for Yoru to read on a phone. ${e.message}"
        )
      } catch (e: SecurityException) {
        // The persisted permission went away: the file was moved, or the app that shared it was
        // uninstalled. Worth distinguishing, because the fix is to add it again.
        Log.w(TAG, "No longer permitted to read $name", e)
        DocRead.Failed("Yoru can no longer open \"$name\". Add it again to read it.")
      } catch (e: Throwable) {
        Log.w(TAG, "Could not read $name", e)
        DocRead.Failed("\"$name\" could not be read. It may be damaged or password-protected.")
      }
    }

  /** The display name a provider gives, falling back to the last path segment. */
  fun nameOf(uri: Uri): String {
    val queried =
      runCatching {
          context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
          }
        }
        .getOrNull()
    return queried?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/')
      ?: "document"
  }

  /**
   * The file's bytes, up to a limit.
   *
   * The limit is the point: this used to be `readBytes()`, which reads whatever it is given.
   * A document arrives from outside - shared from a mail attachment, picked from a file
   * manager - and "a document" can be a two gigabyte scan that ends the process before any of
   * this code gets a say. What is read here is going to be cut to a few thousand characters
   * for a model anyway, so a cap costs nothing that was ever used.
   */
  private fun readBytes(uri: Uri): ByteArray =
    context.contentResolver.openInputStream(uri)?.use { stream ->
      readAtMost(stream, MOST_FILE_BYTES)
        ?: throw TooBig("Documents up to ${MOST_FILE_BYTES / (1 shl 20)} MB can be read.")
    } ?: throw IllegalStateException("No stream for $uri")

  /**
   * The text of a .docx, which is a zip with the prose in one entry.
   *
   * Streamed rather than unpacked to disk. The entry is found by name while scanning, so a
   * document with a hundred embedded images never has them read.
   */
  private fun textFromDocx(bytes: ByteArray): String {
    ZipInputStream(bytes.inputStream()).use { zip ->
      while (true) {
        val entry = zip.nextEntry ?: break
        // Capped as it comes out, not after. A .docx is a zip, and a zip entry's size is
        // whatever it decompresses to: a 40 kB file can hold a gigabyte of the same byte
        // repeated, which is an old trick and still ends a process.
        if (entry.name == DOCX_BODY) return textFromDocxXml(unpacked(zip).decodeToString())
      }
    }
    // A zip with no document.xml is not a Word file, whatever it is called.
    throw IllegalStateException("No $DOCX_BODY in the archive")
  }

  /** One zip entry, up to the cap. See the call site for why the cap is there. */
  private fun unpacked(zip: ZipInputStream): ByteArray =
    readAtMost(zip, MOST_BODY_BYTES)
      ?: throw TooBig("The text inside a Word file can be up to ${MOST_BODY_BYTES / (1 shl 20)} MB.")

  private fun textFromPdf(uri: Uri): String {
    // Needed once per process before PdfBox will touch a font. Idempotent, and cheap after the
    // first call, so it is done here rather than in an initialiser that a worker might skip.
    PDFBoxResourceLoader.init(context)
    return context.contentResolver.openInputStream(uri)?.use { stream ->
      PDDocument.load(stream).use { document ->
        if (document.isEncrypted) {
          throw IllegalStateException("Encrypted")
        }
        // Only as many pages as could possibly survive forReading's few thousand characters.
        // Without this, a PDF with ten thousand pages - or a malformed one that claims to
        // have them - is extracted in full before a word of it is used, which on a phone is a
        // minute of a frozen worker and a good chance of running out of memory. PdfBox's
        // Android port is pinned to the newest release there is, which is from 2023 and
        // behind upstream's own hardening, so the caller does the hardening.
        tidy(PDFTextStripper().apply { endPage = MOST_PAGES }.getText(document))
      }
    } ?: throw IllegalStateException("No stream for $uri")
  }

  /** Where Yoru's own documents live: its files, not the user's. */
  fun writtenDirectory(): File =
    File(context.filesDir, WRITTEN).also { if (!it.exists()) it.mkdirs() }

  /** A document that is too large to read on a phone, said in words the person will see. */
  private class TooBig(message: String) : IllegalStateException(message)

  private companion object {
    const val TAG = "LinDocuments"
    const val DOCX_BODY = "word/document.xml"

    /** The most that is read from a file, and from the prose inside a Word file. */
    const val MOST_FILE_BYTES = 64 shl 20
    const val MOST_BODY_BYTES = 16 shl 20

    /** Comfortably more pages than eight thousand characters of text can come from. */
    const val MOST_PAGES = 400
    const val WRITTEN = "documents"
  }
}

/**
 * Everything the stream has, or null if that is more than [most] bytes.
 *
 * Null rather than a truncated answer on purpose: half a Word file's XML is not a shorter Word
 * file, it is a parse error, and half a PDF is not a document. The caller says what to tell
 * the person instead.
 *
 * It reads one buffer past the cap before giving up, which is how it can tell "exactly at the
 * cap" from "over it" without asking the stream how long it is - a zip entry cannot answer
 * that honestly, which is the whole reason this function exists.
 */
internal fun readAtMost(stream: java.io.InputStream, most: Int): ByteArray? {
  val out = java.io.ByteArrayOutputStream()
  val buffer = ByteArray(1 shl 16)
  while (out.size() <= most) {
    val count = stream.read(buffer)
    if (count < 0) return out.toByteArray()
    out.write(buffer, 0, count)
  }
  return null
}
