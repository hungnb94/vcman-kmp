import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinxSerialization)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "SharedUI"
            isStatic = true
        }
    }

    android {
        namespace = "com.tekome.vcman.sharedUI"
        compileSdk =
            libs.versions.android.compileSdk
                .get()
                .toInt()
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.androidx.activity.compose)
        }
        iosMain.dependencies {
            implementation(libs.androidx.navigationevent.compose)
        }
        commonMain.dependencies {
            api(project(":sharedLogic"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.navigation.compose)
            implementation(libs.metrox.viewmodelCompose)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.compose.uiTest)
        }
        getByName("androidHostTest") {
            dependencies {
                implementation(libs.robolectric)
            }
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}

// Robolectric downloads its android-all jar from Maven Central at test time, outside Gradle's
// cache and retries, and CI runners get HTTP 429 there. Resolve the jar through Gradle instead
// and run Robolectric offline against it.
val robolectricRuntime by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    robolectricRuntime(libs.robolectric.androidAllInstrumented)
}

val syncRobolectricJars by tasks.registering(Sync::class) {
    val robolectricVersion = libs.versions.robolectric.asProvider().get()
    val checkedWith =
        libs.versions.robolectric.androidAllCheckedWith
            .get()
    inputs.property("robolectricVersion", robolectricVersion)
    inputs.property("androidAllCheckedWith", checkedWith)
    doFirst {
        check(robolectricVersion == checkedWith) {
            "robolectric is $robolectricVersion but robolectric-androidAll was checked against $checkedWith. " +
                "Set robolectric-androidAll in gradle/libs.versions.toml to the android-all-instrumented " +
                "version this Robolectric release uses for SDK 34, then set robolectric-androidAllCheckedWith " +
                "to $robolectricVersion."
        }
    }
    from(robolectricRuntime)
    into(layout.buildDirectory.dir("robolectric-jars"))
}

// Every Test task in this module is an Android host test (iOS tests are not Test tasks), so match
// by type rather than by task name: a renamed task must not silently go back to Maven Central.
tasks.withType<Test>().configureEach {
    val jarsDir = syncRobolectricJars.map { it.destinationDir.absolutePath }
    inputs.files(syncRobolectricJars).withPropertyName("robolectricJars").withNormalizer(ClasspathNormalizer::class.java)
    systemProperty("robolectric.offline", "true")
    jvmArgumentProviders.add(CommandLineArgumentProvider { listOf("-Drobolectric.dependency.dir=${jarsDir.get()}") })
}
