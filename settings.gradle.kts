pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            name = "PICOSpatial"
            url = uri("https://artifact.bytedance.com/repository/Volcengine")
            content { includeGroupByRegex("com[.]pico.*") }
        }
    }
}
rootProject.name = "EnoughRoom"
include(":app")
