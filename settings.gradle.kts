rootProject.name = "Vcman"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // Maven Central answers GitHub runners with HTTP 429 for Robolectric's 150 MB android-all
        // jar. Fetch it from Google's official read-only mirror of Maven Central instead.
        // exclusiveContent makes the mirror the only source on purpose: Gradle does not fall back
        // to the next repository when one is unreachable, so a fallback would not help anyway.
        exclusiveContent {
            forRepository {
                maven("https://maven-central.storage-download.googleapis.com/maven2") {
                    name = "MavenCentralGoogleMirror"
                }
            }
            filter { includeModule("org.robolectric", "android-all-instrumented") }
        }
    }
}

include(":androidApp")
include(":sharedLogic")
include(":sharedUI")
