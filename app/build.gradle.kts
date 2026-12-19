import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// 실행마다 versionCode가 올라가도록 CI 실행 번호를 쓴다. 로컬 빌드(환경변수 없음)는 1.
val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.takeIf { it > 0 } ?: 1
val ciRunAttempt = System.getenv("GITHUB_RUN_ATTEMPT")?.toIntOrNull()?.takeIf { it > 0 } ?: 1

// ---------------------------------------------------------------------------
// 고정 서명 키 (선택) — 키스토어와 비밀번호는 절대 커밋하지 않는다(.gitignore).
//
// 우선순위
//  1) 저장소 루트의 keystore.properties  (storeFile, storePassword, keyAlias, keyPassword)
//  2) Gradle 프로퍼티(-PkkabiSigning...) 또는 환경변수(까비 고정 서명 CI)
// 값이 없으면 비워 두고, 아래에서 debug 서명(자동 생성 키)으로 빌드한다.
// ---------------------------------------------------------------------------
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun signingValue(propertyName: String, envName: String, keystoreKey: String): String? =
    (keystoreProperties.getProperty(keystoreKey)?.takeIf { it.isNotBlank() }
        ?: providers.gradleProperty(propertyName).orNull
        ?: System.getenv(envName))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

val fixedSigningStorePath: String? = signingValue("kkabiSigningStoreFile", "ANDROID_KEYSTORE_PATH", "storeFile")
    ?.let { raw ->
        val candidate = File(raw)
        if (candidate.isAbsolute) candidate.absolutePath else rootProject.file(raw).absolutePath
    }
val fixedSigningStorePassword = signingValue("kkabiSigningStorePassword", "ANDROID_KEYSTORE_PASSWORD", "storePassword")
val fixedSigningKeyAlias = signingValue("kkabiSigningKeyAlias", "ANDROID_KEY_ALIAS", "keyAlias")
val fixedSigningKeyPassword = signingValue("kkabiSigningKeyPassword", "ANDROID_KEY_PASSWORD", "keyPassword")
val useFixedSigning = fixedSigningStorePath != null &&
    File(fixedSigningStorePath).isFile &&
    fixedSigningStorePassword != null &&
    fixedSigningKeyAlias != null

// release 빌드 기본값은 "릴리스답게"(R8 축소·난독화 켜짐).
//  · -PkkabiReleaseMinify=false   : R8 없이 release 빌드(긴급 대비)
//  · -PkkabiReleaseDebugSign=true : 고정 키가 없을 때 release를 debug 키로 서명(기기 설치·확인용)
fun gradleSwitch(name: String, envName: String, default: Boolean): Boolean =
    (providers.gradleProperty(name).orNull ?: System.getenv(envName))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.toBooleanStrictOrNull()
        ?: default

val releaseMinify = gradleSwitch("kkabiReleaseMinify", "KKABI_RELEASE_MINIFY", true)
val releaseDebugSign = gradleSwitch("kkabiReleaseDebugSign", "KKABI_RELEASE_DEBUG_SIGN", false)

android {
    namespace = "com.kkabi.translator"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kkabi.translator"
        minSdk = 26
        targetSdk = 35
        // 16KB 페이지 크기 기기(Android 15+) 지원: 64비트 ARM(arm64-v8a) 전용으로 빌드한다.
        // ML Kit이 함께 배포하는 32비트(armeabi-v7a·x86) 기본 라이브러리는 LOAD 정렬이 4KB(0x1000)라
        // 제외한다. 덕분에 APK에 들어가는 모든 .so가 0x4000(16KB) 정렬이고 용량도 크게 줄어든다.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
        // 같은 키로 서명하면 versionCode만 크면 기존 앱 위에 덮어 설치된다.
        versionCode = ciRunNumber
        versionName = "1.0.$ciRunNumber" + if (ciRunAttempt > 1) ".$ciRunAttempt" else ""
    }

    signingConfigs {
        if (useFixedSigning) {
            create("kkabi") {
                storeFile = File(fixedSigningStorePath!!)
                storePassword = fixedSigningStorePassword
                keyAlias = fixedSigningKeyAlias
                keyPassword = fixedSigningKeyPassword ?: fixedSigningStorePassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // 고정 키가 준비돼 있으면 debug 빌드도 그 키로 서명한다.
            if (useFixedSigning) {
                signingConfig = signingConfigs.getByName("kkabi")
            }
        }
        release {
            isMinifyEnabled = releaseMinify
            isShrinkResources = releaseMinify
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = when {
                useFixedSigning -> signingConfigs.getByName("kkabi")
                // 고정 키가 없을 때만, 요청 시에만 debug 키로 서명한다(기본은 unsigned).
                releaseDebugSign -> signingConfigs.getByName("debug")
                else -> null
            }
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Jetpack Compose · Material 3 (BOM으로 버전을 한 번에 맞춘다)
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // 설정 저장 (DataStore Preferences)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // 대화 기록·자주 쓰는 말 (Room, 로컬 전용)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // 온디바이스 번역·언어 감지·문자 인식 (ML Kit, 기기 안에서 동작)
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")

    // 카메라 미리보기·사진 촬영 (CameraX)
    implementation("androidx.camera:camera-core:1.4.0")
    implementation("androidx.camera:camera-camera2:1.4.0")
    implementation("androidx.camera:camera-lifecycle:1.4.0")
    implementation("androidx.camera:camera-view:1.4.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
