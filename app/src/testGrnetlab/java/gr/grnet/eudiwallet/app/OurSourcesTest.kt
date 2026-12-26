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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * [OurSources], [ResourceMistakes] and [NewUpstreamTexts] on folders made for each case, so every source check of
 * `IdentitySourcesTest` is seen finding the mistakes it is there for, and its scans are seen
 * reading what they should and nothing else.
 */
class OurSourcesTest {

    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun moduleFoldersAreFoundAsTheSettingsScriptFindsThem() {
        val root = temporary.root
        write(root, "grnetlab/platform/one-feature/build.gradle.kts", "")
        write(root, "grnetlab/platform/one-feature/src/main/res/values/strings.xml", strings())
        write(root, "grnetlab/pilots/pilot/two-adapter/build.gradle.kts", "")
        write(root, "grnetlab/pilots/pilot/two-adapter/src/main/res/values/strings.xml", strings())
        // Not modules: no build script, a folder outside the areas, a module without resources.
        write(root, "grnetlab/platform/three-feature/src/main/res/values/strings.xml", strings())
        write(root, "grnetlab/docs/four-core/build.gradle.kts", "")
        write(root, "grnetlab/docs/four-core/src/main/res/values/strings.xml", strings())
        write(root, "grnetlab/platform/five-core/build.gradle.kts", "")

        assertEquals(
            listOf(
                File(root, "grnetlab/platform/one-feature/src/main/res"),
                File(root, "grnetlab/pilots/pilot/two-adapter/src/main/res"),
            ),
            OurSources.moduleResourceFolders(root),
        )
    }

    @Test
    fun languagesAreReadOnlyFromLanguageFolders() {
        val res = temporary.newFolder("res")
        val folders = listOf(
            "values", "values-el", "values-en-rGB", "values-b+sr+Latn", "values-night", "values-el-night", "drawable",
        )
        folders.forEach { File(res, it).mkdirs() }
        write(res, "values-de", "a file, not a folder")

        assertEquals(setOf("el", "en-GB", "sr-Latn"), OurSources.languagesIn(listOf(res)))
    }

    @Test
    fun textsAreReadFromEveryXmlFileOfAFolder() {
        val values = temporary.newFolder("values")
        write(values, "grnetlab_setup.xml", strings("a" to "A"))
        write(
            values,
            "strings.xml",
            """<resources><string name="b">B</string><string name="x" translatable="false">X</string>""" +
                """<color name="c">#000</color></resources>""",
        )
        write(values, "notes.txt", strings("d" to "D"))

        assertEquals(mapOf("a" to "A", "b" to "B"), OurSources.stringsIn(values))
    }

    @Test
    fun pluralsAreReadWithTheirQuantities() {
        val values = temporary.newFolder("values")
        write(
            values,
            "strings.xml",
            "<resources>" + plurals("p", "one" to "%d minute", "other" to "%d minutes") +
                """<plurals name="x" translatable="false"><item quantity="other">X</item></plurals>""" +
                string("s", "S") + "</resources>",
        )

        val texts = OurSources.textsIn(values)

        assertEquals(mapOf("p" to mapOf("one" to "%d minute", "other" to "%d minutes")), texts.plurals)
        assertEquals(mapOf("s" to "S"), texts.strings)
    }

    @Test
    fun translationsOfUpstreamsTextsAreCheckedAgainstUpstream() {
        val upstream = Texts(
            strings = mapOf("a" to "Hello %1\$s", "b" to "B", "alias" to "@string/a"),
            plurals = mapOf("p" to mapOf("one" to "%d minute", "other" to "%d minutes"), "r" to mapOf("other" to "R")),
        )
        val good = temporary.newFolder("good")
        write(good, "values/grnetlab_colors.xml", "<resources><color name=\"grnetlab_c\">#000</color></resources>")
        write(
            good,
            "values-el/texts.xml",
            "<resources>" + plurals("p", "one" to "%d λεπτό", "other" to "%d λεπτά") + plurals("r", "other" to "Ρ") +
                string("a", "Γεια %1\$s") + string("b", "Β") + "</resources>",
        )
        val wrong = temporary.newFolder("wrong")
        write(
            wrong,
            "values-el/texts.xml",
            "<resources>" + plurals("p", "one" to "%d λεπτό", "few" to "λεπτά", "other" to "λεπτά") +
                plurals("q", "other" to "Q") +
                string("a", "Γεια %2\$s") + string("c", "C") + "</resources>",
        )
        val greek = File(wrong, "values-el")

        // A folder whose English is only upstream's still needs every language our others have.
        val untranslated = temporary.newFolder("untranslated")

        assertEquals(
            emptyList<String>(),
            ResourceMistakes.inTranslations(listOf(good), mapOf(good to upstream)),
        )
        assertEquals(
            listOf("$untranslated: texts not translated to [el]"),
            ResourceMistakes.inTranslations(
                listOf(good, untranslated),
                mapOf(good to upstream, untranslated to upstream),
            ),
        )
        assertEquals(
            listOf(
                "$greek: not translated: [b]",
                "$greek: not in English: [c]",
                "$greek: plurals not translated: [r]",
                "$greek: plurals not in English: [q]",
                "$greek: a has the placeholders [%2\$s], English has [%1\$s]",
                // English has no "few": the item is held to English's "other".
                "$greek: p (few) has the placeholders [], English has [%d]",
                "$greek: p (other) has the placeholders [], English has [%d]",
            ),
            ResourceMistakes.inTranslations(listOf(wrong), mapOf(wrong to upstream)),
        )
    }

    @Test
    fun translationsWithEachKindOfMistakeAreFound() {
        val good = temporary.newFolder("good")
        write(good, "values/texts.xml", strings("a" to "Hello %1\$s"))
        write(good, "values-el/texts.xml", strings("a" to "Γεια %1\$s"))
        val wrong = temporary.newFolder("wrong")
        write(wrong, "values/strings.xml", strings("a" to "Hello %1\$s", "b" to "B"))
        write(wrong, "values-el/strings.xml", strings("a" to "Γεια %2\$s", "c" to "C"))
        val untranslated = temporary.newFolder("untranslated")
        write(untranslated, "values/strings.xml", strings("d" to "D"))
        val alone = temporary.newFolder("alone")
        write(alone, "values/grnetlab_colors.xml", "<resources><color name=\"grnetlab_c\">#000</color></resources>")
        write(alone, "values-el/strings.xml", strings("e" to "E"))
        val noEnglish = temporary.newFolder("noEnglish")
        write(noEnglish, "values-el/strings.xml", strings("f" to "F"))
        val greek = File(wrong, "values-el")

        assertEquals(
            listOf(
                "$untranslated: texts not translated to [el]",
                "$greek: not translated: [b]",
                "$greek: not in English: [c]",
                "$greek: a has the placeholders [%2\$s], English has [%1\$s]",
                "${File(alone, "values-el")}: a translation without English texts beside it",
                "${File(noEnglish, "values-el")}: a translation without English texts beside it",
            ),
            ResourceMistakes.inTranslations(listOf(good, wrong, untranslated, alone, noEnglish)),
        )
    }

    @Test
    fun upstreamsTextsChangedSinceTheTranslationAreNamed() {
        val translatedFrom = Texts(
            strings = mapOf("a" to "Hello", "b" to "@string/a", "c" to "C", "same" to "S"),
            plurals = mapOf("p" to mapOf("other" to "%d minutes"), "kept" to mapOf("other" to "K")),
        )
        val upstream = Texts(
            strings = mapOf("a" to "Hello!", "b" to "B", "d" to "D", "same" to "S"),
            plurals = mapOf("p" to mapOf("other" to "%d mins"), "kept" to mapOf("other" to "K")),
        )

        assertEquals(emptyList<String>(), ResourceMistakes.changedSince(upstream, upstream))
        assertEquals(
            listOf("texts: [a, b, c, d]", "plurals: [p]"),
            ResourceMistakes.changedSince(translatedFrom, upstream),
        )
    }

    @Test
    fun changedUpstreamTextsAreMistakesUnlessTheRehearsalListsThem() {
        val changes = listOf("texts: [a]", "plurals: [p]")
        val report = temporary.newFile("summary.md").apply { writeText("before") }

        assertEquals(changes, NewUpstreamTexts.mistakesIn(changes, report = null))
        assertEquals(emptyList<String>(), NewUpstreamTexts.mistakesIn(emptyList(), report))
        assertEquals("before", report.readText())
        assertEquals(emptyList<String>(), NewUpstreamTexts.mistakesIn(changes, report))
        assertEquals(
            listOf("before", "", "### Texts to translate at the next port", "", "- texts: [a]", "- plurals: [p]"),
            report.readLines(),
        )
    }

    @Test
    fun resourcesOfOursWithoutOurPrefixAreFound() {
        val module = temporary.newFolder("module")
        write(module, "drawable/grnetlab_fine.xml", "<vector/>")
        write(module, "drawable/ic_clash.xml", "<vector/>")
        write(module, "values/strings.xml", strings("grnetlab_fine" to "A", "generic_error" to "B"))
        write(module, "values-el/strings.xml", strings("grnetlab_fine" to "Α", "generic_error" to "Β"))
        val flavour = temporary.newFolder("flavour")
        write(flavour, "drawable/ic_logo_icon.xml", "<vector/>")
        write(flavour, "values/grnetlab_colors.xml", "<resources><color name=\"colorPrimary\">#000</color></resources>")
        // Our flavour's texts in a translation carry upstream's names (inTranslations checks
        // them); any other resource there is held to our prefix.
        write(
            flavour,
            "values-el/grnetlab_upstream_texts.xml",
            "<resources>" + string("generic_cancel", "Ακύρωση") + plurals("p", "other" to "Π") +
                """<color name="colorPrimary">#000</color></resources>""",
        )

        assertEquals(
            listOf(
                "${File(module, "drawable/ic_clash.xml")}: a file of ours whose name does not start with grnetlab_",
                "${File(module, "values-el/strings.xml")}: generic_error does not start with grnetlab_",
                "${File(module, "values/strings.xml")}: generic_error does not start with grnetlab_",
                "${File(flavour, "values-el/grnetlab_upstream_texts.xml")}: colorPrimary does not start with grnetlab_",
                "${File(flavour, "values/grnetlab_colors.xml")}: colorPrimary does not start with grnetlab_",
            ),
            ResourceMistakes.unprefixed(listOf(module), flavour),
        )
    }

    @Test
    fun replacedResourcesThatUpstreamNoLongerHasAreFound() {
        val flavour = temporary.newFolder("flavour")
        write(flavour, "drawable/ic_logo_icon.xml", "<vector/>")
        write(flavour, "mipmap-anydpi-v26/ic_launcher.xml", "<adaptive-icon/>")
        write(flavour, "drawable/grnetlab_ours.xml", "<vector/>")
        write(flavour, "values/grnetlab_colors.xml", "<resources/>")
        val upstream = temporary.newFolder("upstream")
        write(upstream, "drawable-night/ic_logo_icon.xml", "<vector/>")

        assertEquals(listOf("mipmap/ic_launcher"), ResourceMistakes.notInUpstream(flavour, listOf(upstream)))
    }
}

private fun write(folder: File, path: String, text: String) {
    val file = File(folder, path)
    file.parentFile?.mkdirs()
    file.writeText(text)
}

private fun strings(vararg texts: Pair<String, String>): String =
    texts.joinToString("", "<resources>", "</resources>") { (name, text) -> string(name, text) }

private fun string(name: String, text: String): String = """<string name="$name">$text</string>"""

private fun plurals(name: String, vararg items: Pair<String, String>): String =
    items.joinToString("", """<plurals name="$name">""", "</plurals>") { (quantity, text) ->
        """<item quantity="$quantity">$text</item>"""
    }
