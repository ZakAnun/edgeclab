import java.util.Properties

plugins {
    id("com.android.application") version "8.11.1"
    id("org.jetbrains.kotlin.android") version "2.2.21"
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun coachBaseUrl(): String {
    val fromEnv = System.getenv("COACH_BASE_URL")
    return if (fromEnv != null) fromEnv else localProperties.getProperty("coach.baseUrl", "http://10.0.2.2:8000")
}

fun coachApiKey(): String {
    val fromEnv = System.getenv("COACH_API_KEY")
    return if (fromEnv != null) fromEnv else localProperties.getProperty("coach.apiKey", "")
}

fun javaStringLiteral(value: String): String = buildString {
    append('"')
    value.forEach { ch ->
        when {
            ch == '\\' || ch == '"' -> append('\\').append(ch)
            ch == '\n' -> append("\\n")
            ch == '\r' -> append("\\r")
            ch.code < 0x20 -> append("\\u${ch.code.toString(16).padStart(4, '0')}")
            else -> append(ch)
        }
    }
    append('"')
}

android {
    namespace = "com.example.edgeclab.host"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.edgeclab.host"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "COACH_BASE_URL", javaStringLiteral(coachBaseUrl()))
        buildConfigField("String", "COACH_API_KEY", javaStringLiteral(coachApiKey()))
    }
    buildFeatures {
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
        // 已发布 shared 的 litertlm 传递依赖带有 Kotlin 2.4 metadata，宿主编译器仍是 2.2.21。
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    // 只吃发布制品，不编译 shared 源码
    implementation("com.example.edgeclab:shared:1.0.0")
}
