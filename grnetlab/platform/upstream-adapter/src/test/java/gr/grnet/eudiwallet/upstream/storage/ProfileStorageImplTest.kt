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
        "writeHome" to { target: ProfileStorageImpl -> target.writeHome("upstream-demo") },
        "open" to { target: ProfileStorageImpl -> target.open("upstream-dev") },
        "clearUnfinishedSwitch" to { target: ProfileStorageImpl -> target.clearUnfinishedSwitch() },
    )

    @Test
    fun `an empty file has no profile and no unfinished switch`() {
        assertNull(storage.readHome())
        assertNull(storage.readOpen())
        assertNull(storage.readUnfinishedSwitch())
    }

    /** Phones already hold a file with these names: changing one would lose their profile. */
    @Test
    fun `the file and the keys keep their names, and read back through a new instance`() {
        storage.writeHome("upstream-demo")
        storage.open("upstream-dev")

        val stored = RuntimeEnvironment.getApplication()
            .getSharedPreferences("grnetlab_profile", Context.MODE_PRIVATE)
        assertEquals(mapOf("active_profile" to "upstream-demo", "open_profile" to "upstream-dev"), stored.all)
        val again = ProfileStorageImpl(preferences)
        assertEquals("upstream-demo", again.readHome())
        assertEquals("upstream-dev", again.readOpen())
    }

    @Test
    fun `an earlier build's file gives the home profile and its unfinished switch`() {
        preferences.edit().putString("active_profile", "upstream-demo").putString("pending_switch", "we-build").commit()

        assertEquals("upstream-demo", storage.readHome())
        assertNull(storage.readOpen())
        assertEquals("we-build", storage.readUnfinishedSwitch())
    }

    @Test
    fun `opening a profile leaves home and removes an unfinished switch`() {
        storage.writeHome("upstream-demo")
        preferences.edit().putString("pending_switch", "we-build").commit()

        storage.open("we-build")

        assertEquals("upstream-demo", storage.readHome())
        assertNull(storage.readUnfinishedSwitch())
    }

    @Test
    fun `forgetting an unfinished switch leaves the profiles`() {
        storage.writeHome("upstream-demo")
        storage.open("upstream-dev")
        preferences.edit().putString("pending_switch", "we-build").commit()

        storage.clearUnfinishedSwitch()

        assertNull(storage.readUnfinishedSwitch())
        assertEquals("upstream-demo" to "upstream-dev", storage.readHome() to storage.readOpen())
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
