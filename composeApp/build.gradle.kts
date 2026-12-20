import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

kotlin {
    androidTarget { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    // iPhone: derleme yalnız Mac'te (bulut Mac / GitHub Actions macOS) yapılır
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "ComposeApp"; isStatic = true }
    }
    // Yalnız bilgisayarda ekran görüntüsü almak için (test): gradle :composeApp:ekranlar
    jvm("masaustu")
    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.components.resources)
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.10.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
            implementation("androidx.exifinterface:exifinterface:1.3.7")
            // Yazı tanıma (OCR): Google ML Kit, model uygulamanın içinde → internetsiz çalışır, Türkçe harfler dahil (Latin)
            implementation("com.google.mlkit:text-recognition:16.0.1")
            // Reklam: yalnız kitaplık ekranının altında şerit (okurken ve PDF yaparken reklam yok)
            implementation("com.google.android.gms:play-services-ads:23.6.0")
            // Sayfa düzenle / PDF birleştir: sayfaları resme çevirmeden kopyalar (Apache PDFBox'ın Android uyarlaması)
            implementation("com.tom-roush:pdfbox-android:2.0.27.0")
        }
        val masaustuMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation("org.apache.pdfbox:pdfbox:3.0.3")
            }
        }
    }
}

compose.resources { packageOfResClass = "com.celikgames.pdfoku.kaynak" }

// Ekran görüntüsü üretici (masaüstü, başsız): çıktı ekran/ klasörü
tasks.register<JavaExec>("ekranlar") {
    val derleme = kotlin.targets.getByName("masaustu").compilations.getByName("main")
    dependsOn(derleme.compileTaskProvider, "masaustuProcessResources")
    classpath = files(derleme.output.allOutputs, configurations.getByName("masaustuRuntimeClasspath"))
    mainClass.set("com.celikgames.pdfoku.EkranlarKt")
    workingDir = rootProject.projectDir
    args = listOf(project.findProperty("senaryo")?.toString() ?: "hepsi")
}

// İmza anahtarı yalnız bu bilgisayarda (depoya girmez); yoksa yayın derlemesi imzasız kalır
val sifreDosya = rootProject.file("imza/imza_sifre.txt")
val sifre = if (sifreDosya.exists()) sifreDosya.readText().trim() else ""

android {
    namespace = "com.celikgames.pdfoku"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.celikgames.pdfoku"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
        // AdMob Android "PDF Oku" (2026-12-11): release gerçek, debug test birimleri
        buildConfigField("boolean", "REKLAM_TEST", "false")
        buildConfigField("String", "SERIT_BIRIMI", "\"ca-app-pub-6396011409934303/4348666781\"")
        buildConfigField("String", "GECIS_BIRIMI", "\"ca-app-pub-6396011409934303/1722503445\"")
        manifestPlaceholders["admobUygulama"] = "ca-app-pub-6396011409934303~1013278191"
    }
    buildFeatures { buildConfig = true }
    signingConfigs {
        create("yayin") {
            storeFile = rootProject.file("imza/imza.jks")
            storePassword = sifre
            keyAlias = "pdfoku"
            keyPassword = sifre
        }
    }
    buildTypes {
        getByName("release") {
            if (sifre.isNotEmpty()) signingConfig = signingConfigs.getByName("yayin")
            isMinifyEnabled = true; isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            manifestPlaceholders["uygAd"] = "PDF Oku"
        }
        getByName("debug") {
            applicationIdSuffix = ".deneme"; versionNameSuffix = "-deneme"; manifestPlaceholders["uygAd"] = "PDF Oku K"
            buildConfigField("boolean", "REKLAM_TEST", "true")
            manifestPlaceholders["admobUygulama"] = "ca-app-pub-3940256099942544~3347511713"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = false; checkReleaseBuilds = false }
}
