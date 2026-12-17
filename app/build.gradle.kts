plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 실행마다 versionCode가 올라가도록 CI 실행 번호를 쓴다. 로컬 빌드(환경변수 없음)는 1.
val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.takeIf { it > 0 } ?: 1
val ciRunAttempt = System.getenv("GITHUB_RUN_ATTEMPT")?.toIntOrNull()?.takeIf { it > 0 } ?: 1

// 고정 서명 키: Gradle 프로퍼티(-PkkabiSigning...) 또는 환경변수에서 읽는다.
// 값이 없으면 비워 두고, 아래에서 debug 서명(자동 생성 키)으로 빌드한다.
fun signingValue(propertyName: String, envName: String): String? =
    (providers.gradleProperty(propertyName).orNull ?: System.getenv(envName))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

val fixedSigningStorePath = signingValue("kkabiSigningStoreFile", "ANDROID_KEYSTORE_PATH")
val fixedSigningStorePassword = signingValue("kkabiSigningStorePassword", "ANDROID_KEYSTORE_PASSWORD")
val fixedSigningKeyAlias = signingValue("kkabiSigningKeyAlias", "ANDROID_KEY_ALIAS")
val fixedSigningKeyPassword = signingValue("kkabiSigningKeyPassword", "ANDROID_KEY_PASSWORD")
val useFixedSigning = fixedSigningStorePath != null &&
    File(fixedSigningStorePath).isFile &&
    fixedSigningStorePassword != null &&
    fixedSigningKeyAlias != null

// release 빌드 설정 스위치 — 기본값은 "릴리스답게"(R8 축소·난독화 켜짐).
//  · -PkkabiReleaseMinify=false          : R8 없이 release 빌드(문제 생긴 빌드의 긴급 대비)
//  · -PkkabiReleaseDebugSign=true        : 고정 키가 없을 때 release를 debug 키로 서명(기기 설치·확인용)
fun gradleSwitch(name: String, envName: String, default: Boolean): Boolean =
    (providers.gradleProperty(name).orNull ?: System.getenv(envName))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.toBooleanStrictOrNull()
        ?: default

val releaseMinify = gradleSwitch("kkabiReleaseMinify", "KKABI_RELEASE_MINIFY", true)
val releaseDebugSign = gradleSwitch("kkabiReleaseDebugSign", "KKABI_RELEASE_DEBUG_SIGN", false)

android {
    namespace = "com.kkabi.korealivetv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kkabi.korealivetv"
        minSdk = 26
        targetSdk = 35
        // 같은 키로 서명하면 versionCode만 크면 기존 앱 위에 덮어 설치된다.
        // versionName 규칙: `0.<단계>.<실행번호>` — AI/CHANGELOG.md 항목 번호와 같은 체계를 쓴다.
        versionCode = ciRunNumber
        versionName = "0.3.$ciRunNumber" + if (ciRunAttempt > 1) ".$ciRunAttempt" else ""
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
            // R8 축소·난독화. keep 규칙은 app/proguard-rules.pro (앱 코드·Media3·Compose·WebView·org.json).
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
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // 채널 목록 화면 (Compose)
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    // 목록 로딩 ViewModel + Compose 연동
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // HLS 재생 (국회방송) — Media3 ExoPlayer
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    // 로그·어노테이션
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // 단위 테스트(JVM)에서는 android.jar의 org.json이 스텁이라 실제 구현체를 쓴다.
    testImplementation("org.json:json:20231013")
    // ViewModel의 비동기 로딩(코루틴) 테스트
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
