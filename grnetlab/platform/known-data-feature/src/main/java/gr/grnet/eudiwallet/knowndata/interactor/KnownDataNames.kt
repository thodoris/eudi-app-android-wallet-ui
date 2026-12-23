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

package gr.grnet.eudiwallet.knowndata.interactor

import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.knowndata.R

/**
 * Names for the documents and the data in the history, which keeps only their identifiers. The
 * PID's (as mdoc and as SD-JWT VC) and the driving licence's have one; any other shows its own
 * identifier.
 */
internal class KnownDataNames(private val resources: ResourceProvider) {

    fun document(type: String): String = when {
        PID_TYPES.any { type.startsWith(it) } -> resources.getString(R.string.grnetlab_known_data_document_pid)
        type == DRIVING_LICENCE_TYPE -> resources.getString(R.string.grnetlab_known_data_document_licence)
        else -> type
    }

    /** An empty [path]: the document itself. */
    fun claim(path: List<String>): String {
        if (path.isEmpty()) return resources.getString(R.string.grnetlab_known_data_document_itself)
        val name = path.joinToString(".")
        val age = AGE.matchEntire(name)?.groupValues?.last()
        val text = CLAIMS[name]
        return when {
            age != null -> resources.getString(R.string.grnetlab_known_data_age_over, age)
            text != null -> resources.getString(text)
            else -> path.joinToString(" / ") { it.replace('_', ' ') }
        }
    }

    private companion object {
        val PID_TYPES = listOf("eu.europa.ec.eudi.pid.", "urn:eudi:pid:")
        const val DRIVING_LICENCE_TYPE = "org.iso.18013.5.1.mDL"
        val AGE = Regex("""age_(?:over_|equal_or_over\.)(\d+)""")

        val CLAIMS: Map<String, Int> = mapOf(
            "family_name" to R.string.grnetlab_known_data_family_name,
            "given_name" to R.string.grnetlab_known_data_given_name,
            "birth_date" to R.string.grnetlab_known_data_birth_date,
            "birthdate" to R.string.grnetlab_known_data_birth_date,
            "birth_place" to R.string.grnetlab_known_data_birth_place,
            "place_of_birth" to R.string.grnetlab_known_data_birth_place,
            "place_of_birth.locality" to R.string.grnetlab_known_data_birth_city,
            "place_of_birth.region" to R.string.grnetlab_known_data_birth_region,
            "place_of_birth.country" to R.string.grnetlab_known_data_birth_country,
            "nationality" to R.string.grnetlab_known_data_nationality,
            "nationalities" to R.string.grnetlab_known_data_nationality,
            "resident_address" to R.string.grnetlab_known_data_address,
            "address" to R.string.grnetlab_known_data_address,
            "address.formatted" to R.string.grnetlab_known_data_address,
            "resident_country" to R.string.grnetlab_known_data_address_country,
            "address.country" to R.string.grnetlab_known_data_address_country,
            "resident_state" to R.string.grnetlab_known_data_address_region,
            "address.region" to R.string.grnetlab_known_data_address_region,
            "resident_city" to R.string.grnetlab_known_data_address_city,
            "address.locality" to R.string.grnetlab_known_data_address_city,
            "resident_postal_code" to R.string.grnetlab_known_data_address_postal_code,
            "address.postal_code" to R.string.grnetlab_known_data_address_postal_code,
            "resident_street" to R.string.grnetlab_known_data_address_street,
            "address.street_address" to R.string.grnetlab_known_data_address_street,
            "resident_house_number" to R.string.grnetlab_known_data_address_house_number,
            "address.house_number" to R.string.grnetlab_known_data_address_house_number,
            "personal_administrative_number" to R.string.grnetlab_known_data_personal_number,
            "portrait" to R.string.grnetlab_known_data_photo,
            "picture" to R.string.grnetlab_known_data_photo,
            "family_name_birth" to R.string.grnetlab_known_data_family_name_birth,
            "birth_family_name" to R.string.grnetlab_known_data_family_name_birth,
            "given_name_birth" to R.string.grnetlab_known_data_given_name_birth,
            "birth_given_name" to R.string.grnetlab_known_data_given_name_birth,
            "sex" to R.string.grnetlab_known_data_sex,
            "email_address" to R.string.grnetlab_known_data_email,
            "email" to R.string.grnetlab_known_data_email,
            "mobile_phone_number" to R.string.grnetlab_known_data_phone,
            "phone_number" to R.string.grnetlab_known_data_phone,
            "age_equal_or_over" to R.string.grnetlab_known_data_age,
            "age_in_years" to R.string.grnetlab_known_data_age,
            "age_birth_year" to R.string.grnetlab_known_data_birth_year,
            "issuance_date" to R.string.grnetlab_known_data_issue_date,
            "date_of_issuance" to R.string.grnetlab_known_data_issue_date,
            "issue_date" to R.string.grnetlab_known_data_issue_date,
            "expiry_date" to R.string.grnetlab_known_data_expiry_date,
            "date_of_expiry" to R.string.grnetlab_known_data_expiry_date,
            "issuing_authority" to R.string.grnetlab_known_data_issuing_authority,
            "issuing_country" to R.string.grnetlab_known_data_issuing_country,
            "document_number" to R.string.grnetlab_known_data_document_number,
            "administrative_number" to R.string.grnetlab_known_data_administrative_number,
            "issuing_jurisdiction" to R.string.grnetlab_known_data_issuing_region,
            "un_distinguishing_sign" to R.string.grnetlab_known_data_country_sign,
            "signature_usual_mark" to R.string.grnetlab_known_data_signature,
            "portrait_capture_date" to R.string.grnetlab_known_data_photo_date,
            "height" to R.string.grnetlab_known_data_height,
            "weight" to R.string.grnetlab_known_data_weight,
            "eye_colour" to R.string.grnetlab_known_data_eye_colour,
            "hair_colour" to R.string.grnetlab_known_data_hair_colour,
            "family_name_national_character" to R.string.grnetlab_known_data_family_name_national,
            "given_name_national_character" to R.string.grnetlab_known_data_given_name_national,
            "driving_privileges" to R.string.grnetlab_known_data_driving_categories,
        )
    }
}
