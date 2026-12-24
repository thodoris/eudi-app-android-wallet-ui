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

package gr.grnet.eudiwallet.demos.navigation

import androidx.annotation.StringRes
import gr.grnet.eudiwallet.demos.WalletScreen

/** A screen of another module that a demo leads to: its [title] there, and its [route]. */
data class DemoLink(
    @param:StringRes val title: Int,
    val route: String,
)

/**
 * Where the demos lead. The app's wiring fills this in, since one screen module may not name
 * another's (grnetlab/docs/adr/0013-*).
 */
class DemoLinks(
    /** Where a profile is opened. */
    val profilesRoute: String,
    val linkTo: (WalletScreen) -> DemoLink,
)
