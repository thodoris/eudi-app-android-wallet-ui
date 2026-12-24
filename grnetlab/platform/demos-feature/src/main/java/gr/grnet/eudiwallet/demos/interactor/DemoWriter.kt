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

package gr.grnet.eudiwallet.demos.interactor

import androidx.annotation.StringRes
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.serializer.UiSerializer
import gr.grnet.eudiwallet.demos.Demo
import gr.grnet.eudiwallet.demos.DemoAction
import gr.grnet.eudiwallet.demos.DemoDocument
import gr.grnet.eudiwallet.demos.DemoStep
import gr.grnet.eudiwallet.demos.DocumentState
import gr.grnet.eudiwallet.demos.LocalText
import gr.grnet.eudiwallet.demos.R
import gr.grnet.eudiwallet.demos.Readiness
import gr.grnet.eudiwallet.demos.model.DemoButtonUi
import gr.grnet.eudiwallet.demos.model.DemoRowUi
import gr.grnet.eudiwallet.demos.model.DemoStepUi
import gr.grnet.eudiwallet.demos.model.DemoTarget
import gr.grnet.eudiwallet.demos.model.DemoUi
import gr.grnet.eudiwallet.demos.model.PreparationUi
import gr.grnet.eudiwallet.demos.navigation.DemoLinks
import gr.grnet.eudiwallet.demos.navigation.addDocumentRoute
import gr.grnet.eudiwallet.profile.ProfileCatalog

/** Writes a demo in the app's language, with a button for each thing the wallet can open. */
class DemoWriter(
    private val profiles: ProfileCatalog,
    private val links: DemoLinks,
    private val serializer: UiSerializer,
    private val resourceProvider: ResourceProvider,
) {
    fun row(demo: Demo) = DemoRowUi(id = demo.id, title = demo.title.shown(), shows = demo.shows.shown())

    /** [readiness]: which of the [demo]'s preparations are done; only the others get a button. */
    fun write(demo: Demo, readiness: Readiness) = DemoUi(
        title = demo.title.shown(),
        shows = demo.shows.shown(),
        preparations = listOf(profilePreparation(demo, readiness.isProfileOpen)) +
            readiness.documents.map { (document, state) -> documentPreparation(document, state) },
        steps = demo.steps.mapIndexed { index, step -> numbered(step, number = index + 1) },
    )

    private fun profilePreparation(demo: Demo, isOpen: Boolean): PreparationUi {
        val name = profiles.profiles.find { it.id == demo.profile }?.name ?: demo.profile.value
        val shownName = resourceProvider.getString(R.string.grnetlab_demos_profile, name)
        return if (isOpen) {
            ready(shownName)
        } else {
            PreparationUi(
                name = shownName,
                status = resourceProvider.getString(R.string.grnetlab_demos_to_do),
                isReady = false,
                help = resourceProvider.getString(R.string.grnetlab_demos_profile_help),
                button = button(R.string.grnetlab_demos_open_profiles, DemoTarget.Screen(links.profilesRoute)),
            )
        }
    }

    private fun documentPreparation(document: DemoDocument, state: DocumentState): PreparationUi = when (state) {
        DocumentState.READY -> ready(document.name.shown())
        DocumentState.MISSING -> PreparationUi(
            name = document.name.shown(),
            status = resourceProvider.getString(R.string.grnetlab_demos_to_do),
            isReady = false,
            help = document.howToAdd.shown(),
            button = button(
                R.string.grnetlab_demos_add_document,
                DemoTarget.Screen(addDocumentRoute(document.type, serializer)),
            ),
        )
        DocumentState.UNKNOWN -> PreparationUi(
            name = document.name.shown(),
            status = resourceProvider.getString(R.string.grnetlab_demos_profile_first),
            isReady = false,
        )
    }

    private fun ready(name: String) = PreparationUi(
        name = name,
        status = resourceProvider.getString(R.string.grnetlab_demos_ready),
        isReady = true,
    )

    private fun numbered(step: DemoStep, number: Int) = DemoStepUi(
        text = "$number. ${step.text.shown()}",
        notice = step.notice?.shown(),
        button = when (val action = step.action) {
            null -> null
            is DemoAction.OpenPage -> button(R.string.grnetlab_demos_open_page, DemoTarget.Page(action.address))
            is DemoAction.OpenScreen -> {
                val link = links.linkTo(action.screen)
                button(link.title, DemoTarget.Screen(link.route))
            }
        },
    )

    private fun button(@StringRes label: Int, target: DemoTarget) =
        DemoButtonUi(label = resourceProvider.getString(label), target = target)

    private fun LocalText.shown(): String = inLanguage(resourceProvider.getLocale().language)
}
