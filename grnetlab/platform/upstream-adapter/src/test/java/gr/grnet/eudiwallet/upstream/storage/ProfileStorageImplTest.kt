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

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ProfileStorageImplTest {
    private val editor = mock<SharedPreferences.Editor>()
    private val preferences = mock<SharedPreferences> { on { edit() } doReturn editor }

    @Test
    fun `read gives the stored id`() {
        whenever(preferences.getString(ProfileStorageImpl.KEY, null)).thenReturn("upstream-demo")

        assertEquals("upstream-demo", ProfileStorageImpl(preferences).read())
    }

    @Test
    fun `write commits the id before it returns`() {
        whenever(editor.putString(ProfileStorageImpl.KEY, "upstream-demo")).thenReturn(editor)
        whenever(editor.commit()).thenReturn(true)

        ProfileStorageImpl(preferences).write("upstream-demo")

        verify(editor).putString(ProfileStorageImpl.KEY, "upstream-demo")
        verify(editor).commit()
        verify(editor, never()).apply()
    }

    @Test
    fun `the pending mark is read, written and cleared in its own key, each committed`() {
        whenever(preferences.getString(ProfileStorageImpl.PENDING_KEY, null)).thenReturn("upstream-dev")
        whenever(editor.putString(ProfileStorageImpl.PENDING_KEY, "upstream-dev")).thenReturn(editor)
        whenever(editor.remove(ProfileStorageImpl.PENDING_KEY)).thenReturn(editor)
        whenever(editor.commit()).thenReturn(true)
        val storage = ProfileStorageImpl(preferences)

        assertEquals("upstream-dev", storage.readPendingSwitch())
        storage.writePendingSwitch("upstream-dev")
        storage.clearPendingSwitch()

        verify(editor).putString(ProfileStorageImpl.PENDING_KEY, "upstream-dev")
        verify(editor).remove(ProfileStorageImpl.PENDING_KEY)
        verify(editor, times(2)).commit()
        verify(editor, never()).apply()
    }

    @Test
    fun `completing a switch saves the id and removes the mark in one commit`() {
        whenever(editor.putString(ProfileStorageImpl.KEY, "upstream-dev")).thenReturn(editor)
        whenever(editor.remove(ProfileStorageImpl.PENDING_KEY)).thenReturn(editor)
        whenever(editor.commit()).thenReturn(true)

        ProfileStorageImpl(preferences).completeSwitch("upstream-dev")

        val order = inOrder(editor)
        order.verify(editor).putString(ProfileStorageImpl.KEY, "upstream-dev")
        order.verify(editor).remove(ProfileStorageImpl.PENDING_KEY)
        order.verify(editor).commit()
        verify(preferences, times(1)).edit()
    }

    @Test
    fun `a mark or a completed switch that does not reach the disk fails`() {
        whenever(editor.putString(any(), any())).thenReturn(editor)
        whenever(editor.remove(any())).thenReturn(editor)
        whenever(editor.commit()).thenReturn(false)
        val storage = ProfileStorageImpl(preferences)

        assertThrows(IllegalStateException::class.java) { storage.writePendingSwitch("upstream-dev") }
        assertThrows(IllegalStateException::class.java) { storage.completeSwitch("upstream-dev") }
        assertThrows(IllegalStateException::class.java) { storage.clearPendingSwitch() }
    }

    @Test
    fun `a write that does not reach the disk fails`() {
        whenever(editor.putString(ProfileStorageImpl.KEY, "upstream-demo")).thenReturn(editor)
        whenever(editor.commit()).thenReturn(false)

        assertThrows(IllegalStateException::class.java) {
            ProfileStorageImpl(preferences).write("upstream-demo")
        }
    }
}
