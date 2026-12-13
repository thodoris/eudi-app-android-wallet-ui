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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AddressMovesTest {
    private val moves = AddressMoves(mapOf("https://a" to "https://dev.a", "https://b" to "https://dev.b"))

    @Test
    fun `every address is moved, in its order`() {
        assertEquals(listOf("https://dev.b", "https://dev.a"), moves.applyTo(listOf("https://b", "https://a")))
    }

    @Test
    fun `an address without a move fails, naming it`() {
        val error = assertFailsWith<IllegalArgumentException> {
            moves.applyTo(listOf("https://a", "https://b", "https://new"))
        }

        assertTrue("No move for: https://new." in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a move that matches no address fails, naming it`() {
        val error = assertFailsWith<IllegalArgumentException> { moves.applyTo(listOf("https://a")) }

        assertTrue("Moves that match no address: https://b." in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a move needs at least one address`() {
        assertFailsWith<IllegalArgumentException> { AddressMoves(emptyMap()) }
    }
}
