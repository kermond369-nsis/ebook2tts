import java.util.Properties

plugins {
    id("com.android.application")
}

android {
    val keyProps = Properties().apply {
        val f = project.file("key.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }

    signingConfigs {
        if (keyProps.isNotEmpty()) {
            create("release") {
                storeFile = project.file(keyProps.getProperty("storeFile"))
                storePassword = keyProps.getProperty("storePassword")
                keyAlias = keyProps.getProperty("keyAlias")
                keyPassword = keyProps.getProperty("keyPassword")
            }
        }
    }

    namespace = "com.kermond.ebook2tts"
    compileSdk = 36

    androidResources {
        // 仅保留中英文资源，裁掉依赖库带入的其他语言字符串
        localeFilters += listOf("zh", "en")
    }

    defaultConfig {
        applicationId = "com.kermond.ebook2tts"
        minSdk = 27
        targetSdk = 34
        versionCode = 7
        versionName = "1.2.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (keyProps.isNotEmpty()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    packaging {
        resources {
            excludes += listOf(
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json",
                "kotlin/*.kotlin_builtins",
                "kotlin/**/*.kotlin_builtins",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.kotlin_module",
                "META-INF/*.version",
                "META-INF/androidx/**",
                "META-INF/com/android/build/gradle/**",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
            )
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":core"))
    // ADR-014：在线语速＝客户端时域伸缩，复用 androidx.media3 的 Sonic 实现（纯 Java，零 .so）
    implementation("androidx.media3:media3-common:1.9.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.3.20")
    testImplementation("org.json:json:20240303")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}

// release 构建签名守卫（仅在执行 assembleRelease 时要求签名凭据）
tasks.matching { it.name == "assembleRelease" }.configureEach {
    doFirst {
        val f = project.file("key.properties")
        if (!f.exists()) {
            throw GradleException(
                "缺少 app/key.properties：release 构建必须提供发布签名凭据（调试请用 debug 变体；CI 请注入 secrets）",
            )
        }
    }
}
