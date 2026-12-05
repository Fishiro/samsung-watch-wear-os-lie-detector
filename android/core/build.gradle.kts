// Module Kotlin/JVM thuần: không phụ thuộc Android để unit test chạy nhanh trên JVM.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

// Biên dịch ra bytecode Java 17 (chạy được với JDK 17+ và tương thích Android).
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(libs.kotlinx.serialization.json)
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    // Cho test biết vị trí thư mục schemas/ để so khớp header CSV với hợp đồng chung.
    systemProperty("schemas.dir", rootProject.projectDir.resolve("../schemas").canonicalPath)
    // Nơi EndToEndSessionTest ghi phiên mẫu cho test Python kiểm tra chéo.
    val e2eDir = layout.buildDirectory.dir("e2e-session")
    systemProperty("e2e.out", e2eDir.get().asFile.path)
    // Khai báo là output để build cache khôi phục cả thư mục này khi test được lấy từ cache.
    outputs.dir(e2eDir)
}
