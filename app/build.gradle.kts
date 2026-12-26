import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.github.overlayunblock"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.overlayunblock"
        // الحد الأدنى لتشغيل NPatch / LSPatch هو أندرويد 9 (API 28)
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    // منع تسرب بيانات الاعتماديات داخل الحزمة
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        create("release") {
            val keystoreFile = file("release.jks")
            val storePass = System.getenv("SIGNING_STORE_PASSWORD")
            val alias = System.getenv("SIGNING_KEY_ALIAS")
            val keyPass = System.getenv("SIGNING_KEY_PASSWORD")

            if (keystoreFile.exists() && !storePass.isNullOrBlank() &&
                !alias.isNullOrBlank() && !keyPass.isNullOrBlank()
            ) {
                storeFile = keystoreFile
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // منع تسرب بصمة مستودع Git (version-control-info.textproto)
            vcsInfo {
                include = false
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSigning = signingConfigs.findByName("release")
            if (releaseSigning?.storeFile?.exists() == true) {
                signingConfig = releaseSigning
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // تجريد مخلفات Kotlin وملفات Gradle الوصفية لتصغير حجم APK لأقصى حد
    packaging {
        resources {
            excludes += setOf(
                "kotlin/**",
                "META-INF/*.kotlin_module",
                "META-INF/*.version",
                "META-INF/com/android/build/gradle/**",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
    }
}

// إزالة تأكيدات العدمية (Intrinsics) التي يولدها مترجم Kotlin في Release
tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-Xno-call-assertions",
            "-Xno-param-assertions",
            "-Xno-receiver-assertions"
        )
    }
}

dependencies {
    // قاعدة إلزامية: compileOnly دائماً لواجهة libxposed حتى لا تُحزم في classes.dex
    compileOnly("io.github.libxposed:api:102.0.0")

    // لتجاوز قيود @hide عند الوصول إلى Settings$NameValueCache وحقل WindowManager.LayoutParams.privateFlags
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
}
