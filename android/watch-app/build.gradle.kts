// Ứng dụng Wear OS cho Galaxy Watch8 Classic.
//
// Backend cảm biến được chọn tự động:
//  - Có file libs/samsung-health-sensor-api*.aar  -> backend "samsung" (dữ liệu thật)
//  - Không có                                     -> backend "fake" (dữ liệu giả, cho CI/emulator)
// Có thể ép bằng: ./gradlew -PsensorBackend=fake ...
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val samsungAar: File? = file("libs").listFiles { f -> f.name.startsWith("samsung-health-sensor-api") && f.extension == "aar" }
    ?.maxByOrNull { it.name }
val forcedBackend = (findProperty("sensorBackend") as String?)?.lowercase()
val sensorBackend: String = when {
    forcedBackend == "fake" -> "fake"
    forcedBackend == "samsung" -> {
        requireNotNull(samsungAar) { "sensorBackend=samsung nhưng không thấy AAR trong watch-app/libs/ — xem docs/samsung-sdk.md" }
        "samsung"
    }
    samsungAar != null -> "samsung"
    else -> "fake"
}
logger.lifecycle("[watch-app] Sensor backend: $sensorBackend" + (samsungAar?.takeIf { sensorBackend == "samsung" }?.let { " (${it.name})" } ?: ""))
if (sensorBackend == "fake") {
    logger.warn("[watch-app] CẢNH BÁO: đang build với dữ liệu GIẢ. Xem docs/samsung-sdk.md để thêm Samsung Health Sensor SDK.")
}

android {
    namespace = "dev.wearpolygraph.watch"
    compileSdk = 36

    defaultConfig {
        // Cùng applicationId với phone-app để dùng được Wear Data Layer (M2).
        applicationId = "dev.wearpolygraph.recorder"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "SENSOR_BACKEND", "\"$sensorBackend\"")
        buildConfigField("String", "SAMSUNG_SDK_FILE", "\"${samsungAar?.name ?: ""}\"")
        buildConfigField("String", "PROTOCOL_VERSION", "\"pilot-0.1\"")
    }

    sourceSets {
        getByName("main").java.srcDir(if (sensorBackend == "samsung") "src/samsung/kotlin" else "src/fake/kotlin")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Tên APK ghi rõ backend để không nhầm bản dữ liệu giả với bản thật.
base.archivesName.set("watch-app-$sensorBackend")

dependencies {
    implementation(project(":core"))
    if (sensorBackend == "samsung") implementation(files(samsungAar!!))

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.navigation)
    implementation(libs.androidx.wear)
    implementation(libs.androidx.wear.ongoing)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
}
