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

import java.io.File

private val PLACEHOLDER = Regex("""%(\d+\$)?[sd]""")

/**
 * Finds mistakes in our resources, from what [OurSources] reads. Each function returns one line
 * per mistake, and none when there is none; `OurSourcesTest` shows each kind of mistake
 * found in folders made for it. Placeholders are `%s` and `%d`, with an optional position.
 */
internal object ResourceMistakes {

    /**
     * Mistakes in our translations: a folder with English texts that lacks a language another
     * folder has; a translation without English texts beside it; a translation whose names
     * differ from English, or whose text has other placeholders than the English one (a wrong
     * one crashes the screen that formats it).
     */
    fun inTranslations(resourceFolders: List<File>): List<String> {
        val languages = OurSources.languagesIn(resourceFolders)
        val untranslated = resourceFolders.mapNotNull { res ->
            val lacking = languages - OurSources.translationsIn(res).mapNotNull(OurSources::languageOf).toSet()
            "$res: texts not translated to $lacking"
                .takeIf { lacking.isNotEmpty() && OurSources.stringsIn(File(res, "values")).isNotEmpty() }
        }
        val wrong = resourceFolders.flatMap { res ->
            val english = OurSources.stringsIn(File(res, "values"))
            OurSources.translationsIn(res).flatMap { folder -> inTranslation(english, folder) }
        }
        return untranslated + wrong
    }

    /**
     * Our resources whose name does not start with [OUR_PREFIX]: every file of our modules, and
     * every name in the values folders of our modules and our flavour. Our flavour's other files
     * replace upstream's by name; [notInUpstream] checks those.
     */
    fun unprefixed(moduleFolders: List<File>, flavour: File): List<String> {
        val files = moduleFolders.flatMap(OurSources::filesIn)
            .filter { !isValues(it) && !it.name.startsWith(OUR_PREFIX) }
            .map { "${it.path}: a file of ours whose name does not start with $OUR_PREFIX" }
        val names = (moduleFolders + flavour).flatMap(OurSources::filesIn)
            .filter { isValues(it) && it.extension == "xml" }
            .flatMap { file ->
                OurSources.namesIn(file).filterNot { it.startsWith(OUR_PREFIX) }
                    .map { "${file.path}: $it does not start with $OUR_PREFIX" }
            }
        return files + names
    }

    /** The resources our flavour replaces by name (type and name): its files not named [OUR_PREFIX]. */
    fun replaced(flavour: File): Set<Pair<String, String>> =
        resourcesIn(listOf(flavour))
            .filter { (type, name) -> !type.startsWith("values") && !name.startsWith(OUR_PREFIX) }
            .toSet()

    /** The resources our flavour replaces that none of [upstreamFolders] has any more. */
    fun notInUpstream(flavour: File, upstreamFolders: List<File>): List<String> {
        val upstream = resourcesIn(upstreamFolders)
        return replaced(flavour).filter { it !in upstream }.map { (type, name) -> "$type/$name" }.sorted()
    }

    private fun inTranslation(english: Map<String, String>, folder: File): List<String> {
        if (english.isEmpty()) return listOf("$folder: a translation without English texts beside it")
        val translated = OurSources.stringsIn(folder)
        val missing = english.keys - translated.keys
        val extra = translated.keys - english.keys
        val names = listOfNotNull(
            "$folder: not translated: $missing".takeIf { missing.isNotEmpty() },
            "$folder: not in English: $extra".takeIf { extra.isNotEmpty() },
        )
        val placeholders = (english.keys intersect translated.keys).sorted().mapNotNull { name ->
            val expected = placeholdersIn(english.getValue(name))
            val found = placeholdersIn(translated.getValue(name))
            "$folder: $name has the placeholders $found, English has $expected".takeIf { found != expected }
        }
        return names + placeholders
    }

    private fun placeholdersIn(text: String): List<String> =
        PLACEHOLDER.findAll(text).map { it.value }.sorted().toList()

    private fun resourcesIn(folders: List<File>): Set<Pair<String, String>> =
        folders.flatMap(OurSources::filesIn).map { typeOf(it) to it.nameWithoutExtension }.toSet()

    /** Whether a resource file is in a values folder (`values`, `values-el`). */
    private fun isValues(file: File): Boolean = typeOf(file) == "values"

    /** A resource file's type, from its folder: `mipmap-anydpi-v26` is `mipmap`. */
    private fun typeOf(file: File): String = file.parentFile?.name.orEmpty().substringBefore('-')
}
