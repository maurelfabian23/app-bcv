import java.io.File
import java.util.Base64

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.monitorbcv.vxtrkq"
    minSdk = 24
    targetSdk = 36
    // En CI cada ejecución aporta un número creciente; en local usa el conteo de commits (así el APK nuevo siempre se puede instalar sobre el anterior).
    val appVersionBase = "1.0"
    val ciRunNumber = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull()
    val gitCommitCount = providers.exec {
      commandLine("git", "rev-list", "--count", "HEAD")
      isIgnoreExitValue = true
    }.standardOutput.asText.orNull?.trim()?.toIntOrNull()
    val computedVersionCode = ciRunNumber ?: gitCommitCount ?: 1
    val computedVersionName = "$appVersionBase.$computedVersionCode"

    versionCode = computedVersionCode
    versionName = computedVersionName

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Resolucion dinamica y segura de llaves para Release (CI/CD o local)
  val envKeystoreBase64 = providers.environmentVariable("KEYSTORE_BASE64").orNull
    ?: providers.environmentVariable("SIGNING_KEY").orNull
  val envKeystoreFile = providers.environmentVariable("KEYSTORE_FILE").orNull
    ?: providers.environmentVariable("KEYSTORE_PATH").orNull
  val envKeystorePassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull
    ?: providers.environmentVariable("KEY_STORE_PASSWORD").orNull
    ?: providers.environmentVariable("STORE_PASSWORD").orNull
  val envKeyAlias = providers.environmentVariable("KEY_ALIAS").orNull
    ?: providers.environmentVariable("ALIAS").orNull
    ?: "upload"
  val envKeyPassword = providers.environmentVariable("KEY_PASSWORD").orNull
    ?: envKeystorePassword

  val releaseKeystoreFile: File? = when {
    !envKeystoreBase64.isNullOrBlank() -> {
      val decodedFile = layout.buildDirectory.file("intermediates/signing/release.keystore").get().asFile
      if (!decodedFile.exists() || decodedFile.length() == 0L) {
        decodedFile.parentFile.mkdirs()
        decodedFile.writeBytes(Base64.getDecoder().decode(envKeystoreBase64.filterNot { it.isWhitespace() }))
      }
      decodedFile
    }
    !envKeystoreFile.isNullOrBlank() -> file(envKeystoreFile)
    file("${rootDir}/my-upload-key.jks").exists() -> file("${rootDir}/my-upload-key.jks")
    else -> null
  }

  val isReleaseSigningReady = releaseKeystoreFile != null &&
    releaseKeystoreFile.exists() &&
    !envKeystorePassword.isNullOrBlank() &&
    !envKeyAlias.isNullOrBlank() &&
    !envKeyPassword.isNullOrBlank()

  if (!isReleaseSigningReady) {
    logger.warn(
      "AVISO: no hay credenciales de firma de release (KEYSTORE_BASE64/KEYSTORE_PASSWORD/KEY_ALIAS/KEY_PASSWORD). " +
        "El APK Release se firmará con la llave debug: sirve para pruebas, pero no se podrá actualizar con uno firmado con la llave real."
    )
  }

  signingConfigs {
    if (isReleaseSigningReady) {
      create("release") {
        storeFile = releaseKeystoreFile
        storePassword = envKeystorePassword
        keyAlias = envKeyAlias
        keyPassword = envKeyPassword
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = if (isReleaseSigningReady) {
        signingConfigs.getByName("release")
      } else {
        // Fallback automatico a debug signing de AGP para pruebas funcionales fluidas
        signingConfigs.getByName("debug")
      }
    }
    debug { signingConfig = signingConfigs.getByName("debug") }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.ui.text.google.fonts)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.converter.moshi)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.okhttp)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
