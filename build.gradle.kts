import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.1.20"
    id("org.jetbrains.intellij.platform") version "2.5.0"
}

// Configure Gradle IntelliJ Plugin
// Read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html
repositories {
    mavenCentral()

    intellijPlatform {
        defaultRepositories()
    }
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

kotlin {
    jvmToolchain(17)
}

dependencies {
    intellijPlatform {
        webstorm("2025.1")
        bundledPlugins("JavaScript", "JavaScriptDebugger")
        // WebStorm 2025.1 is build 251.23774.424, for which JetBrains publishes no test framework or
        // Java compiler artifacts: use the nearest published build of the same release
        testFramework(TestFrameworkType.Platform, version = "251.23774.430")
        javaCompiler("251.23774.430")
    }

    testImplementation("org.hamcrest:hamcrest:2.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.mockito:mockito-core:5.18.0")
}

intellijPlatform {
    pluginConfiguration {
        name = providers.gradleProperty("pluginName")
        version = providers.gradleProperty("pluginVersion")
        description = providers.gradleProperty("pluginDescription")
        changeNotes = providers.provider { latestReleaseNotesFile().readText() }

        ideaVersion {
            sinceBuild.set(providers.gradleProperty("pluginSinceBuild"))
        }
    }
}

fun latestReleaseNotesFile(): File {
    return fileTree("release_notes")
        .getFiles()
        .sorted()
        .last()
}
