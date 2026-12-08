plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val syncWebUiAssets = tasks.register<Sync>("syncWebUiAssets") {
    from(rootProject.file("../web-ui"))
    into(layout.projectDirectory.dir("src/main/assets/web"))
}

tasks.named("preBuild").configure {
    dependsOn(syncWebUiAssets)
}

android {
    namespace = "co.dulpansr.minicloud"
    compileSdk = 35

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    defaultConfig {
        applicationId = "co.dulpansr.minicloud"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "0.1.3"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += setOf("**/libcloudflared.so")
        }
    }

    val localEnv = rootProject.file("../.env")
    val envValues = if (localEnv.isFile) {
        localEnv.readLines()
            .mapNotNull { line ->
                val value = line.trim()
                if (value.isEmpty() || value.startsWith("#") || !value.contains("=")) null
                else value.substringBefore("=").trim() to value.substringAfter("=").trim()
            }
            .toMap()
    } else {
        emptyMap()
    }
    fun buildConfigValue(name: String): String =
        envValues[name].orEmpty().replace("\\", "\\\\").replace("\"", "\\\"")

    defaultConfig {
        buildConfigField("String", "ENV_VAULT_URL", "\"${buildConfigValue("ENV_VAULT_URL")}\"")
        buildConfigField("String", "ENV_VAULT_KEY", "\"${buildConfigValue("ENV_VAULT_KEY")}\"")
    }
}

val copyDebugApkWithFriendlyName = tasks.register<Copy>("copyDebugApkWithFriendlyName") {
    dependsOn("packageDebug")
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    into(layout.buildDirectory.dir("outputs/named-apk"))
    rename { "dulpansr.apk" }
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    finalizedBy(copyDebugApkWithFriendlyName)
}

dependencies {
    val ktorVersion = "3.1.3"
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2025.03.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-cio:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
