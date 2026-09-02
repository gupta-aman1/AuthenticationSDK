plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    id("maven-publish") // First
}

group = "com.aman.authentication"   // Second
version = "1.0.0"

android {
    namespace = "com.example.core"
    compileSdk {
        version = release(36)
    }

    publishing {                               //Third
        singleVariant("release")
    }
    defaultConfig {
        minSdk = 24

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-core")
    implementation(libs.androidx.activity.compose)

    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.hilt.navigation.compose)
    // ROOM
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)

    ksp(libs.androidx.room.compiler)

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


    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

afterEvaluate {         //Four

    publishing {

        publications {

            create<MavenPublication>("release") {

                from(components["release"])

                groupId = "com.aman.authentication"

                artifactId = "core"

                version = "1.0.0"
            }
        }

        repositories {

            maven {

                name = "GitHubPackages"

                url = uri("https://maven.pkg.github.com/gupta-aman1/AuthenticationSDK")

                credentials {

                    username = project.findProperty("gpr.user")?.toString()
                        ?: System.getenv("GITHUB_USER")

                    password = project.findProperty("gpr.key")?.toString()
                        ?: System.getenv("GITHUB_TOKEN")
                }
            }
        }
    }
}