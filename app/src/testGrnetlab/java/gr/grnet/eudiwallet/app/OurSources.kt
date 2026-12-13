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

/** Areas of our modules and their depth below `grnetlab/<area>`, as the settings script has them. */
private val MODULE_AREAS = listOf("platform" to 1, "pilots" to 2, "derived" to 2, "lab" to 2)
private val LANGUAGE_FOLDER = Regex("""values-([a-z]{2})(?:-r([A-Z]{2}))?""")
private val BCP47_FOLDER = Regex("""values-b\+([A-Za-z0-9+]+)""")

/**
 * Reads our sources: where our resources are and what they hold. [ResourceMistakes] looks for
 * mistakes in them.
 * Limits: texts are the translatable `<string>` elements of a folder's XML files (`<plurals>`
 * and `<string-array>` are not read), and a language is read only from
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
    fun stringsIn(folder: File): Map<String, String> {
        val files = folder.listFiles { file: File -> file.isFile && file.extension == "xml" }?.sorted().orEmpty()
        return files.flatMap { file ->
            val strings = parse(file).getElementsByTagName("string")
            (0 until strings.length).map { index -> strings.item(index) as Element }
        }
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }
    }

    /** The names of the resources a values file declares (the children of its `<resources>`). */
    fun namesIn(file: File): List<String> {
        val children = parse(file).documentElement.childNodes
        return (0 until children.length).map { children.item(it) }
            .filterIsInstance<Element>()
            .map { it.getAttribute("name") }
            .filter { it.isNotEmpty() }
    }

    /** Every file under a resource folder. */
    fun filesIn(res: File): List<File> = res.walkTopDown().filter { it.isFile }.sorted().toList()
}

private fun parse(file: File): Document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
