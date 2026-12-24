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

package gr.grnet.eudiwallet.setup.ui.diagnostics.model

/** The card "About this wallet": what the wallet of this build uses. */
data class AboutWalletUi(
    val activeProfile: String,
    /** The issuers the wallet offers, in upstream's order. */
    val issuers: List<String>,
    val walletProviderHost: String,
    /** Where new keys are made, and why. */
    val newKeys: String,
    /** "Check again" is offered only on a phone that declares StrongBox. */
    val canCheckKeysAgain: Boolean,
)
