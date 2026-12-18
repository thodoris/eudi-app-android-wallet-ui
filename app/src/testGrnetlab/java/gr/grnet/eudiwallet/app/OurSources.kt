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

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The start of every name of ours that does not replace one of upstream's resources. */
internal const val OUR_PREFIX = "grnetlab_"

/** Our flavour's resources, from the repository's root. */
internal const val OUR_FLAVOUR_RES = "app/src/grnetlab/res"

/** Upstream's resources our flavour replaces by name, from the repository's root. */
internal val UPSTREAM_RES = listOf("resources-logic/src/main/res", "resources-logic/src/demo/res")

/** Upstream's texts, which our flavour translates (ADR-0011), from the repository's root. */
internal const val UPSTREAM_TEXTS = "resources-logic/src/main/res/values"

/**
 * A copy of upstream's `strings.xml` as it was when our translations were last made from it
 * (ADR-0011), without its lint attributes (the guard's G3 would read them as ours; see
 * grnetlab/docs/greek.md),
 * from the repository's root.
 */
internal const val TRANSLATED_FROM = "app/src/testGrnetlab/upstream-english"

/** Areas of our modules and their depth below `grnetlab/<area>`, as the settings script has them. */
private val MODULE_AREAS = listOf("platform" to 1, "pilots" to 2, "derived" to 2, "lab" to 2)
private val LANGUAGE_FOLDER = Regex("""values-([a-z]{2})(?:-r([A-Z]{2}))?""")
private val BCP47_FOLDER = Regex("""values-b\+([A-Za-z0-9+]+)""")

/**
 * Reads our sources: where our resources are and what they hold. [ResourceMistakes] looks for
 * mistakes in them.
 * Limits: texts are the translatable `<string>` and `<plurals>` elements of a folder's XML files
 * (`<string-array>` is not read), and a language is read only from
 * `values-<two letters>[-r<REGION>]` and `values-b+<tag>` folders, so `values-el-night` or a
 * three-letter language (`values-fil`) is not seen.
 */
internal object OurSources {

    /** The repository's root, found above the folder the test runs in. */
    val repository: File by lazy {
        val start = File("").absoluteFile
        generateSequence(start) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "grnetlab").isDirectory }
            ?: error("the repository's root was not found above $start")
    }

    /**
     * Our modules' `src/main/res` folders. The modules are found as the settings script
     * (`grnetlab/gradle/settings.gradle.kts`) finds them, by ADR-0004's folders:
     * `grnetlab/platform/<name>` and `grnetlab/<area>/<unit>/<name>` holding a
     * `build.gradle.kts`. Nothing else under `grnetlab/` is read.
     */
    fun moduleResourceFolders(root: File = repository): List<File> =
        MODULE_AREAS.flatMap { (area, depth) ->
            val folders = (1..depth).fold(listOf(File(root, "grnetlab/$area"))) { level, _ ->
                level.flatMap { it.listFiles { file: File -> file.isDirectory }?.sorted().orEmpty() }
            }
            folders.filter { File(it, "build.gradle.kts").isFile }
        }
            .map { File(it, "src/main/res") }
            .filter { it.isDirectory }

    /** Our resource folders: our modules' and our flavour's. */
    fun resourceFolders(root: File = repository): List<File> =
        (moduleResourceFolders(root) + File(root, OUR_FLAVOUR_RES)).filter { it.isDirectory }

    /** The `application` element of our flavour's manifest. */
    fun manifestApplication(root: File = repository): Element {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val file = File(root, "app/src/grnetlab/AndroidManifest.xml")
        return factory.newDocumentBuilder().parse(file).getElementsByTagName("application").item(0) as Element
    }

    /** The language of a `values-<lang>` folder (`el`, `el-GR`, `sr-Latn`), or null for others. */
    fun languageOf(folder: File): String? {
        val language = LANGUAGE_FOLDER.matchEntire(folder.name)?.let { match ->
            val (code, region) = match.destructured
            if (region.isEmpty()) code else "$code-$region"
        } ?: BCP47_FOLDER.matchEntire(folder.name)?.groupValues?.get(1)?.replace('+', '-')
        return language.takeIf { folder.isDirectory }
    }

    /** Every language the resource folders translate to. */
    fun languagesIn(resourceFolders: List<File>): Set<String> =
        resourceFolders.flatMap { translationsIn(it) }.mapNotNull { languageOf(it) }.toSet()

    /** The translation folders (`values-<lang>`) of one resource folder. */
    fun translationsIn(res: File): List<File> =
        res.listFiles().orEmpty().filter { languageOf(it) != null }.sorted()

    /** The `<string>` elements of every XML file in [folder], by name, but those marked `translatable="false"`. */
    fun stringsIn(folder: File): Map<String, String> =
        translatableIn(folder, "string").associate { it.getAttribute("name") to it.textContent }

    /**
     * The texts of a values folder: [stringsIn], and the `<plurals>` of its XML files, each by
     * name with its items by quantity, but those marked `translatable="false"`.
     */
    fun textsIn(folder: File): Texts {
        val plurals = translatableIn(folder, "plurals").associate { plurals ->
            val items = plurals.getElementsByTagName("item")
            val byQuantity = (0 until items.length).map { index -> items.item(index) as Element }
                .associate { item -> item.getAttribute("quantity") to item.textContent }
            plurals.getAttribute("name") to byQuantity
        }
        return Texts(stringsIn(folder), plurals)
    }

    /**
     * The names of the resources a values file declares (the children of its `<resources>`), but
     * those of the kinds in [except] (element names such as `string`).
     */
    fun namesIn(file: File, except: Set<String> = emptySet()): List<String> {
        val children = parse(file).documentElement.childNodes
        return (0 until children.length).map { children.item(it) }
            .filterIsInstance<Element>()
            .filter { it.tagName !in except }
            .map { it.getAttribute("name") }
            .filter { it.isNotEmpty() }
    }

    /** Every file under a resource folder. */
    fun filesIn(res: File): List<File> = res.walkTopDown().filter { it.isFile }.sorted().toList()

    private fun translatableIn(folder: File, tag: String): List<Element> {
        val files = folder.listFiles { file: File -> file.isFile && file.extension == "xml" }?.sorted().orEmpty()
        return files.flatMap { file ->
            val elements = parse(file).getElementsByTagName(tag)
            (0 until elements.length).map { index -> elements.item(index) as Element }
        }.filter { it.getAttribute("translatable") != "false" }
    }
}

/** The texts of a values folder: strings by name, and plurals by name and quantity. */
internal data class Texts(val strings: Map<String, String>, val plurals: Map<String, Map<String, String>>) {

    /**
     * The strings a translation must have: all but those that only point to another text
     * (`@string/name`), which follow the text they point to in every language.
     */
    val stringsToTranslate: Set<String>
        get() = strings.filterValues { !it.trim().startsWith("@string/") }.keys

    fun isEmpty(): Boolean = strings.isEmpty() && plurals.isEmpty()

    operator fun plus(other: Texts): Texts = Texts(strings + other.strings, plurals + other.plurals)

    companion object {
        val NONE = Texts(emptyMap(), emptyMap())
    }
}

private fun parse(file: File): Document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
