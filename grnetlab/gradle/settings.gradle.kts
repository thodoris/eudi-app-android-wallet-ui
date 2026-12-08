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

// grnetlab: the fork's part of the settings, applied by hook H1 (settings.gradle.kts), whose
// other line includes our build logic grnetlab/build-logic in pluginManagement { }: the plugins
// grnetlab.app, grnetlab.core, grnetlab.adapter and grnetlab.feature (grnetlab/docs/adr/0004-*).
// This script:
// - includes each of our modules, found by its folder, so a new module edits no check file:
//   grnetlab/platform/<name> and grnetlab/<pilots|derived|lab>/<unit>/<name>, where <name> ends
//   in -core, -adapter or -feature and the folder holds a build.gradle.kts, becomes the project
//   :grnetlab-<name> (app/src/testGrnetlab's OurSources.kt, MODULE_AREAS, copies these areas and
//   depths to find our resources: change both);
// - fails the build when one of those modules does not apply our plugin of its kind
//   (grnetlab.core, grnetlab.adapter or grnetlab.feature), so none escapes the rules;
// - registers an empty task grnetlabCheck in the root project; each of our modules adds its own
//   (tests, coverage minimum), and `./gradlew grnetlabCheck` runs them all, also when there is
//   no module yet. The build logic's own tests run as a build of their own:
//   `./gradlew -p grnetlab/build-logic check`.
// Changing this file is a change to the checks: only the maintainer merges the pull request.

val grnetlabModuleName = Regex("[a-z][a-z0-9]*(-[a-z0-9]+)*-(core|adapter|feature)")

fun grnetlabModuleFolders(area: String, depth: Int): List<File> {
    var level = listOf(rootDir.resolve("grnetlab/$area"))
    repeat(depth) { level = level.flatMap { it.listFiles { f: File -> f.isDirectory }?.sorted().orEmpty() } }
    return level.filter { it.resolve("build.gradle.kts").isFile }
}

val grnetlabModules = listOf("platform" to 1, "pilots" to 2, "derived" to 2, "lab" to 2)
    .flatMap { (area, depth) -> grnetlabModuleFolders(area, depth) }

grnetlabModules.groupBy { it.name }.forEach { (name, folders) ->
    require(grnetlabModuleName.matches(name)) {
        "grnetlab: module folder ${folders.first().relativeTo(rootDir)} must be named " +
            "<words>-core, <words>-adapter or <words>-feature (lowercase, hyphens)"
    }
    require(folders.size == 1) {
        "grnetlab: two modules named $name: ${folders.joinToString { it.relativeTo(rootDir).path }}"
    }
    include(":grnetlab-$name")
    project(":grnetlab-$name").projectDir = folders.single()
}

val grnetlabPlugins = grnetlabModules.associate { folder ->
    ":grnetlab-${folder.name}" to "grnetlab." + folder.name.substringAfterLast('-')
}

gradle.afterProject {
    val plugin = grnetlabPlugins[path]
    if (plugin != null && !pluginManager.hasPlugin(plugin)) {
        throw GradleException(
            "grnetlab: $path does not apply $plugin; its plugins { } block names upstream's " +
                "recipe, then id(\"$plugin\") (grnetlab/docs/adr/0004-module-build-rules.md)"
        )
    }
}

gradle.rootProject {
    tasks.register("grnetlabCheck") {
        group = "verification"
        description = "The fork's checks: in each grnetlab module, its tests and coverage minimum."
    }
}
