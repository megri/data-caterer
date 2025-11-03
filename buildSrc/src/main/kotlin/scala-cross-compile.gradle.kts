import org.gradle.api.tasks.scala.ScalaCompile

/**
 * Convention plugin for Scala cross-compilation support.
 *
 * This plugin enables building projects for multiple Scala versions (2.12 and 2.13).
 * It uses a template substitution system for dependency resolution.
 *
 * Template variables in libs.versions.toml:
 * - ${scalaBinaryVersion} - Binary version (2.12 or 2.13)
 * - ${scalaFullVersion} - Full version (2.12.19 or 2.13.17)
 *
 * Usage:
 * - Build for Scala 2.12 (default): ./gradlew build
 * - Build for Scala 2.13: ./gradlew build -PscalaBinaryVersion=2.13
 *
 * Configure defaults in gradle.properties:
 * - scalaBinaryVersion=2.12
 * - scala-2.12-full=2.12.19
 * - scala-2.13-full=2.13.17
 */

plugins {
    scala
}

// Read Scala version from project properties
val scalaBinaryVersion = project.findProperty("scalaBinaryVersion")?.toString() ?: "2.12"

// Determine the full Scala version based on binary version
val scalaFullVersion = when (scalaBinaryVersion) {
    "2.12" -> project.findProperty("scala-2.12-full")?.toString() ?: "2.12.19"
    "2.13" -> project.findProperty("scala-2.13-full")?.toString() ?: "2.13.17"
    else -> throw GradleException("Unsupported Scala binary version: $scalaBinaryVersion. Supported versions are 2.12 and 2.13")
}

// Create replacement map for template substitution
val versionReplacements = mapOf(
    "scalaBinaryVersion" to scalaBinaryVersion,
    "scalaFullVersion" to scalaFullVersion
)

// Apply template substitution to all dependency resolutions
configurations.all {
    resolutionStrategy.eachDependency {
        var moduleName = requested.name
        var moduleVersion = requested.version ?: ""
        var hasReplacement = false

        // Replace all ${placeholder} patterns
        versionReplacements.forEach { (placeholder, value) ->
            val pattern = "\${$placeholder}"
            if (moduleName.contains(pattern)) {
                moduleName = moduleName.replace(pattern, value)
                hasReplacement = true
            }
            if (moduleVersion.contains(pattern)) {
                moduleVersion = moduleVersion.replace(pattern, value)
                hasReplacement = true
            }
        }

        // Only apply transformation if we actually replaced something
        if (hasReplacement) {
            useTarget("${requested.group}:${moduleName}:${moduleVersion}")
        }
    }
}

// Configure Scala compilation
tasks.withType<ScalaCompile>().configureEach {
    scalaCompileOptions.apply {
        additionalParameters = listOf(
            "-target:jvm-1.8",
            "-encoding", "UTF-8",
            "-deprecation",
            "-feature",
            "-unchecked",
            "-Xfatal-warnings",
            "-language:implicitConversions",
            "-language:higherKinds",
            "-language:existentials",
            "-language:postfixOps"
        )
    }
}

// Add Scala version suffix to artifact names
tasks.named<Jar>("jar") {
    val baseName = archiveBaseName.get()
    // Only add suffix if not already present
    if (!baseName.contains("_2.")) {
        archiveBaseName.set("${baseName}_${scalaBinaryVersion}")
    }
}

// Configure source sets for Scala
sourceSets {
    main {
        scala {
            setSrcDirs(listOf("src/main/scala", "src/main/java"))
        }
        java {
            setSrcDirs(emptyList<String>())
        }
    }
    test {
        scala {
            setSrcDirs(listOf("src/test/scala", "src/test/java"))
        }
        java {
            setSrcDirs(emptyList<String>())
        }
    }
}

// Export Scala version properties for use in build scripts
extensions.extraProperties["scalaBinaryVersion"] = scalaBinaryVersion
extensions.extraProperties["scalaFullVersion"] = scalaFullVersion

// Log the Scala version being used
logger.lifecycle("Project ${project.name} is configured for Scala $scalaBinaryVersion (full version: $scalaFullVersion)")
