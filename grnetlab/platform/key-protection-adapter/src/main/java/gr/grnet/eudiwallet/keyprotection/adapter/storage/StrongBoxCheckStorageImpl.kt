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

import android.content.SharedPreferences
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRecord
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStorage

/**
 * The StrongBox check's record in its own SharedPreferences file, which upstream's reset does not
 * clear: the result belongs to the phone and its OS build, not to the wallet's data. [write] uses
 * commit(), not apply(), and fails if the record did not reach the disk.
 */
class StrongBoxCheckStorageImpl(private val preferences: SharedPreferences) : StrongBoxCheckStorage {
    override fun read() = StrongBoxCheckRecord(
        result = preferences.getString(RESULT, null)?.let { name ->
            StrongBoxCheckResult.entries.find { it.name == name }
        },
        resultOsBuild = preferences.getString(RESULT_OS_BUILD, null),
        attemptsStarted = preferences.getInt(ATTEMPTS_STARTED, 0),
        attemptsOsBuild = preferences.getString(ATTEMPTS_OS_BUILD, null),
        lastStartedAt = if (preferences.contains(LAST_STARTED_AT)) preferences.getLong(LAST_STARTED_AT, 0) else null,
    )

    override fun write(record: StrongBoxCheckRecord) {
        // putString with null removes the key.
        val editor = preferences.edit()
            .putString(RESULT, record.result?.name)
            .putString(RESULT_OS_BUILD, record.resultOsBuild)
            .putInt(ATTEMPTS_STARTED, record.attemptsStarted)
            .putString(ATTEMPTS_OS_BUILD, record.attemptsOsBuild)
        val startedAt = record.lastStartedAt
        if (startedAt == null) editor.remove(LAST_STARTED_AT) else editor.putLong(LAST_STARTED_AT, startedAt)
        check(editor.commit()) { "grnetlab: the StrongBox check's record was not saved" }
    }

    companion object {
        const val FILE = "grnetlab_key_protection"
        const val RESULT = "strongbox_result"
        const val RESULT_OS_BUILD = "strongbox_result_os_build"
        const val ATTEMPTS_STARTED = "strongbox_attempts_started"
        const val ATTEMPTS_OS_BUILD = "strongbox_attempts_os_build"
        const val LAST_STARTED_AT = "strongbox_last_started_at"
    }
}
