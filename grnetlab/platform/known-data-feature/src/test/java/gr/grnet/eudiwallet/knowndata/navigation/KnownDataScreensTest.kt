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

package gr.grnet.eudiwallet.knowndata.navigation

import eu.europa.ec.uilogic.navigation.DashboardScreens
import org.junit.Assert.assertEquals
import org.junit.Test

class KnownDataScreensTest {
    /** Upstream's route and argument, which we fill in: a port that changes them fails here. */
    @Test
    fun `upstream's details take the transaction's id`() {
        assertEquals(DashboardScreens.TransactionDetails.screenRoute, transactionRoute("{transactionId}"))
    }

    @Test
    fun `our explanation takes a request's id`() {
        assertEquals(KnownDataScreens.Explanation.screenRoute, explanationRoute("{requestId}"))
    }

    @Test
    fun `our party screen takes a sharing's id`() {
        assertEquals(KnownDataScreens.Party.screenRoute, partyRoute("{sharingId}"))
    }
}
