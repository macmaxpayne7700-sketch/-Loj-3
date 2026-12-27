import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import org.gradle.api.tasks.testing.Test

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Firebase is optional until the owner supplies google-services.json.
if (file("google-services.json").isFile) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.landsofjail.assistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.landsofjail.assistant"
        minSdk = 26
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = providers.gradleProperty("VERSION_CODE").orElse("2").get().toInt()
        versionName = providers.gradleProperty("VERSION_NAME").orElse("1.2.0").get()
    }

    // Release signing is supplied only by CI secrets; never commit a keystore or password.
    val releaseStoreFile = System.getenv("ANDROID_KEYSTORE_FILE")
    val releaseStorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
    val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("stableRelease") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        // DEV and Release deliberately share the same persistent certificate.
        // This allows installing a newer DEV APK over the previous DEV build
        // without uninstalling the app or losing its local data.
        getByName("debug") {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("stableRelease")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("stableRelease")
            }
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.datastore:datastore-preferences:1.1.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    // OCR local sur l'appareil (ML Kit Text Recognition) après autorisation MediaProjection
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Offline translation used by the Ideas feature; models are downloaded on demand.
    implementation("com.google.mlkit:translate:17.0.3")
    // Bundled offline language detection for alliance announcement translation.
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")

    // Local Cyrillic OCR fallback for Russian game screenshots (no cloud/API key).
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")


    testImplementation(kotlin("test-junit"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")

    // Instrumented regressions recovered from the historical Android audit branch.
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.02.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}


// Download the official, pinned fast Russian LSTM model at build time.
// The APK contains the model, so OCR works offline after installation.
val russianTessdataDir = layout.buildDirectory.dir("generated/russianTessdata")
android.sourceSets.getByName("main").assets.srcDir(russianTessdataDir)

fun downloadPinnedTessdataFile(urls: List<URL>, destination: File, readTimeoutMillis: Int) {
    require(urls.isNotEmpty()) { "At least one pinned OCR asset mirror is required" }
    var lastFailure: IOException? = null
    for (attempt in 1..6) {
        val url = urls[(attempt - 1) % urls.size]
        try {
            destination.delete()
            val connection = url.openConnection()
            connection.connectTimeout = 20_000
            connection.readTimeout = readTimeoutMillis
            connection.getInputStream().use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
            return
        } catch (failure: IOException) {
            destination.delete()
            lastFailure = failure
            if (attempt == 6) break
            logger.warn("Téléchargement OCR indisponible via le miroir $url (tentative $attempt/6) : ${failure.message}")
            Thread.sleep(attempt * 2_000L)
        }
    }
    throw GradleException("Impossible de télécharger le fichier OCR épinglé après 6 tentatives et plusieurs miroirs.", lastFailure)
}

val downloadRussianTessdata by tasks.registering {
    val modelFile = russianTessdataDir.map { it.file("tessdata/rus.traineddata") }
    outputs.files(modelFile, russianTessdataDir.map { it.file("tessdata/LICENSE.txt") })
    doLast {
        val target = modelFile.get().asFile
        target.parentFile.mkdirs()
        if (!target.isFile || target.length() != 3_861_738L) {
            val temporary = target.resolveSibling(target.name + ".download")
            downloadPinnedTessdataFile(
                listOf(
                    URL("https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/87416418657359cb625c412a48b6e1d6d41c29bd/rus.traineddata"),
                    URL("https://cdn.jsdelivr.net/gh/tesseract-ocr/tessdata_fast@87416418657359cb625c412a48b6e1d6d41c29bd/rus.traineddata")
                ),
                temporary,
                readTimeoutMillis = 60_000
            )
            check(temporary.renameTo(target)) { "Unable to install generated Russian OCR asset" }
        }
        val bytes = target.readBytes()
        val digest = MessageDigest.getInstance("SHA-1")
        digest.update("blob ${bytes.size}\u0000".toByteArray(Charsets.UTF_8))
        val gitBlobSha1 = digest.digest(bytes).joinToString("") { "%02x".format(it) }
        check(bytes.size == 3_861_738 && gitBlobSha1 == "b146cb2263acbc6383f8e92ea0ce759537687bb8") {
            "Russian OCR model failed pinned Git blob integrity verification"
        }
        val license = target.resolveSibling("LICENSE.txt")
        if (!license.isFile || license.length() != 11_358L) {
            val temporaryLicense = license.resolveSibling(license.name + ".download")
            downloadPinnedTessdataFile(
                listOf(
                    URL("https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/87416418657359cb625c412a48b6e1d6d41c29bd/LICENSE"),
                    URL("https://cdn.jsdelivr.net/gh/tesseract-ocr/tessdata_fast@87416418657359cb625c412a48b6e1d6d41c29bd/LICENSE")
                ),
                temporaryLicense,
                readTimeoutMillis = 30_000
            )
            check(temporaryLicense.renameTo(license)) { "Unable to install Russian OCR model license" }
        }
        val licenseBytes = license.readBytes()
        val licenseDigest = MessageDigest.getInstance("SHA-1")
        licenseDigest.update("blob ${licenseBytes.size}\u0000".toByteArray(Charsets.UTF_8))
        val licenseGitBlobSha1 = licenseDigest.digest(licenseBytes).joinToString("") { "%02x".format(it) }
        check(licenseBytes.size == 11_358 && licenseGitBlobSha1 == "d645695673349e3947e8e5ae42332d0ac3164cd7") {
            "Russian OCR model license failed pinned Git blob integrity verification"
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(downloadRussianTessdata)
}

// Robolectric downloads its instrumented Android runtime outside Gradle's normal
// dependency resolver. Use Google's Maven Central mirror to avoid concentrating
// every test worker on Maven Central's rate-limited public endpoint.
val robolectricRuntimeRepository = providers.gradleProperty("ROBOLECTRIC_DEPENDENCY_REPO_URL")
    .orElse("https://maven-central.storage-download.googleapis.com/maven2")
    .get()

tasks.withType<Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", robolectricRuntimeRepository)
}
