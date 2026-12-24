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

import android.app.Application
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.util.TypedValue
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.IconDataUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import eu.europa.ec.euidi.R as AppR
import eu.europa.ec.resourceslogic.R as UpstreamR
import gr.grnet.eudiwallet.setup.R as SetupR

/**
 * Our identity (ADR-0009, ADR-0011): our flavour replaces upstream's launcher icon and logos by
 * name, and offers Greek for our screens and upstream's. The checks read the merged app as
 * Android resolves it, in light and dark, in English and Greek and at three densities, so a
 * port that moves or renames upstream's art fails here, naming the file Android picks instead
 * of ours. Every check compares
 * with a value a failed read cannot give: an id, a name or a text of ours, or a list that must
 * hold Greek. The manifest's, Greek's and the locale config's checks compare with such exact
 * values; [eachReadTellsOurFilesFromOthers] shows the other reads giving another answer for
 * another file, and the configuration deciding the file Android picks. Night matching is
 * assumed, not seen: no file of ours or upstream's has a night qualifier.
 * `IdentitySourcesTest` checks our sources (translations, names, what we replace).
 * Limits: the art itself, a launcher's mask or tint, a resource folder for a newer Android than
 * the test runs, qualifiers it does not try (orientation, screen width, layout direction), the
 * name the manifest gives the round icon, and a new upstream screen that draws another resource
 * are not seen here; the phone check covers them, and Android's "App languages" list.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class IdentityResourcesTest {

    @Test
    fun theManifestShowsOurNameAndTheIconWeReplace() {
        val app = RuntimeEnvironment.getApplication()
        val icon = app.applicationInfo.icon

        assertEquals(
            "the manifest's icon is ${MergedResources.nameOf(app.resources, icon)}, not the one we replace",
            UpstreamR.mipmap.ic_launcher,
            icon,
        )
        assertEquals(OUR_NAME, app.applicationInfo.loadLabel(app.packageManager).toString())
    }

    @Test
    fun theLauncherIconsAreOursWithAMonochromeLayer() {
        forEachConfiguration { resources, configuration ->
            listOf(UpstreamR.mipmap.ic_launcher, UpstreamR.mipmap.ic_launcher_round).forEach { icon ->
                val layers = MergedResources.adaptiveIconLayers(resources, icon)
                val where = "${MergedResources.nameOf(resources, icon)} in $configuration, " +
                    "where Android picks ${MergedResources.fileOf(resources, icon)}"
                val foreground = MergedResources.nameOf(resources, layers[FOREGROUND])
                val monochrome = MergedResources.nameOf(resources, layers[MONOCHROME])

                assertEquals(
                    "$where: the foreground is $foreground, not ours; $SAME_FOLDER",
                    AppR.drawable.grnetlab_ic_launcher_foreground,
                    layers[FOREGROUND],
                )
                assertEquals(
                    "$where: the monochrome layer is $monochrome, not ours; $SAME_FOLDER",
                    AppR.drawable.grnetlab_ic_launcher_monochrome,
                    layers[MONOCHROME],
                )
            }
        }
    }

    @Test
    fun theLogosAreOursAndTheirTextFollowsTheTheme() {
        forEachConfiguration { resources, configuration ->
            LOGOS.forEach { (name, icon) ->
                val drawable = drawableOf(name, icon)
                val file = MergedResources.fileOf(resources, drawable)

                assertEquals(
                    "AppIcons.$name in $configuration draws $file, which is not ours; $SAME_FOLDER",
                    OUR_LOGO,
                    MergedResources.vectorName(resources, drawable),
                )
            }
            val withText = drawableOf("LogoIconAndText", AppIcons.LogoIconAndText)
            assertTrue(
                "the logo with text in $configuration has no path filled from the theme, so its " +
                    "text would not follow dark mode",
                MergedResources.themedFills(resources, withText) > 0,
            )
        }
    }

    @Test
    fun eachReadTellsOurFilesFromOthers() {
        // Upstream's raster foreground comes in five density folders and stays in the merged app.
        forEachConfiguration { resources, configuration ->
            val density = configuration.split('-').firstOrNull { it.endsWith("dpi") } ?: DEFAULT_DENSITY
            val file = MergedResources.fileOf(resources, UpstreamR.mipmap.ic_launcher_foreground)
            assertTrue("in $configuration Android picks $file, not the $density one", "mipmap-$density" in file)
        }
        val resources = RuntimeEnvironment.getApplication().resources
        // Our launcher's foreground: a vector without a name, with fixed fills, not an adaptive icon.
        val other = AppR.drawable.grnetlab_ic_launcher_foreground

        assertNull("the name of a vector that has none", MergedResources.vectorName(resources, other))
        assertEquals("paths filled from the theme, with fixed fills", 0, MergedResources.themedFills(resources, other))
        assertEquals(
            "the layers of a vector",
            emptyMap<String, Int>(),
            MergedResources.adaptiveIconLayers(resources, other),
        )
        assertNotEquals(
            "the files of two resources",
            MergedResources.fileOf(resources, other),
            MergedResources.fileOf(resources, AppR.drawable.grnetlab_ic_launcher_monochrome),
        )
    }

    @Test
    fun greekShowsOurScreensInGreek() {
        val english = textIn("en", SetupR.string.grnetlab_advanced_title)
        val greek = textIn("el", SetupR.string.grnetlab_advanced_title)

        assertNotEquals("the title of Advanced is the same in Greek as in English", english, greek)
    }

    @Test
    fun greekShowsUpstreamsScreensInGreek() {
        // A text, a text that points to another (@string/generic_cancel), and a plural's two forms.
        assertEquals("Settings", textIn("en", UpstreamR.string.settings_screen_title))
        assertEquals("Ρυθμίσεις", textIn("el", UpstreamR.string.settings_screen_title))
        assertEquals("Ακύρωση", textIn("el", UpstreamR.string.settings_bottom_sheet_reset_wallet_secondary_button_text))
        val minutesAgo = UpstreamR.plurals.transactions_screen_some_minutes_ago_message
        RuntimeEnvironment.setQualifiers("el")
        val resources = RuntimeEnvironment.getApplication().resources

        assertEquals("πριν από 1 λεπτό", resources.getQuantityString(minutesAgo, 1, 1))
        assertEquals("πριν από $SEVERAL λεπτά", resources.getQuantityString(minutesAgo, SEVERAL, SEVERAL))
    }

    @Test
    fun theLocaleConfigOffersEnglishAndEveryLanguageWeTranslate() {
        val folders = OurSources.resourceFolders()
        val translated = OurSources.languagesIn(folders)
        assertTrue("no Greek found in our modules; the scan looked in $folders", "el" in translated)

        val resources = RuntimeEnvironment.getApplication().resources
        val listed = MergedResources.localesIn(resources, AppR.xml.grnetlab_locales_config)

        assertEquals("grnetlab_locales_config.xml", setOf(ENGLISH) + translated, listed.toSet())
        assertEquals(
            "our flavour's manifest does not name the locale config, so Android offers no languages",
            "@xml/grnetlab_locales_config",
            OurSources.manifestApplication().getAttributeNS(ANDROID, "localeConfig"),
        )
    }

    private fun forEachConfiguration(check: (Resources, String) -> Unit) {
        CONFIGURATIONS.forEach { qualifiers ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            check(RuntimeEnvironment.getApplication().resources, qualifiers)
        }
    }

    private fun textIn(qualifiers: String, id: Int): String {
        RuntimeEnvironment.setQualifiers(qualifiers)
        return RuntimeEnvironment.getApplication().resources.getString(id)
    }

    private fun drawableOf(name: String, icon: IconDataUi): Int =
        requireNotNull(icon.resourceId) { "AppIcons.$name has no drawable" }

    private companion object {
        const val OUR_NAME = "GRNET Wallet Lab"
        const val OUR_LOGO = "grnetlab_logo"
        const val ENGLISH = "en"
        const val FOREGROUND = "foreground"
        const val MONOCHROME = "monochrome"
        const val DEFAULT_DENSITY = "mdpi"

        /** A count that takes a plural's `other` form in English and Greek. */
        const val SEVERAL = 5

        /** Light and dark, English and Greek, and three densities: Robolectric's default is mdpi. */
        val CONFIGURATIONS = listOf("en-notnight", "en-night-xxhdpi", "el-notnight-xxxhdpi", "el-night")
        val LOGOS = listOf("LogoIcon" to AppIcons.LogoIcon, "LogoIconAndText" to AppIcons.LogoIconAndText)
    }
}

private const val ANDROID = "http://schemas.android.com/apk/res/android"

/** What to do when Android picks another file than ours. */
private const val SAME_FOLDER = "if upstream renamed its file, rename ours; if it added a file that fits this " +
    "configuration better, put ours in a folder of the same name in $OUR_FLAVOUR_RES"

/** Reads compiled XML resources of the merged app, as Android resolves them now. */
private object MergedResources {

    fun adaptiveIconLayers(resources: Resources, id: Int): Map<String, Int> {
        val layers = mutableMapOf<String, Int>()
        elements(resources, id) { parser ->
            if (parser.name in setOf("foreground", "monochrome")) {
                layers[parser.name] = parser.getAttributeResourceValue(ANDROID, "drawable", 0)
            }
        }
        return layers
    }

    fun vectorName(resources: Resources, id: Int): String? {
        var name: String? = null
        elements(resources, id) { parser ->
            if (parser.name == "vector") name = parser.getAttributeValue(ANDROID, "name")
        }
        return name
    }

    /** Paths whose fill is a theme attribute (`?colorOnSurface`), so it changes with dark mode. */
    fun themedFills(resources: Resources, id: Int): Int {
        var count = 0
        elements(resources, id) { parser ->
            val fill = parser.getAttributeValue(ANDROID, "fillColor").orEmpty()
            if (parser.name == "path" && fill.startsWith("?")) count++
        }
        return count
    }

    fun localesIn(resources: Resources, id: Int): List<String> {
        val locales = mutableListOf<String>()
        elements(resources, id) { parser ->
            if (parser.name == "locale") locales += parser.getAttributeValue(ANDROID, "name")
        }
        return locales
    }

    fun nameOf(resources: Resources, id: Int?): String =
        if (id == null || id == 0) {
            "missing"
        } else {
            runCatching { resources.getResourceName(id) }.getOrDefault("#$id")
        }

    /** The file Android picks for a resource now, as the app's package names it (`res/drawable-night-v8/x.xml`). */
    fun fileOf(resources: Resources, id: Int): String =
        runCatching { TypedValue().also { resources.getValue(id, it, true) }.string?.toString() }.getOrNull()
            ?: "a file the test could not name"

    private fun elements(resources: Resources, id: Int, visit: (XmlResourceParser) -> Unit) {
        val xml = runCatching { resources.getXml(id) }.getOrElse { error ->
            val file = fileOf(resources, id)
            val message = "${nameOf(resources, id)} resolves to $file, not an XML file of ours; $SAME_FOLDER"
            throw AssertionError(message, error)
        }
        xml.use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) visit(parser)
            }
        }
    }
}
