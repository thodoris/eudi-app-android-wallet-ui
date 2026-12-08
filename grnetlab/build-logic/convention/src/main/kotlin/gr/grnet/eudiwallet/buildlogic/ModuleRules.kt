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

package gr.grnet.eudiwallet.buildlogic

// The dependency rules of our modules (grnetlab/docs/ARCHITECTURE.md, checks A1 and A3), as plain
// functions so that they are tested without a Gradle build. ModulePlugin applies them.

/** The three kinds of our modules: the name's ending, our plugin, and upstream's recipe under it. */
enum class ModuleKind(val suffix: String, val pluginId: String, val upstreamRecipe: String) {
    CORE("-core", "grnetlab.core", "project.jvm.library"),
    ADAPTER("-adapter", "grnetlab.adapter", "project.android.library"),
    FEATURE("-feature", "grnetlab.feature", "project.android.feature"),
}

/** The folders of our code under grnetlab/: platform holds modules, the others units of modules. */
enum class Area(val folder: String) {
    PLATFORM("platform"),
    PILOTS("pilots"),
    DERIVED("derived"),
    LAB("lab"),
}

/** A project of the build, as the rules see it. */
sealed interface Module {
    val path: String

    /** One of ours: grnetlab/platform/<name>, or grnetlab/<area>/<unit>/<name> with its [unit]. */
    data class Ours(
        override val path: String,
        val kind: ModuleKind,
        val area: Area,
        val unit: String?,
    ) : Module {
        val where: String get() = if (unit == null) area.folder else "${area.folder}/$unit"
    }

    /** Upstream's modules and the app. */
    data class Other(override val path: String) : Module

    companion object {
        /**
         * The module at [folder] (relative to the root, with '/'), or null for a folder under
         * grnetlab/ that is not laid out as one of ours.
         */
        fun of(path: String, folder: String): Module? {
            val parts = folder.split('/')
            if (parts.first() != "grnetlab") return Other(path)
            val area = Area.entries.firstOrNull { it.folder == parts.getOrNull(1) }
            val depth = if (area == Area.PLATFORM) PLATFORM_DEPTH else UNIT_DEPTH
            val name = parts.last()
            val kind = ModuleKind.entries.firstOrNull { name.endsWith(it.suffix) }
            return when {
                area == null || kind == null || parts.size != depth || path != ":grnetlab-$name" -> null
                else -> Ours(path, kind, area, if (area == Area.PLATFORM) null else parts[2])
            }
        }

        private const val PLATFORM_DEPTH = 3
        private const val UNIT_DEPTH = 4
    }
}

/** Upstream modules any of ours may use besides upstream's *-logic modules, and why. */
val UPSTREAM_ALLOWED: Map<String, Set<ModuleKind>> = mapOf(
    // Upstream's library recipe adds it to every module off its own list; guard check A2 keeps
    // upstream's screen code out of adapters.
    ":common-feature" to setOf(ModuleKind.ADAPTER, ModuleKind.FEATURE),
    // Upstream's feature recipe adds its test helpers.
    ":test-feature" to setOf(ModuleKind.FEATURE),
)

/**
 * Upstream screen modules that our platform screen modules may also use, and why: each wraps an
 * interactor of that module next to the screen it leads to (ADR-0002, update 2026-12-08). Pilot,
 * derived and lab screens may not.
 */
val UPSTREAM_SCREENS_FOR_PLATFORM: Map<String, String> = mapOf(
    ":dashboard-feature" to "the Settings entry wraps its SettingsInteractor (hook H5)",
    ":startup-feature" to "the start gate wraps its SplashInteractor",
)

/** Which kinds of ours each kind may depend on: screens → adapters → core. */
private val ALLOWED_KINDS: Map<ModuleKind, Set<ModuleKind>> = mapOf(
    ModuleKind.CORE to setOf(ModuleKind.CORE),
    ModuleKind.ADAPTER to setOf(ModuleKind.CORE, ModuleKind.ADAPTER),
    ModuleKind.FEATURE to setOf(ModuleKind.CORE, ModuleKind.ADAPTER),
)

/**
 * Compiler arguments upstream's recipe gives every module: opt-ins to two kotlinx.coroutines
 * markers. In a core module without coroutines the compiler warns that the marker is
 * unresolved, which is an error with warnings as errors; core code opts in where it uses them.
 */
val UPSTREAM_COROUTINES_OPT_INS: Set<String> = setOf(
    "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
    "-opt-in=kotlinx.coroutines.FlowPreview",
)

/** A core module's compiler arguments: upstream's, without its coroutines opt-ins. */
fun coreCompilerArgs(upstreamArgs: List<String>): List<String> =
    upstreamArgs.filterNot { it in UPSTREAM_COROUTINES_OPT_INS }

/** Library groups a core module's main code may use: Kotlin and kotlinx (coroutines). */
val CORE_LIBRARY_GROUPS: Set<String> = setOf("org.jetbrains.kotlin", "org.jetbrains.kotlinx")

/** Why [from] may not depend on the project [to], or null when it may. */
fun dependencyViolation(from: Module.Ours, to: Module): String? = when {
    to.path == from.path -> null
    else -> when (to) {
        is Module.Other -> upstreamViolation(from, to.path)
        is Module.Ours -> kindViolation(from, to) ?: areaViolation(from, to)
    }
}

/** Why [from]'s main code may not use a library of [group], or null when it may. */
fun libraryViolation(from: Module.Ours, group: String?): String? =
    if (from.kind == ModuleKind.CORE && group !in CORE_LIBRARY_GROUPS) {
        "a core module's main code uses only ${CORE_LIBRARY_GROUPS.joinToString()} libraries (A1)"
    } else {
        null
    }

private fun upstreamViolation(from: Module.Ours, path: String): String? = when {
    from.kind == ModuleKind.CORE -> "a core module depends on no upstream module (A1)"
    path.endsWith("-logic") -> null
    from.kind in UPSTREAM_ALLOWED[path].orEmpty() -> null
    isPlatformScreen(from) && path in UPSTREAM_SCREENS_FOR_PLATFORM -> null
    else ->
        "a ${from.kind.label} module in ${from.where} may use upstream's *-logic modules" +
            allowedExtras(from) + ", not $path (A3)"
}

private fun isPlatformScreen(module: Module.Ours): Boolean =
    module.kind == ModuleKind.FEATURE && module.area == Area.PLATFORM

private fun allowedExtras(from: Module.Ours): String {
    val forKind = UPSTREAM_ALLOWED.filterValues { from.kind in it }.keys
    val forPlatform = if (isPlatformScreen(from)) UPSTREAM_SCREENS_FOR_PLATFORM.keys else emptySet()
    return (forKind + forPlatform).joinToString("") { " and $it" }
}

private fun kindViolation(from: Module.Ours, to: Module.Ours): String? {
    val allowed = ALLOWED_KINDS.getValue(from.kind)
    return if (to.kind in allowed) {
        null
    } else {
        "a ${from.kind.label} module may depend on ${allowed.joinToString(" and ") { it.label }} " +
            "modules only, not on the ${to.kind.label} module ${to.path} (A3)"
    }
}

private fun areaViolation(from: Module.Ours, to: Module.Ours): String? = when {
    to.area == from.area && to.unit == from.unit -> null
    to.area == Area.PLATFORM -> null
    from.area == Area.PLATFORM ->
        "platform code depends on no pilot, derived or lab module, not on ${to.path} in ${to.where} (A3)"
    else ->
        "code in ${from.where} may depend on platform modules and on its own, " +
            "not on ${to.path} in ${to.where} (A3)"
}

private val ModuleKind.label: String get() = name.lowercase()
