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

package gr.grnet.eudiwallet.upstream.config

import android.net.Uri
import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.eudi.rqesui.infrastructure.config.EudiRQESUiConfig
import eu.europa.ec.eudi.rqesui.infrastructure.config.data.QtspData
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.AddressMoves
import gr.grnet.eudiwallet.profile.SigningServiceChoice

/**
 * Upstream's app configuration under the active profile: every setting comes from [base],
 * upstream's for this build, except the remote signing services when the profile moves them. A
 * setting upstream adds later passes through as well; ProfileConfigLogicTest names it.
 *
 * Upstream hands [rqesConfig] to the signing library once, in Application.onCreate, after Koin
 * has started with our modules; the profile is fixed for the process (a switch restarts it).
 * An unknown profile replaces nothing (see ActiveProfile.Unknown).
 */
class ProfileConfigLogic(
    private val base: ConfigLogic,
    active: ActiveProfile,
) : ConfigLogic by base {
    private val choice = (active as? ActiveProfile.Known)?.profile?.signingService

    override val rqesConfig: EudiRQESUiConfig
        get() = when (choice) {
            SigningServiceChoice.Inherit, null -> base.rqesConfig
            is SigningServiceChoice.Moved -> MovedSigningServices(base.rqesConfig, choice.endpoints)
        }
}

/**
 * Upstream's signing configuration [base] with each service at its moved endpoint and otherwise
 * unchanged; a move that does not match upstream's services fails when they are read
 * (AddressMoves), which each profile's test does.
 */
internal class MovedSigningServices(
    private val base: EudiRQESUiConfig,
    private val endpoints: AddressMoves,
) : EudiRQESUiConfig by base {
    override val qtsps: List<QtspData>
        get() {
            val services = base.qtsps
            return services.zip(endpoints.applyTo(services.map { it.endpoint.toString() })) { service, endpoint ->
                service.copy(endpoint = Uri.parse(endpoint))
            }
        }
}
