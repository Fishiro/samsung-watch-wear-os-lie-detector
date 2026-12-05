// Gradle root của toàn bộ phần Android/Kotlin.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "wearable-polygraph"

include(":core")        // Kotlin/JVM thuần: model dữ liệu, state machine, ghi file
include(":watch-app")   // Ứng dụng Wear OS chạy trên Galaxy Watch8 Classic
include(":phone-app")   // Ứng dụng điện thoại đồng hành (khung sườn, M2)
