import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

// 정식 서명: 키와 비밀번호는 저장소 밖에 둔다(scripts/create-release-key.sh, RELEASING.md).
//   기본: ~/.android-keys/ditak-release.properties (storeFile, keyAlias, storePassword, keyPassword, 권한 600)
//   다른 위치: 환경변수 DITAK_SIGNING_PROPERTIES=<파일 경로>
//   파일 없이: 환경변수 DITAK_KEYSTORE_FILE, DITAK_KEYSTORE_PASSWORD (+ 선택 DITAK_KEY_ALIAS, DITAK_KEY_PASSWORD)
// release 작업을 실행할 때만 읽는다. 비밀번호가 설정 캐시에 남지 않도록 release 빌드는 --no-configuration-cache 로 실행한다.
val wantsRelease = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }

fun releaseSigning(): Map<String, String> {
    val env = System.getenv()
    val propsFile = file(env["DITAK_SIGNING_PROPERTIES"] ?: "${System.getProperty("user.home")}/.android-keys/ditak-release.properties")
    val values = mutableMapOf<String, String>()
    if (propsFile.exists()) {
        val props = Properties()
        propsFile.inputStream().use { props.load(it) }
        props.stringPropertyNames().forEach { values[it] = props.getProperty(it).trim() }
    }
    env["DITAK_KEYSTORE_FILE"]?.let { values["storeFile"] = it }
    env["DITAK_KEYSTORE_PASSWORD"]?.let { values["storePassword"] = it }
    env["DITAK_KEY_ALIAS"]?.let { values["keyAlias"] = it }
    env["DITAK_KEY_PASSWORD"]?.let { values["keyPassword"] = it }
    values.putIfAbsent("keyAlias", "ditak")
    values["storePassword"]?.let { values.putIfAbsent("keyPassword", it) }
    val missing = listOf("storeFile", "storePassword").filter { values[it].isNullOrEmpty() }
    if (missing.isNotEmpty()) {
        throw GradleException("정식 서명 설정이 없습니다($missing). $propsFile 을 두거나 DITAK_KEYSTORE_* 환경변수를 설정하세요. scripts/create-release-key.sh 참고.")
    }
    return values
}

// 디탁 버전. 규칙은 RELEASING.md.
val ditakVersionName = "1.3.0"
val ditakVersionCode = 5
// Personal(debug) 빌드 번호. 오너 폰의 Personal 앱(v38까지 설치)을 덮어 설치할 수 있게 계속 올린다.
// 표시 버전은 "<ditakVersionName>-personal.<번호>", 버전 코드도 같은 번호다.
val personalBuild = 46

android {
    namespace = "com.marksnd.foldstandby"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.inhoinno86hub.ditak"
        minSdk = 31
        targetSdk = 37
        versionCode = ditakVersionCode
        versionName = ditakVersionName
    }

    signingConfigs {
        if (wantsRelease) {
            val signing = releaseSigning()
            val keystore = file(signing.getValue("storeFile"))
            if (!keystore.exists()) {
                throw GradleException("서명키가 없습니다: $keystore (scripts/create-release-key.sh)")
            }
            create("release") {
                storeFile = keystore
                storePassword = signing.getValue("storePassword")
                keyAlias = signing.getValue("keyAlias")
                keyPassword = signing.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".personal"
            versionNameSuffix = "-personal.$personalBuild"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Robolectric는 JDK 17+에서 java.base 내부 API 접근이 필요하다.
                it.jvmArgs(
                    "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
                    "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
                    "--add-opens=java.base/java.io=ALL-UNNAMED",
                )
            }
        }
    }
}

// Android Lint 도구도 따로 가져오는 라이브러리 중 보안 문제가 알려진 것을 고친 버전으로 올린다(루트 build.gradle.kts와 같은 목록).
// 앱(APK)에는 들어가지 않는다.
configurations.matching { it.name == "androidLintTool" }.configureEach {
    resolutionStrategy.force(
        "org.bouncycastle:bcprov-jdk18on:1.85",
        "org.bouncycastle:bcpkix-jdk18on:1.85",
        "org.bouncycastle:bcutil-jdk18on:1.85",
        "org.apache.commons:commons-lang3:3.18.0",
        "org.apache.httpcomponents:httpclient:4.5.14",
    )
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.window)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)

    // 단위 테스트(Robolectric 등)와 lint 도구가 가져오는 guava를 보안 문제를 고친 버전으로 올린다.
    // 앱(APK) 런타임에는 guava가 없고(listenablefuture 빈 껍데기만), 테스트·lint를 돌릴 때만 쓰인다.
    // 보안: 공개 저장소 ditak Dependabot 알림 1 (GHSA-xxph-c9ww-hj94, 33.7.1 이하). 빌드 스크립트 쪽은 루트 build.gradle.kts.
    constraints {
        testImplementation("com.google.guava:guava:33.7.2-jre") { because("보안: GHSA-xxph-c9ww-hj94") }
        add("androidLintTool", "com.google.guava:guava:33.7.2-jre") { because("보안: GHSA-xxph-c9ww-hj94") }
    }
}

// Personal(debug) 빌드는 정식 버전 코드와 따로 personalBuild 번호를 쓴다.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.outputs.forEach { it.versionCode.set(personalBuild) }
    }
}
