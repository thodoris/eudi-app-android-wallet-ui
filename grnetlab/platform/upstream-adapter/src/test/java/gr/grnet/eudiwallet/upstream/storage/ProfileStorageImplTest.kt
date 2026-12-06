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
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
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
    fun `a write that does not reach the disk fails`() {
        whenever(editor.putString(ProfileStorageImpl.KEY, "upstream-demo")).thenReturn(editor)
        whenever(editor.commit()).thenReturn(false)

        assertThrows(IllegalStateException::class.java) {
            ProfileStorageImpl(preferences).write("upstream-demo")
        }
    }
}
