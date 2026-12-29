import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)            // Room için kod üretici
    alias(libs.plugins.room)           // şema dosyaları (app/schemas) ve geçiş testleri
}

// Kişiye özel ayarlar mobile/local.properties'ten okunur (commit edilmez). Yoksa varsayılanlar geçerli.
// Örnek (gerçek telefon, gerçek sunucu):
//   yardimrota.sunucu=http://192.168.1.20:8000/
//   yardimrota.sahteApi=false
val yerelAyarlar = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun ayar(ad: String, varsayilan: String): String =
    (project.findProperty(ad) as String?) ?: yerelAyarlar.getProperty(ad) ?: varsayilan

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

        // Emülatörden bilgisayardaki sunucu: 10.0.2.2. Gerçek telefonda local.properties'e bilgisayarın IP'si yazılır.
        buildConfigField("String", "API_TABAN_URL", "\"${ayar("yardimrota.sunucu", "http://10.0.2.2:8000/")}\"")
        // true: sunucu olmadan örnek veri (ekran geliştirme). Gerçek sunucu için local.properties'te false.
        buildConfigField("boolean", "SAHTE_API", ayar("yardimrota.sahteApi", "true"))
        // Sahte API "ornek" senaryosunu kullanır; gerçek sunucuda "s1" vb.
        // Telsiz benzeticisi (mobile/araclar/telsiz_benzetici.py); "" ise telsiz kapalı. USB ile: adb reverse tcp:8001 tcp:8001
        buildConfigField("String", "TELSIZ_ADRES", "\"${ayar("yardimrota.telsiz", "")}\"")
        buildConfigField("String", "SENARYO_ID", "\"${ayar("yardimrota.senaryo", "ornek")}\"")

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
    // Gösterim hesapları tek yerde: data/demo/hesaplar.json (sahte sunucu okur, sunucu araçla yükler)
    sourceSets["main"].assets.srcDir("../../data/demo")
    // Sahte sunucunun vereceği sokak ağı: sunucunun kullandığı dosyanın aynısı
    sourceSets["main"].assets.srcDir("../../backend/app/planlama/veri")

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
