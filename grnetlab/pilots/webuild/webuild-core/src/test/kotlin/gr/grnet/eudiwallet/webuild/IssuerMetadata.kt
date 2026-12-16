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

package gr.grnet.eudiwallet.webuild

import gr.grnet.eudiwallet.trust.AttestationType
import gr.grnet.eudiwallet.trust.AttestationType.Mdoc
import gr.grnet.eudiwallet.trust.AttestationType.SdJwtVc

/**
 * What the metadata of the profile's issuers says, from `issuers/`: the address an issuer states for
 * itself, then the format and the name of each type it offers. Taken from the issuers on 2026-12-16
 * with the command in grnetlab/pilots/webuild/README.md, so a name here was not typed by hand.
 */
internal class IssuerMetadata private constructor(val address: String, val types: Set<AttestationType>) {
    companion object {
        val TEST_BED = read("test-bed")
        val MOLDOVA = read("moldova")

        private fun read(name: String): IssuerMetadata {
            val file = IssuerMetadata::class.java.getResourceAsStream("/issuers/$name.txt")
            val lines = checkNotNull(file) { "no issuers/$name.txt" }.bufferedReader().use { it.readLines() }
            return IssuerMetadata(address = lines.first(), types = lines.drop(1).map(::type).toSet())
        }

        private fun type(line: String): AttestationType {
            val format = line.substringBefore(' ')
            val name = line.substringAfter(' ')
            return when (format) {
                "mso_mdoc" -> Mdoc(name)
                "dc+sd-jwt" -> SdJwtVc(name)
                else -> error("not a format that the wallet takes: [$line]")
            }
        }
    }
}
