// Stand-alone build for the CI stand-in recognition service.
// It is deliberately its own project so the app module is never touched.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "fake-recognizer"
include(":app")
