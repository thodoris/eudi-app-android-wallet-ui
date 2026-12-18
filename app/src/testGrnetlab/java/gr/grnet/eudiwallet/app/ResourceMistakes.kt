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

/** The resource kinds a translation holds: [ResourceMistakes.inTranslations] reads them. */
private val TEXTS = setOf("string", "plurals")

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
     * one crashes the screen that formats it). A folder's English is its `values` folder's, plus
     * the texts [alsoTranslated] gives for it: upstream's, which our flavour translates.
     */
    fun inTranslations(resourceFolders: List<File>, alsoTranslated: Map<File, Texts> = emptyMap()): List<String> {
        fun englishOf(res: File): Texts = OurSources.textsIn(File(res, "values")) + (alsoTranslated[res] ?: Texts.NONE)
        val languages = OurSources.languagesIn(resourceFolders)
        val untranslated = resourceFolders.mapNotNull { res ->
            val lacking = languages - OurSources.translationsIn(res).mapNotNull(OurSources::languageOf).toSet()
            "$res: texts not translated to $lacking".takeIf { lacking.isNotEmpty() && !englishOf(res).isEmpty() }
        }
        val wrong = resourceFolders.flatMap { res ->
            val english = englishOf(res)
            OurSources.translationsIn(res).flatMap { folder -> inTranslation(english, folder) }
        }
        return untranslated + wrong
    }

    /**
     * Our resources whose name does not start with [OUR_PREFIX]: every file of our modules, and
     * every name in the values folders of our modules and our flavour. Our flavour's other files
     * replace upstream's by name; [notInUpstream] checks those. In our flavour's translation
     * folders (`values-el`), texts and plurals carry upstream's names on purpose (ADR-0011):
     * [inTranslations] holds each of them to upstream's or ours, so they are not read here; any
     * other resource there is.
     */
    fun unprefixed(moduleFolders: List<File>, flavour: File): List<String> {
        val files = moduleFolders.flatMap(OurSources::filesIn)
            .filter { !isValues(it) && !it.name.startsWith(OUR_PREFIX) }
            .map { "${it.path}: a file of ours whose name does not start with $OUR_PREFIX" }
        val ours = moduleFolders.flatMap(OurSources::filesIn).map { it to emptySet<String>() }
        val flavours = OurSources.filesIn(flavour).map { file ->
            val translation = file.parentFile?.let(OurSources::languageOf) != null
            file to if (translation) TEXTS else emptySet()
        }
        val names = (ours + flavours)
            .filter { (file, _) -> isValues(file) && file.extension == "xml" }
            .flatMap { (file, texts) ->
                OurSources.namesIn(file, except = texts).filterNot { it.startsWith(OUR_PREFIX) }
                    .map { "${file.path}: $it does not start with $OUR_PREFIX" }
            }
        return files + names
    }

    /**
     * Upstream's texts and plurals that differ from [translatedFrom], the English our
     * translations were made from: reworded, added, removed, or turned into a pointer to another
     * text or back. Names and placeholders alone ([inTranslations]) do not show a rewording.
     */
    fun changedSince(translatedFrom: Texts, upstream: Texts): List<String> {
        val strings = (translatedFrom.strings.keys + upstream.strings.keys)
            .filter { translatedFrom.strings[it] != upstream.strings[it] }.sorted()
        val plurals = (translatedFrom.plurals.keys + upstream.plurals.keys)
            .filter { translatedFrom.plurals[it] != upstream.plurals[it] }.sorted()
        return listOfNotNull(
            "texts: $strings".takeIf { strings.isNotEmpty() },
            "plurals: $plurals".takeIf { plurals.isNotEmpty() },
        )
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

    private fun inTranslation(english: Texts, folder: File): List<String> {
        if (english.isEmpty()) return listOf("$folder: a translation without English texts beside it")
        val translated = OurSources.textsIn(folder)
        val missing = english.stringsToTranslate - translated.strings.keys
        val extra = translated.strings.keys - english.strings.keys
        val missingPlurals = english.plurals.keys - translated.plurals.keys
        val extraPlurals = translated.plurals.keys - english.plurals.keys
        val names = listOfNotNull(
            "$folder: not translated: $missing".takeIf { missing.isNotEmpty() },
            "$folder: not in English: $extra".takeIf { extra.isNotEmpty() },
            "$folder: plurals not translated: $missingPlurals".takeIf { missingPlurals.isNotEmpty() },
            "$folder: plurals not in English: $extraPlurals".takeIf { extraPlurals.isNotEmpty() },
        )
        val placeholders = (english.strings.keys intersect translated.strings.keys).sorted().mapNotNull { name ->
            val expected = placeholdersIn(english.strings.getValue(name))
            val found = placeholdersIn(translated.strings.getValue(name))
            "$folder: $name has the placeholders $found, English has $expected".takeIf { found != expected }
        }
        return names + placeholders + inPlurals(english.plurals, translated.plurals, folder)
    }

    /**
     * Plural items whose placeholders differ from English: each item is compared with English's
     * item of the same quantity, or with English's `other` where English has no such quantity
     * (a language with more quantities than English).
     */
    private fun inPlurals(
        english: Map<String, Map<String, String>>,
        translated: Map<String, Map<String, String>>,
        folder: File,
    ): List<String> =
        (english.keys intersect translated.keys).sorted().flatMap { name ->
            val englishItems = english.getValue(name)
            translated.getValue(name).toSortedMap().mapNotNull { (quantity, text) ->
                val expected = placeholdersIn(englishItems[quantity] ?: englishItems["other"].orEmpty())
                val found = placeholdersIn(text)
                "$folder: $name ($quantity) has the placeholders $found, English has $expected"
                    .takeIf { found != expected }
            }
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
