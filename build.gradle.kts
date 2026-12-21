import me.modmuss50.mpp.ReleaseType
import org.gradle.api.attributes.Usage

plugins {
    id("kursive.common-conventions")
    alias(libs.plugins.mod.publish)
    alias(libs.plugins.joystick)
    alias(libs.plugins.shadow) apply false
}

val modVersion = providers.gradleProperty("mod_version").get()
val minecraftVersion = libs.versions.minecraft.get()

val mavenScriptingInclude = configurations.create("mavenScriptingInclude") {
    isCanBeConsumed = false
    isCanBeResolved = true

    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
    }
}

@Suppress("AvoidDuplicateDependencies", "RedundantSuppression")
dependencies {
    implementation(libs.mod.menu)
    implementation(libs.yacl)

    include(implementation(libs.keybinds.get())!!)
    include(implementation(libs.simple.config.get())!!)
    include(implementation(projects.kursiveApi)!!)

    implementation(libs.bundles.kotlin.scripting)
    include(libs.bundles.kotlin.scripting)
    include(libs.bundles.kotlin.scripting.runtime)

    // `kotlin-scripting-dependencies-maven` uses Apache's maven resolver and some other dependencies which need to be present in the runtime classpath,
    // but loom's `include` isn't transitive so they have to be manually included here.
    // The exclusions are to prevent pulling in dependencies that are already in the runtime classpath of minecraft, which break the game in various ways when included in the mod.
    implementation(libs.kotlin.scripting.dependencies.maven) {
        exclude(group = "com.google.guava", module = "guava")
        exclude(group = "org.apache.commons", module = "commons-lang3")
        exclude(group = "com.google.inject", module = "guice")
    }
    mavenScriptingInclude(libs.kotlin.scripting.dependencies.maven) {
        exclude(group = "com.google.guava", module = "guava")
        exclude(group = "org.apache.commons", module = "commons-lang3")
        exclude(group = "com.google.inject", module = "guice")
    }
    // The resolver's dependency graph contains guice 4.2.2, which has issues with newer versions of java.
    // So we have to explicitly include a newer, compatible version of guice, while excluding it from the included dependencies above
    implementation(libs.guice) {
        exclude(group = "com.google.guava", module = "guava")
    }
    mavenScriptingInclude(libs.guice) {
        exclude(group = "com.google.guava", module = "guava")
    }

    localRuntime(libs.dev.auth)
}

mavenScriptingInclude.resolvedConfiguration.resolvedArtifacts.forEach { artifact ->
    dependencies.add(
        "include",
        "${artifact.moduleVersion.id.group}:${artifact.name}:${artifact.moduleVersion.id.version}"
    )
}

arcade {
    version = libs.versions.arcade
    modules("commands", "event-registry", "events-server", "events-client", "utils")
}

loom {
    runs {
        named("server") {
            runDirectory.set(layout.projectDirectory.dir("run/server"))
        }

        named("client") {
            runDirectory.set(layout.projectDirectory.dir("run/client"))
        }
    }
}

publishMods {
    file = tasks.jar.flatMap { it.archiveFile }
    changelog.set(
        """
        Update to 26.4
        """.trimIndent()
    )
    type = when {
        "alpha" in modVersion -> ReleaseType.ALPHA
        "beta" in modVersion -> ReleaseType.BETA
        else -> ReleaseType.STABLE
    }
    modLoaders.add("fabric")

    displayName = "Kursive $modVersion for $minecraftVersion"
    version = project.version.toString()

    modrinth {
        accessToken = providers.environmentVariable("MODRINTH_API_KEY")
        projectId = "y3pxdyS7"
        minecraftVersions.add(minecraftVersion)

        projectDescription = createProjectDescription()

        requires("P7dR8mSH")
        requires("Ha28R6CL")
        optional("1eAoo2KR")
    }
}

fun createProjectDescription(): String {
    var description = rootProject.file("README.md").readText()

    description = description.replace(Regex("""\[!([A-Z]+)]""")) { match ->
        val type = match.groupValues[1]
        "**${type.lowercase().replaceFirstChar(Char::uppercase)}:**"
    }
    description = description.replace(Regex("""<!-- #(end)?region [\w-]+ -->\n?"""), "")
    description = description.replace(Regex("""(?s)## Installing the Mod.*?(?=## Documentation)"""), "")
    val raw = "https://raw.githubusercontent.com/senseiwells/Kursive/HEAD/"
    description = description.replace(Regex("""(src|href)="\./"""), "$1=\"$raw")
        .replace(Regex("""]\((?!https?://|#)\.?/?"""), "]($raw")

    return description
}
