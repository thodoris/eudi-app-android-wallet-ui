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

package gr.grnet.eudiwallet.keyprotection.adapter.storage

import android.content.Context
import android.content.SharedPreferences
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRecord
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.FAILED
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.PASSED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.RETURNS_SELF
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class StrongBoxCheckStorageImplTest {
    private val preferences: SharedPreferences = RuntimeEnvironment.getApplication()
        .getSharedPreferences(StrongBoxCheckStorageImpl.FILE, Context.MODE_PRIVATE)
    private val full = StrongBoxCheckRecord(
        result = FAILED,
        resultOsBuild = "build-1",
        attemptsStarted = 2,
        attemptsOsBuild = "build-2",
        lastStartedAt = 1_766_500_000_000,
    )

    @Test
    fun `an empty file reads as no check yet`() {
        assertEquals(StrongBoxCheckRecord(), StrongBoxCheckStorageImpl(preferences).read())
    }

    @Test
    fun `a written record reads back the same through a new instance`() {
        StrongBoxCheckStorageImpl(preferences).write(full)

        assertEquals(full, StrongBoxCheckStorageImpl(preferences).read())
    }

    @Test
    fun `values the record no longer has leave the file`() {
        val storage = StrongBoxCheckStorageImpl(preferences)
        storage.write(full)

        storage.write(StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-2"))

        assertEquals(StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-2"), storage.read())
        assertFalse(preferences.contains(StrongBoxCheckStorageImpl.ATTEMPTS_OS_BUILD))
        assertFalse(preferences.contains(StrongBoxCheckStorageImpl.LAST_STARTED_AT))
    }

    @Test
    fun `a result this version does not know reads as none`() {
        preferences.edit().putString(StrongBoxCheckStorageImpl.RESULT, "MAYBE").commit()

        assertNull(StrongBoxCheckStorageImpl(preferences).read().result)
    }

    @Test
    fun `a write that does not reach the disk fails, and apply is never used`() {
        val editor = mock<SharedPreferences.Editor>(defaultAnswer = RETURNS_SELF)
        val failing = mock<SharedPreferences> { on { edit() } doReturn editor }

        assertThrows(IllegalStateException::class.java) { StrongBoxCheckStorageImpl(failing).write(full) }

        verify(editor).commit()
        verify(editor, never()).apply()
    }
}
