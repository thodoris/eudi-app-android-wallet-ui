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

package gr.grnet.eudiwallet.knowndata.model

/** One organisation in the list; [sharingId], its newest sharing, leads to its screen. */
data class KnownPartyRowUi(
    val sharingId: String,
    val name: String,
    /** How many times it received data, and when last. */
    val summary: String,
    /** Set when the name may not be its own. */
    val warning: String?,
)

/** All one organisation received. */
data class KnownPartyUi(
    val name: String,
    /** What the wallet could tell about who it was; null when its registration was verified. */
    val identity: String?,
    val isDoubtful: Boolean,
    /** Whether it could recognise the user again, and why. */
    val recognition: String,
    val documents: List<KnownDocumentUi>,
    val purposes: List<String>,
    /** Newest first. */
    val sharings: List<SharingUi>,
)

/** The data received from one kind of document, the newest first. */
data class KnownDocumentUi(val name: String, val claims: List<KnownClaimUi>)

data class KnownClaimUi(val name: String, val lastReceived: String)

data class SharingUi(val id: String, val time: String)
