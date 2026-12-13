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
 * [OurSources] and [ResourceMistakes] on folders made for each case, so every source check of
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
    fun resourcesOfOursWithoutOurPrefixAreFound() {
        val module = temporary.newFolder("module")
        write(module, "drawable/grnetlab_fine.xml", "<vector/>")
        write(module, "drawable/ic_clash.xml", "<vector/>")
        write(module, "values/strings.xml", strings("grnetlab_fine" to "A", "generic_error" to "B"))
        val flavour = temporary.newFolder("flavour")
        write(flavour, "drawable/ic_logo_icon.xml", "<vector/>")
        write(flavour, "values/grnetlab_colors.xml", "<resources><color name=\"colorPrimary\">#000</color></resources>")

        assertEquals(
            listOf(
                "${File(module, "drawable/ic_clash.xml")}: a file of ours whose name does not start with grnetlab_",
                "${File(module, "values/strings.xml")}: generic_error does not start with grnetlab_",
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

    private fun write(folder: File, path: String, text: String) {
        val file = File(folder, path)
        file.parentFile?.mkdirs()
        file.writeText(text)
    }

    private fun strings(vararg texts: Pair<String, String>): String =
        texts.joinToString("", "<resources>", "</resources>") { (name, text) ->
            """<string name="$name">$text</string>"""
        }
}
