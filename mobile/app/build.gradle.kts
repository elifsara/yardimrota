plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)            // Room için kod üretici
    alias(libs.plugins.room)           // şema dosyaları (app/schemas) ve geçiş testleri
}

android {
    namespace = "com.yardimrota.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.yardimrota.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        // Emülatörden bilgisayardaki sunucu: 10.0.2.2. Gerçek telefonda bilgisayarın IP'si yazılır.
        buildConfigField("String", "API_TABAN_URL", "\"http://10.0.2.2:8000/\"")
        // Sunucu hazır olana kadar sahte API (H3–H5). Gerçek sunucuya geçince false yap.
        buildConfigField("boolean", "SAHTE_API", "true")
        // Sahte API "ornek" senaryosunu kullanır; gerçek sunucuda "s1" vb.
        buildConfigField("String", "SENARYO_ID", "\"ornek\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// Room şema geçmişi: commit edilir, MigrasyonTest bunlarla eski sürümden geçişi sınar.
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.osmdroid.android)
    implementation(libs.kotlinx.serialization.core)   // bkz. libs.versions.toml notu
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
