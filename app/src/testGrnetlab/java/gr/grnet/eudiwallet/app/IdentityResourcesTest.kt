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
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.IconDataUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import org.xmlpull.v1.XmlPullParser
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import eu.europa.ec.euidi.R as AppR
import eu.europa.ec.resourceslogic.R as UpstreamR
import gr.grnet.eudiwallet.setup.R as SetupR

/**
 * Our identity (ADR-0009): our flavour replaces upstream's launcher icon and logos by name, and
 * offers Greek for our screens. The checks read the merged app as Android resolves it, in light
 * and dark and in English and Greek, so a port that moves or renames upstream's art fails here.
 * Every check compares with a value a failed read cannot give (an id of ours, a name of ours, a
 * list that must hold Greek), and every scan of folders first checks that it found any.
 * Limits: the art itself, a launcher's mask or tint, a resource folder for a newer Android than
 * the test runs, and a new upstream screen that draws another resource are not seen here; the
 * phone check covers them, and Android's "App languages" list. The source checks read only
 * `values-<two letters>[-r<REGION>]` and `values-b+<tag>` folders (see [OurSources.languageOf]).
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
                val where = "${MergedResources.nameOf(resources, icon)} in $configuration"
                val foreground = MergedResources.nameOf(resources, layers[FOREGROUND])
                val monochrome = MergedResources.nameOf(resources, layers[MONOCHROME])

                assertEquals(
                    "$where: the foreground is $foreground, not ours",
                    AppR.drawable.grnetlab_ic_launcher_foreground,
                    layers[FOREGROUND],
                )
                assertEquals(
                    "$where: the monochrome layer is $monochrome, not ours",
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
                val drawn = MergedResources.nameOf(resources, drawable)

                assertEquals(
                    "AppIcons.$name in $configuration draws $drawn, which is not ours",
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
    fun greekShowsOurScreensInGreek() {
        val english = textIn("en", SetupR.string.grnetlab_setup_title)
        val greek = textIn("el", SetupR.string.grnetlab_setup_title)

        assertNotEquals("the setup screen's title is the same in Greek as in English", english, greek)
    }

    @Test
    fun theLocaleConfigOffersEnglishAndEveryLanguageWeTranslate() {
        val folders = OurSources.resourceFolders()
        val translated = folders
            .flatMap { res -> res.listFiles().orEmpty().mapNotNull(OurSources::languageOf) }
            .toSet()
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

    @Test
    fun everyTranslationHasEveryEnglishTextWithItsPlaceholders() {
        val translations = OurSources.resourceFolders().flatMap { res ->
            res.listFiles().orEmpty().filter { OurSources.languageOf(it) != null }.map { res to it }
        }
        assertTrue("no translation found in our modules", translations.isNotEmpty())
        val languages = translations.mapNotNull { (_, folder) -> OurSources.languageOf(folder) }.toSet()
        OurSources.resourceFolders().filter { OurSources.stringsIn(File(it, "values")).isNotEmpty() }.forEach { res ->
            val translated = translations.filter { it.first == res }.mapNotNull { OurSources.languageOf(it.second) }
            assertEquals("$res: texts not translated to every language we offer", languages, translated.toSet())
        }

        translations.forEach { (res, folder) ->
            val english = OurSources.stringsIn(File(res, "values"))
            val translated = OurSources.stringsIn(folder)

            assertEquals("${folder.path}: names differ from English", english.keys, translated.keys)
            english.forEach { (name, text) ->
                assertEquals(
                    "${folder.path}: $name has other placeholders than in English",
                    OurSources.placeholdersIn(text),
                    OurSources.placeholdersIn(translated.getValue(name)),
                )
            }
        }
    }

    @Test
    fun upstreamStillHasEveryResourceOurFlavourReplaces() {
        val replaced = OurSources.replacedResources()
        assertTrue("our flavour replaces none of upstream's resources", replaced.isNotEmpty())
        val upstream = OurSources.upstreamResources()

        replaced.forEach { (type, name) ->
            assertTrue(
                "$OUR_FLAVOUR_RES replaces $type/$name, which upstream no longer has in $UPSTREAM_RES; " +
                    "find upstream's new name and rename ours",
                type to name in upstream,
            )
        }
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
        val CONFIGURATIONS = listOf("en-notnight", "en-night", "el-notnight", "el-night")
        val LOGOS = listOf("LogoIcon" to AppIcons.LogoIcon, "LogoIconAndText" to AppIcons.LogoIconAndText)
    }
}

private const val ANDROID = "http://schemas.android.com/apk/res/android"
private const val OUR_PREFIX = "grnetlab_"
private const val OUR_FLAVOUR_RES = "app/src/grnetlab/res"
private val UPSTREAM_RES = listOf("resources-logic/src/main/res", "resources-logic/src/demo/res")

/** Areas of our modules and their depth below `grnetlab/<area>`, as the settings script has them. */
private val MODULE_AREAS = listOf("platform" to 1, "pilots" to 2, "derived" to 2, "lab" to 2)
private val PLACEHOLDER = Regex("""%(\d+\$)?[sd]""")
private val LANGUAGE_FOLDER = Regex("""values-([a-z]{2})(?:-r([A-Z]{2}))?""")
private val BCP47_FOLDER = Regex("""values-b\+([A-Za-z0-9+]+)""")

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

    private fun elements(resources: Resources, id: Int, visit: (XmlPullParser) -> Unit) {
        resources.getXml(id).use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) visit(parser)
            }
        }
    }
}

/** Reads our sources: the folders and files the merged app is built from. */
private object OurSources {

    private val repository: File by lazy {
        val start = File("").absoluteFile
        generateSequence(start) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "grnetlab").isDirectory }
            ?: error("the repository's root was not found above $start")
    }

    /**
     * Our modules' `src/main/res` folders, and our flavour's. The modules are found as the
     * settings script (`grnetlab/gradle/settings.gradle.kts`) finds them, by ADR-0004's
     * folders: `grnetlab/platform/<name>` and `grnetlab/<area>/<unit>/<name>` holding a
     * `build.gradle.kts`. Nothing else under `grnetlab/` is read.
     */
    fun resourceFolders(): List<File> {
        val modules = MODULE_AREAS.flatMap { (area, depth) ->
            val folders = (1..depth).fold(listOf(File(repository, "grnetlab/$area"))) { level, _ ->
                level.flatMap { it.listFiles { file: File -> file.isDirectory }?.sorted().orEmpty() }
            }
            folders.filter { File(it, "build.gradle.kts").isFile }
        }
        val all = modules.map { File(it, "src/main/res") } + File(repository, OUR_FLAVOUR_RES)
        return all.filter { File(it, "values").isDirectory }
    }

    /** Type and name of each resource file in our flavour that is not ours by name. */
    fun replacedResources(): Set<Pair<String, String>> =
        File(repository, OUR_FLAVOUR_RES).walkTopDown()
            .filter { it.isFile && !it.name.startsWith(OUR_PREFIX) && !typeOf(it).startsWith("values") }
            .map { typeOf(it) to it.nameWithoutExtension }
            .toSet()

    fun upstreamResources(): Set<Pair<String, String>> =
        UPSTREAM_RES.flatMap { path ->
            File(repository, path).walkTopDown()
                .filter { it.isFile }
                .map { typeOf(it) to it.nameWithoutExtension }
                .toList()
        }.toSet()

    fun manifestApplication(): Element {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val file = File(repository, "app/src/grnetlab/AndroidManifest.xml")
        return factory.newDocumentBuilder().parse(file).getElementsByTagName("application").item(0) as Element
    }

    fun stringsIn(folder: File): Map<String, String> {
        val file = File(folder, "strings.xml")
        if (!file.isFile) return emptyMap()
        val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            .getElementsByTagName("string")
        return (0 until strings.length).associate { index ->
            val element = strings.item(index) as Element
            element.getAttribute("name") to element.textContent
        }
    }

    fun placeholdersIn(text: String): List<String> =
        PLACEHOLDER.findAll(text).map { it.value }.sorted().toList()

    /**
     * The language of a `values-<lang>` folder (`el`, `el-GR`, `b+sr+Latn`), or null for others,
     * including a folder with more qualifiers (`values-el-night`) or a three-letter language
     * (`values-fil`), which the checks above then do not see.
     */
    fun languageOf(folder: File): String? {
        val language = LANGUAGE_FOLDER.matchEntire(folder.name)?.let { match ->
            val (code, region) = match.destructured
            if (region.isEmpty()) code else "$code-$region"
        } ?: BCP47_FOLDER.matchEntire(folder.name)?.groupValues?.get(1)?.replace('+', '-')
        return language.takeIf { folder.isDirectory }
    }

    /** A resource folder's type: `mipmap-anydpi-v26` is `mipmap`. */
    private fun typeOf(file: File): String = file.parentFile!!.name.substringBefore('-')
}
