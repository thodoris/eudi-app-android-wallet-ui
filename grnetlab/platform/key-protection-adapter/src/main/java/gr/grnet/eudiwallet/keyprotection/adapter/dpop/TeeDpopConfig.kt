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

package gr.grnet.eudiwallet.keyprotection.adapter.dpop

import eu.europa.ec.eudi.wallet.issue.openid4vci.dpop.DPopConfig
import eu.europa.ec.eudi.wallet.issue.openid4vci.dpop.KeyUnlockDataProvider
import kotlinx.io.bytestring.ByteString
import org.multipaz.securearea.AndroidKeystoreCreateKeySettings
import org.multipaz.securearea.SecureArea
import org.multipaz.securearea.UserAuthenticationType
import java.security.SecureRandom
import kotlin.time.Duration

/** `DPopConfig.Default`'s attestation challenge size (wallet-core 1.0.0, DPopConfig.kt). */
const val DPOP_CHALLENGE_BYTES = 16

/**
 * `DPopConfig.Default` with StrongBox off: the same key settings (the first signing algorithm
 * offered, no user authentication, one attestation challenge for this configuration) over
 * [secureArea]. A test compares them with wallet-core's own on the classpath.
 */
fun teeDpopConfig(
    secureArea: SecureArea,
    challenge: ByteArray = ByteArray(DPOP_CHALLENGE_BYTES).also { SecureRandom().nextBytes(it) },
): DPopConfig.Custom {
    val attestationChallenge = ByteString(challenge)
    return DPopConfig.Custom(
        secureArea = secureArea,
        createKeySettingsBuilder = { algorithms ->
            val algorithm = requireNotNull(algorithms.firstOrNull { it.isSigning }) {
                "No suitable signing algorithm found for dPop"
            }
            AndroidKeystoreCreateKeySettings.Builder(attestationChallenge)
                .setAlgorithm(algorithm)
                .setUserAuthenticationRequired(
                    false,
                    Duration.ZERO,
                    setOf(UserAuthenticationType.BIOMETRIC, UserAuthenticationType.LSKF),
                )
                .setUseStrongBox(false)
                .build()
        },
        keyUnlockDataProvider = KeyUnlockDataProvider.None,
    )
}
