import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

plugins {
    id("com.android.application")
}

extensions.configure<ApplicationExtension> {
    namespace = "de.alkhemeia.sentinel.plugin.dnsshield"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "de.alkhemeia.sentinel.plugin.dnsshield"
        minSdk = 26
        targetSdk = 36
        versionCode = (project.findProperty("versionCode") as? String)?.trim()?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: "1.0.0"
    }

    signingConfigs {
        val envDataDir = System.getenv("DATA_DIR")
        val ksFile = (if (envDataDir != null) file("$envDataDir/keystores/sentinel-release.keystore") else null)?.takeIf { it.exists() }
            ?: file("${rootDir}/sentinel-release.keystore").takeIf { it.exists() }
            ?: file("${rootDir}/../../../../aia-sentinel-android/sentinel-release.keystore").takeIf { it.exists() }
            ?: file("${rootDir}/../../../../../data/keystores/sentinel-release.keystore").takeIf { it.exists() }

        val localProps = Properties().apply {
            val lpFile = rootProject.file("local.properties").takeIf { it.isFile }
                ?: file("${rootDir}/../../../../aia-sentinel-android/local.properties").takeIf { it.isFile }
            if (lpFile != null) {
                lpFile.inputStream().use { load(it) }
            }
        }
        val pwd = System.getenv("SENTINEL_KEYSTORE_PASSWORD")?.trim()?.takeIf { it.isNotEmpty() }
            ?: (project.findProperty("sentinelKeystorePassword") as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: localProps.getProperty("sentinelKeystorePassword")?.trim()?.takeIf { it.isNotEmpty() }

        if (ksFile != null && ksFile.exists() && pwd != null) {
            create("release") {
                storeFile = ksFile
                storePassword = pwd
                keyAlias = "sentinel-release"
                keyPassword = pwd
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            val releaseSigning = signingConfigs.findByName("release")?.takeIf { it.storeFile != null }
            signingConfig = releaseSigning ?: signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            signingConfig = signingConfigs.findByName("release")?.takeIf { it.storeFile != null } ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        aidl = false
    }
}

dependencies {
    implementation(project(":dns-shield-core"))
    implementation("androidx.core:core-ktx:1.19.1")
    testImplementation("junit:junit:4.13.2")
}
