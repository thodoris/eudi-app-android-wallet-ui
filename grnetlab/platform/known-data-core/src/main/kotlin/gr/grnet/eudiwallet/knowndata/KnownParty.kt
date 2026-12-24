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

package gr.grnet.eudiwallet.knowndata

import java.time.LocalDateTime

/** Whether a party could tell that two visits were the same person. There is no "no" (ADR-0013). */
enum class Recognition { YES, POSSIBLY }

/** A party and all it received from this wallet; [sharings]: newest first, at least one. */
data class KnownParty(val sharings: List<Sharing>) {
    val name: String? = sharings.firstNotNullOfOrNull { it.party.name }

    val identity: Identity = sharings.first().party.identity

    /** Each piece of data and the last time the party received it, newest first. */
    val lastReceived: Map<SharedClaim, LocalDateTime> = buildMap {
        sharings.forEach { sharing ->
            sharing.claims.forEach { claim -> if (claim !in this) this[claim] = sharing.time }
        }
    }

    val purposes: List<String> = sharings.mapNotNull { it.purpose }.distinct()

    val recognition: Recognition =
        if (sharings.any { it.recognition == Recognition.YES }) Recognition.YES else Recognition.POSSIBLY
}

/**
 * The parties that received data, the one with the newest sharing first. Sharings are one party's
 * when its registration was verified with the same identifier. Otherwise only the name can tell,
 * and names the wallet trusted differently are never joined; without a name, they are all one
 * unknown party.
 */
fun List<Sharing>.byParty(): List<KnownParty> =
    filter { it.claims.isNotEmpty() }
        .sortedByDescending { it.time }
        .groupBy { it.party.key() }
        .values
        .map(::KnownParty)

private fun Party.key(): Any = registeredId?.takeIf { identity == Identity.REGISTERED } ?: (name to identity)

/** Data that is one person's alone, or the family name with the date of birth, in one sharing. */
internal fun Set<SharedClaim>.identifyOnePerson(): Boolean {
    val names = mapNotNull { it.path.firstOrNull() }.toSet()
    return names.any { it in ONE_PERSONS } || (FAMILY_NAME in names && names.any { it in BIRTH_DATE })
}

/** As the PID (mdoc and SD-JWT VC) and the driving licence name them. */
private val ONE_PERSONS = setOf(
    "personal_administrative_number",
    "administrative_number",
    "document_number",
    "email_address",
    "email",
    "mobile_phone_number",
    "phone_number",
    "portrait",
    "picture",
    "signature_usual_mark",
)
private const val FAMILY_NAME = "family_name"
private val BIRTH_DATE = setOf("birth_date", "birthdate")
