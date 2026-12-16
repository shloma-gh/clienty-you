import java.net.URI
import java.util.Properties
import java.security.MessageDigest
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "app.clienty.vpn"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.clienty.vpn"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.2.9"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-dev"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets.getByName("main").jniLibs.srcDir(layout.buildDirectory.dir("generated/awg-jni"))

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

val ensureCoreLib = tasks.register("ensureCoreLib") {
    val aarFile = layout.projectDirectory.file("libs/libv2ray.aar").asFile
    outputs.file(aarFile)
    doLast {
        val expected = "228e169a49c44a7f49474c8eff900201c035f2e1abe16088dfeeaee491544d20"
        fun checksum(file: File) = file.inputStream().use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
        if (!aarFile.exists() || checksum(aarFile) != expected) {
            aarFile.parentFile.mkdirs()
            val url = URI("https://github.com/2dust/AndroidLibXrayLite/releases/download/v26.12.11/libv2ray.aar").toURL()
            val temporary = File(aarFile.parentFile, "libv2ray.aar.tmp")
            url.openStream().use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            check(checksum(temporary) == expected) { "Xray AAR checksum mismatch" }
            check(temporary.renameTo(aarFile) || run { temporary.copyTo(aarFile, overwrite = true); temporary.delete() })
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(ensureCoreLib)
}

// Reuse the official, checksum-pinned Android native engine. Java config/JNI sources
// are vendored with their license and upstream revision in THIRD_PARTY_NOTICES.md.
val ensureAmneziaCore = tasks.register("ensureAmneziaCore") {
    val target = layout.buildDirectory.dir("generated/awg-jni")
    outputs.dir(target)
    doLast {
        val apk = layout.buildDirectory.file("downloads/amneziawg-3.1.apk").get().asFile
        apk.parentFile.mkdirs()
        if (!apk.exists()) {
            URI("https://github.com/amnezia-vpn/amneziawg-android/releases/download/v3.1.20260814/AmneziaWG-3.1.202060814.apk")
                .toURL().openStream().use { input -> apk.outputStream().use { input.copyTo(it) } }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(apk.readBytes())
            .joinToString("") { "%02x".format(it) }
        check(digest == "74f109a948f012e8b90b4055e98bb9bee77bbb8e5d0fe7d5a057dd9698009697") { "AmneziaWG APK checksum mismatch" }
        ZipFile(apk).use { zip ->
            listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86").forEach { abi ->
                zip.getEntry("lib/$abi/libwg-go.so")?.let { entry ->
                    val out = target.get().file("$abi/libwg-go.so").asFile
                    out.parentFile.mkdirs()
                    zip.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                }
            }
        }
        check(target.get().file("arm64-v8a/libwg-go.so").asFile.exists())
    }
}
tasks.named("preBuild").configure { dependsOn(ensureAmneziaCore) }

dependencies {
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
    testImplementation("junit:junit:4.13.2")
    implementation(files("libs/libv2ray.aar"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.ui.text.google.fonts)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.ui.tooling)
}
