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

package com.lin.agent.notes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.lin.agent.core.notes.NoteInfo
import com.lin.agent.core.notes.NoteStore
import com.lin.agent.core.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The folder the user chose for Yoru's notes, reached through Android's folder access.
 *
 * Yoru holds no storage permission. The user picked one folder in Android's own picker, and the
 * permission Android keeps for that folder and everything under it is all Yoru has: it cannot
 * see the rest of the phone, and nothing here walks up out of the folder. Only Markdown files
 * are listed, folders whose names start with a dot (Obsidian's own `.obsidian` and `.trash`) are
 * skipped, and nothing is ever deleted - the one delete is of a note that was just made and
 * could not be written to.
 */
@Singleton
class NotesFolder
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val settings: SettingsRepository,
) : NoteStore {

  private val resolver
    get() = context.contentResolver

  /** The chosen folder, or null if there is none. */
  private suspend fun tree(): Uri? =
    runCatching { settings.notesFolder.first() }.getOrDefault("").takeIf { it.isNotBlank() }?.let(Uri::parse)

  override suspend fun problem(): String? {
    val tree = tree() ?: return "No notes folder is chosen. The user picks one in Settings, under Data."
    if (!hasAccess(context, tree)) {
      return "Yoru no longer has access to the notes folder (it was moved, or settings came from another phone). " +
        "The user chooses it again in Settings, under Data."
    }
    return null
  }

  override suspend fun list(): List<NoteInfo>? =
    withContext(Dispatchers.IO) {
      val tree = tree() ?: return@withContext null
      runCatching {
          val found = mutableListOf<NoteInfo>()
          // Breadth first, so a vault with a deep tree still lists its top notes first.
          val queue = ArrayDeque<Triple<String, String, Int>>()
          queue.add(Triple(DocumentsContract.getTreeDocumentId(tree), "", 0))
          while (queue.isNotEmpty() && found.size < MOST_NOTES) {
            val (folderId, prefix, depth) = queue.removeFirst()
            for (child in children(tree, folderId)) {
              when {
                child.name.startsWith(".") -> Unit
                child.isFolder -> if (depth < MOST_DEPTH) queue.add(Triple(child.id, prefix + child.name + "/", depth + 1))
                child.name.endsWith(".md", ignoreCase = true) ->
                  found.add(NoteInfo(child.id, prefix + child.name, child.modified, child.size))
              }
            }
          }
          found.toList()
        }
        .onFailure { Log.w(TAG, "Could not list the notes folder", it) }
        .getOrNull()
    }

  override suspend fun read(note: NoteInfo): String? =
    withContext(Dispatchers.IO) {
      val tree = tree() ?: return@withContext null
      runCatching {
          resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, note.id))?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(1 shl 14)
            while (out.size() < MOST_BYTES) {
              val count = input.read(buffer)
              if (count < 0) break
              out.write(buffer, 0, count)
            }
            out.toString(Charsets.UTF_8.name())
          }
        }
        .onFailure { Log.w(TAG, "Could not read ${note.path}", it) }
        .getOrNull()
    }

  override suspend fun listIn(folder: String): List<NoteInfo>? =
    withContext(Dispatchers.IO) {
      val tree = tree() ?: return@withContext null
      runCatching {
          val id = folderId(tree, folder, make = false) ?: return@runCatching emptyList()
          children(tree, id)
            .filter { !it.isFolder && !it.name.startsWith(".") && it.name.endsWith(".md", ignoreCase = true) }
            .map { NoteInfo(it.id, "$folder/${it.name}", it.modified, it.size) }
        }
        .onFailure { Log.w(TAG, "Could not list $folder", it) }
        .getOrNull()
    }

  /**
   * The document id of [folder], a folder directly below the chosen one. Made if [make] and it is
   * not there; null if it is not there and not asked for. An empty name is the chosen folder.
   */
  private fun folderId(tree: Uri, folder: String, make: Boolean): String? {
    val rootId = DocumentsContract.getTreeDocumentId(tree)
    if (folder.isEmpty()) return rootId
    children(tree, rootId).firstOrNull { it.isFolder && it.name.equals(folder, ignoreCase = true) }?.let { return it.id }
    if (!make) return null
    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
    val made = DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, folder) ?: return null
    return DocumentsContract.getDocumentId(made)
  }

  override suspend fun create(folder: String, fileName: String, text: String): NoteInfo? =
    withContext(Dispatchers.IO) {
      val tree = tree() ?: return@withContext null
      runCatching {
          val parentId = folderId(tree, folder, make = true) ?: return@runCatching null
          val parent = DocumentsContract.buildDocumentUriUsingTree(tree, parentId)
          var made = DocumentsContract.createDocument(resolver, parent, MARKDOWN, fileName) ?: return@runCatching null
          // Some providers add an extension of their own to a name they do not recognise
          // ("Note.md.txt"); the name asked for is what Obsidian needs, so it is put right.
          if (displayName(made) != fileName) {
            made = DocumentsContract.renameDocument(resolver, made, fileName) ?: made
          }
          val written =
            runCatching { resolver.openOutputStream(made, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null }
              .getOrDefault(false)
          if (!written) {
            // Never leave an empty note behind in somebody's vault.
            runCatching { DocumentsContract.deleteDocument(resolver, made) }
            return@runCatching null
          }
          NoteInfo(
            DocumentsContract.getDocumentId(made),
            if (folder.isEmpty()) fileName else "$folder/$fileName",
            System.currentTimeMillis(),
            text.length.toLong(),
          )
        }
        .onFailure { Log.w(TAG, "Could not create $fileName", it) }
        .getOrNull()
    }

  override suspend fun append(note: NoteInfo, chunk: String): Boolean =
    withContext(Dispatchers.IO) {
      val tree = tree() ?: return@withContext false
      val uri = DocumentsContract.buildDocumentUriUsingTree(tree, note.id)
      val bytes = chunk.toByteArray(Charsets.UTF_8)
      // "wa" adds to the end without touching what is there. A provider that does not take it
      // fails before writing anything, so the slower way - the whole note again - is then safe.
      runCatching { resolver.openOutputStream(uri, "wa")?.use { it.write(bytes) } != null }
        .getOrElse {
          Log.i(TAG, "Append mode refused for ${note.path}; rewriting the note instead")
          val existing = read(note) ?: return@withContext false
          runCatching { resolver.openOutputStream(uri, "wt")?.use { it.write((existing + String(bytes, Charsets.UTF_8)).toByteArray(Charsets.UTF_8)) } != null }
            .getOrDefault(false)
        }
    }

  /** How many notes are in the folder, or null if it cannot be opened. For the settings screen. */
  suspend fun count(): Int? = list()?.size

  private class Child(val id: String, val name: String, val isFolder: Boolean, val modified: Long, val size: Long)

  private fun children(tree: Uri, parentId: String): List<Child> {
    val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
    val columns =
      arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        DocumentsContract.Document.COLUMN_SIZE,
      )
    val out = mutableListOf<Child>()
    resolver.query(uri, columns, null, null, null)?.use { cursor ->
      while (cursor.moveToNext()) {
        out.add(
          Child(
            id = cursor.getString(0),
            name = cursor.getString(1).orEmpty(),
            isFolder = cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
            modified = if (cursor.isNull(3)) 0 else cursor.getLong(3),
            size = if (cursor.isNull(4)) 0 else cursor.getLong(4),
          )
        )
      }
    }
    return out
  }

  private fun displayName(document: Uri): String? =
    resolver.query(document, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
      if (it.moveToFirst()) it.getString(0) else null
    }

  companion object {
    private const val TAG = "LinNotes"
    private const val MARKDOWN = "text/markdown"
    private const val MOST_NOTES = 3000
    private const val MOST_DEPTH = 6
    private const val MOST_BYTES = 1_000_000

    /** Whether Android still lets Yoru read and write [tree]. */
    fun hasAccess(context: Context, tree: Uri): Boolean =
      runCatching {
          context.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission && it.isWritePermission }
        }
        .getOrDefault(false)

    /** The folder as a person reads it: "Documents/MyVault/Yoru". */
    fun label(tree: Uri): String =
      runCatching { com.lin.agent.core.notes.folderLabel(DocumentsContract.getTreeDocumentId(tree)) }.getOrDefault(tree.toString())

    /** Keeps access to a picked folder across restarts. False if Android would not. */
    fun keep(context: Context, tree: Uri): Boolean =
      runCatching {
          context.contentResolver.takePersistableUriPermission(
            tree,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
          )
          true
        }
        .getOrDefault(false)

    /** Lets go of a folder Yoru no longer uses. */
    fun release(context: Context, tree: Uri) {
      runCatching {
        context.contentResolver.releasePersistableUriPermission(
          tree,
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
      }
    }

    /** Where the folder picker opens: the Documents folder, where Obsidian vaults usually are. */
    fun pickerStart(): Uri = DocumentsContract.buildTreeDocumentUri("com.android.externalstorage.documents", "primary:Documents")
  }
}
