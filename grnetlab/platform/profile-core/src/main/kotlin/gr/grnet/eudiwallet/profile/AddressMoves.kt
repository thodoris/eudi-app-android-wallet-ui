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
 * Addresses moved one for one: each key of [moves] becomes its value. A profile that moves
 * upstream's addresses moves every one of them and nothing else, so an address upstream adds or
 * renames in a later release fails the profile's test instead of being used unmoved.
 */
data class AddressMoves(val moves: Map<String, String>) {
    init {
        require(moves.isNotEmpty()) { "A move needs at least one address." }
    }

    /**
     * [addresses] in their order, each moved. Fails, naming them, when one of [addresses] has no
     * move or a move matches none of [addresses].
     */
    fun applyTo(addresses: List<String>): List<String> {
        val unmoved = addresses.filterNot { it in moves }
        val unused = moves.keys - addresses.toSet()
        require(unmoved.isEmpty() && unused.isEmpty()) {
            buildString {
                append("The moved addresses do not match upstream's.")
                if (unmoved.isNotEmpty()) append(" No move for: ${unmoved.joinToString()}.")
                if (unused.isNotEmpty()) append(" Moves that match no address: ${unused.joinToString()}.")
            }
        }
        return addresses.map { moves.getValue(it) }
    }
}
