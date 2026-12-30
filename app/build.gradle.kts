plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    jacoco
}


jacoco {
    toolVersion = "0.8.13"
}

android {
    namespace = "com.example.jmd"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.jmd"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    testOptions {

        unitTests {

            isIncludeAndroidResources = true

            all {

                it.extensions.configure(JacocoTaskExtension::class) {

                    isIncludeNoLocationClasses = true

                    excludes = listOf(
                        "jdk.internal.*"
                    )
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }

    // The language is selected inside the app, so every phone needs all of them.
    // By default Play installs only the languages the phone itself is set to.
    bundle {
        language {
            enableSplit = false
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/LICENSE-notice.md"
        }
    }
}

dependencies {
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui)
    implementation(libs.core.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // ---------- KTOR ----------
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.client.logging)

    // ---------- DATASTORE ----------
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.datastore.proto)

    // ---------- SERIALIZATION ----------
    implementation(libs.kotlinx.serialization.json)


    // ---------- VIEWMODEL (COMMON) ----------
    implementation(libs.androidx.lifecycle.viewmodel.ktx)

    // ---------- VIEWMODEL + COMPOSE ----------
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // ---------- LIFECYCLE (already added by you) ----------
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // ---------- HILT ----------
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // ---------- HILT + COMPOSE ----------
    implementation(libs.androidx.hilt.navigation.compose)

    // ---------- VIEWMODEL ----------
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // ROOM
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)

    ksp(libs.androidx.room.compiler)
    testImplementation(libs.androidx.room.testing)

    implementation("com.google.code.gson:gson:2.10.1")


    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.barcode)


    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)

    implementation(libs.opencv)

    implementation("com.google.accompanist:accompanist-permissions:0.34.0")
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation(libs.junit)

    testImplementation(libs.kotlinx.coroutines.test)
   // testImplementation(libs.mockk)
    // Unit Testing
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.google.truth)
    testImplementation(libs.androidx.core.testing)
    testImplementation(libs.junit)

    // Instrumented Testing
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.core.testing)
    testImplementation(libs.androidx.core.testing)
    testImplementation(libs.google.truth)

    testImplementation(libs.gson)
    // Robolectric
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    implementation(project(":authentication"))
    implementation(project(":core"))
}


tasks.register<JacocoReport>("jacocoTestReport") {

    dependsOn("testDebugUnitTest")

    reports {

        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }

    val excludes = listOf(

        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",

        "**/*Test*.*",
        "**/*Preview*.*",

        "**/*ComposableSingletons*.*",

        "**/*Hilt*.*",
        "**/*_Factory*.*",
        "**/*_MembersInjector*.*",
        "**/*_Provide*Factory*.*",
        "**/*Module*.*",

        "**/*Directions*.*",
        "**/*Args*.*",

        "**/*Dao_Impl*.*",
        "**/*Database_Impl*.*",

        "**/*JsonAdapter*.*",
        "**/*Serializer*.*",

        "**/*Companion*.*",

        "**/*\$Lambda$*.*",
        "**/*\$inlined$*.*",

        "**/di/**",
        "**/theme/**",

        "**/*Application*.*"
    )

    val kotlinClasses =
        fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
            exclude(excludes)
        }

    val javaClasses =
        fileTree(layout.buildDirectory.dir("intermediates/javac/debug/classes")) {
            exclude(excludes)
        }

    classDirectories.setFrom(
        files(
            kotlinClasses,
            javaClasses
        )
    )

    sourceDirectories.setFrom(
        files(
            "src/main/java",
            "src/main/kotlin"
        )
    )

    executionData.setFrom(
        fileTree(layout.buildDirectory) {

            include(
                "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec",
                "jacoco/testDebugUnitTest.exec",
                "**/*.exec",
                "**/*.ec"
            )
        }
    )
}