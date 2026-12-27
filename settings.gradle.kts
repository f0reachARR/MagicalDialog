plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "MagicalDialog"
include("api", "core", "plugin", "examples:shop")
