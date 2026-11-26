pluginManagement {
    repositories { gradlePluginPortal(); mavenCentral() }
}
dependencyResolutionManagement {
    repositories { mavenCentral() }
}
rootProject.name = "vedic-web"

// The calculation engine is NOT copied here: the website compiles the very same sources as the Android app.
// Default: the app project sits next to this folder. Override with -PvedicAppDir=... or in gradle.properties.
val vedicAppDir = file(providers.gradleProperty("vedicAppDir").getOrElse("../VedicApp"))
require(vedicAppDir.resolve("engine").isDirectory) { "Android project not found at $vedicAppDir. Set -PvedicAppDir=<path>." }
include(":engine")
project(":engine").projectDir = vedicAppDir.resolve("engine")
gradle.extra["vedicAppDir"] = vedicAppDir
