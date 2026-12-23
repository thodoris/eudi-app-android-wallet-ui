/*
 * Copyright (c) 2026 GRNET
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package gr.grnet.eudiwallet.upstream.storage

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.RETURNS_SELF
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** What is stored, on a real preferences file; that it reaches the disk before a write returns, on a mock. */
@RunWith(RobolectricTestRunner::class)
class ProfileStorageImplTest {
    private val preferences: SharedPreferences = RuntimeEnvironment.getApplication()
        .getSharedPreferences(ProfileStorageImpl.FILE, Context.MODE_PRIVATE)
    private val storage = ProfileStorageImpl(preferences)

    private val writes: Map<String, (ProfileStorageImpl) -> Unit> = mapOf(
        "write" to { target: ProfileStorageImpl -> target.write("upstream-demo") },
        "writePendingSwitch" to { target: ProfileStorageImpl -> target.writePendingSwitch("upstream-dev") },
        "completeSwitch" to { target: ProfileStorageImpl -> target.completeSwitch("upstream-dev") },
        "clearPendingSwitch" to { target: ProfileStorageImpl -> target.clearPendingSwitch() },
    )

    @Test
    fun `an empty file has no id and no pending switch`() {
        assertNull(storage.read())
        assertNull(storage.readPendingSwitch())
    }

    @Test
    fun `the id and the pending mark read back, each from its own key, through a new instance`() {
        storage.write("upstream-demo")
        storage.writePendingSwitch("upstream-dev")

        val again = ProfileStorageImpl(preferences)
        assertEquals("upstream-demo", again.read())
        assertEquals("upstream-dev", again.readPendingSwitch())
    }

    /** Phones already hold a file with these names: changing one would lose their profile. */
    @Test
    fun `the file and the keys keep their names`() {
        storage.write("upstream-demo")
        storage.writePendingSwitch("upstream-dev")

        val stored = RuntimeEnvironment.getApplication()
            .getSharedPreferences("grnetlab_profile", Context.MODE_PRIVATE)
        assertEquals(mapOf("active_profile" to "upstream-demo", "pending_switch" to "upstream-dev"), stored.all)
    }

    @Test
    fun `clearing the mark leaves the id`() {
        storage.write("upstream-demo")
        storage.writePendingSwitch("upstream-dev")

        storage.clearPendingSwitch()

        assertNull(storage.readPendingSwitch())
        assertEquals("upstream-demo", storage.read())
    }

    @Test
    fun `completing a switch saves the id and removes the mark`() {
        storage.write("upstream-demo")
        storage.writePendingSwitch("upstream-dev")

        storage.completeSwitch("upstream-dev")

        assertEquals("upstream-dev", storage.read())
        assertNull(storage.readPendingSwitch())
    }

    @Test
    fun `every write is one commit, never apply`() {
        writes.forEach { (name, write) ->
            val editor = editor(reachesDisk = true)
            val file = file(editor)

            write(ProfileStorageImpl(file))

            verify(file, times(1).description(name)).edit()
            verify(editor, times(1).description(name)).commit()
            verify(editor, never().description(name)).apply()
        }
    }

    @Test
    fun `every write that does not reach the disk fails`() {
        writes.forEach { (name, write) ->
            val file = file(editor(reachesDisk = false))

            assertThrows(name, IllegalStateException::class.java) { write(ProfileStorageImpl(file)) }
        }
    }

    private fun editor(reachesDisk: Boolean) = mock<SharedPreferences.Editor>(defaultAnswer = RETURNS_SELF) {
        on { commit() } doReturn reachesDisk
    }

    private fun file(editor: SharedPreferences.Editor) = mock<SharedPreferences> { on { edit() } doReturn editor }
}
