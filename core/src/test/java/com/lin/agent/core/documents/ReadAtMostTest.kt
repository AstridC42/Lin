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

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The cap that stands between a shared file and the end of the process.
 *
 * Worth its own test rather than trusting the loop: the interesting cases are exactly at the
 * cap and one byte over it, and both of those are off-by-one bait.
 */
class ReadAtMostTest {

  private fun bytes(count: Int) = ByteArray(count) { 'a'.code.toByte() }

  @Test
  fun `a short stream comes back whole`() {
    val read = readAtMost(ByteArrayInputStream(bytes(10)), most = 1000)
    assertEquals(10, read?.size)
  }

  @Test
  fun `an empty stream is empty, not refused`() {
    assertEquals(0, readAtMost(ByteArrayInputStream(ByteArray(0)), most = 1000)?.size)
  }

  @Test
  fun `exactly the cap is allowed`() {
    assertEquals(1000, readAtMost(ByteArrayInputStream(bytes(1000)), most = 1000)?.size)
  }

  @Test
  fun `one byte over the cap is refused`() {
    assertNull(readAtMost(ByteArrayInputStream(bytes(1001)), most = 1000))
  }

  @Test
  fun `far over the cap is refused without reading it all`() {
    // Reports how much was taken from the stream, so that a refusal cannot be a refusal after
    // holding the whole thing in memory first - which would be no protection at all.
    var taken = 0
    val counted =
      object : InputStream() {
        private val inner = ByteArrayInputStream(bytes(8 shl 20))

        override fun read(): Int = inner.read().also { if (it >= 0) taken++ }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
          inner.read(buffer, offset, length).also { if (it > 0) taken += it }
      }
    assertNull(readAtMost(counted, most = 1 shl 10))
    // One buffer past the cap at most, and the buffer is 64 kB.
    org.junit.Assert.assertTrue("read $taken bytes", taken <= (1 shl 10) + (1 shl 16))
  }

  @Test
  fun `a compressed bomb is refused by what comes out of it, not what went in`() {
    // The shape of the attack this cap is for: a small archive that decompresses to something
    // the phone cannot hold. Built here with the same deflate a .docx uses.
    val packed = java.io.ByteArrayOutputStream()
    DeflaterOutputStream(packed, Deflater(Deflater.BEST_COMPRESSION)).use { it.write(bytes(4 shl 20)) }
    assertNotNull("the test's own bomb should be small", packed.size() < 64 shl 10)
    val inflating = InflaterInputStream(ByteArrayInputStream(packed.toByteArray()))
    assertNull(readAtMost(inflating, most = 1 shl 20))
  }
}
