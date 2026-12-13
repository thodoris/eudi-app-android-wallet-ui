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

package gr.grnet.eudiwallet.profile

/**
 * The profiles of this build, with the profile of a first start: the one list that the store,
 * the switch rules and the screens read, so that none of them can know a profile the others do
 * not. Its rules hold for every profile compiled in: ids unique and made of lowercase letters,
 * digits and single hyphens (they are kept on the phone and travel in screen routes as they are).
 * A stored id is never checked against them: a phone may hold one from another build.
 */
class ProfileCatalog(val profiles: List<Profile>, val default: Profile) {
    init {
        require(profiles.isNotEmpty()) { "A build has at least one profile" }
        val ids = profiles.map { it.id.value }
        val repeated = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        require(repeated.isEmpty()) { "Profile ids used twice: $repeated" }
        val malformed = ids.filterNot { ID_FORMAT.matches(it) }
        require(malformed.isEmpty()) { "Profile ids not in lowercase words and hyphens: $malformed" }
        require(default in profiles) { "The default profile ${default.id.value} is not among the profiles" }
    }

    /** The profile of this build stored as [id], if there is one. */
    fun find(id: String): Profile? = profiles.find { it.id.value == id }

    private companion object {
        val ID_FORMAT = Regex("[a-z0-9]+(-[a-z0-9]+)*")
    }
}
