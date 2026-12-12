import java.util.Properties

plugins { id("com.android.application") }

// Release signing: keystore.properties locally, KEYSTORE_* env vars in CI,
// otherwise the debug key so the project still builds for anyone.
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(prop: String, env: String): String? = keystoreProps.getProperty(prop) ?: System.getenv(env)
val releaseStoreFile: String? = signingValue("storeFile", "KEYSTORE_FILE")

android {
    namespace = "dev.prxmi.notes"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.prxmi.notes"
        minSdk = 29
        targetSdk = 36
        // CI sets BUILD_NUMBER to the workflow run number, so every release upgrades the last.
        val build = System.getenv("BUILD_NUMBER")?.toIntOrNull() ?: 1
        versionCode = build
        versionName = "1.$build"
    }
    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
}
