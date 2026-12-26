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

package gr.grnet.eudiwallet.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Our identity's sources (ADR-0009, ADR-0011): every translation matches the English it was made
 * from, our flavour's translating upstream's texts too, and upstream's English is still that one;
 * every resource of ours is named ours unless it replaces one of upstream's, and upstream still has
 * each one we replace. Each scan first checks that it found something; `OurSourcesTest` shows each
 * check finding the mistakes it is there for. What the scans do not read: [OurSources].
 */
class IdentitySourcesTest {

    @Test
    fun everyTranslationHasEveryEnglishTextWithItsPlaceholders() {
        val folders = OurSources.resourceFolders()
        assertTrue(
            "no translation found in our modules; the scan looked in $folders",
            OurSources.languagesIn(folders).isNotEmpty(),
        )
        val translatedFrom = OurSources.textsIn(File(OurSources.repository, TRANSLATED_FROM))
        assertTrue(
            "no texts or plurals found in $TRANSLATED_FROM, the copy of upstream's",
            translatedFrom.strings.isNotEmpty() && translatedFrom.plurals.isNotEmpty(),
        )
        val flavour = File(OurSources.repository, OUR_FLAVOUR_RES)

        assertEquals(
            "mistakes in our translations; for upstream's texts, $OUR_FLAVOUR_RES/values-<lang> must have " +
                "every text and plural of $TRANSLATED_FROM (translate the ones a port copied there) and no other",
            emptyList<String>(),
            ResourceMistakes.inTranslations(folders, mapOf(flavour to translatedFrom)),
        )
    }

    @Test
    fun upstreamsEnglishIsTheOneOurTranslationsWereMadeFrom() {
        val translatedFrom = OurSources.textsIn(File(OurSources.repository, TRANSLATED_FROM))
        val upstream = OurSources.textsIn(File(OurSources.repository, UPSTREAM_TEXTS))
        assertTrue(
            "no upstream texts or plurals found in $UPSTREAM_TEXTS: if upstream moved them, change UPSTREAM_TEXTS",
            upstream.strings.isNotEmpty() && upstream.plurals.isNotEmpty(),
        )
        val changes = ResourceMistakes.changedSince(translatedFrom, upstream)

        assertEquals(
            "upstream changed these texts since our translations were made from $TRANSLATED_FROM: " +
                "check the Greek of each one, then copy $UPSTREAM_TEXTS/strings.xml there (grnetlab/docs/greek.md)",
            emptyList<String>(),
            NewUpstreamTexts.mistakesIn(changes, report = System.getenv(TEXTS_REPORT)?.let(::File)),
        )
    }

    @Test
    fun everyResourceOfOursIsNamedOursUnlessItReplacesOneOfUpstreams() {
        val modules = OurSources.moduleResourceFolders()
        assertTrue("no module of ours with resources found", modules.isNotEmpty())

        assertEquals(
            "resources of ours that could replace one of upstream's by accident",
            emptyList<String>(),
            ResourceMistakes.unprefixed(modules, File(OurSources.repository, OUR_FLAVOUR_RES)),
        )
    }

    @Test
    fun upstreamStillHasEveryResourceOurFlavourReplaces() {
        val flavour = File(OurSources.repository, OUR_FLAVOUR_RES)
        assertTrue("our flavour replaces none of upstream's resources", ResourceMistakes.replaced(flavour).isNotEmpty())

        assertEquals(
            "$OUR_FLAVOUR_RES replaces resources that upstream no longer has in $UPSTREAM_RES: if upstream " +
                "renamed one, rename ours; if it moved one to another module, add that module's folder to " +
                "UPSTREAM_RES; a new file of ours that replaces nothing is named $OUR_PREFIX*",
            emptyList<String>(),
            ResourceMistakes.notInUpstream(flavour, UPSTREAM_RES.map { File(OurSources.repository, it) }),
        )
    }
}
