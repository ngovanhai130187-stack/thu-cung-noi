plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Muốn phát hành bản mới thì tăng số này rồi đẩy lên nhánh main.
val appVersion = "2.2.0"

android {
    namespace = "vn.thucungnoi.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "vn.thucungnoi.app"
        minSdk = 31
        targetSdk = 37 // Android 17
        // 1.2.3 thành 10203, nên số phiên bản lớn hơn luôn cài đè được bản cũ.
        versionCode = appVersion.split(".").map(String::toInt).let { (a, b, c) -> a * 10000 + b * 100 + c }
        versionName = appVersion
    }

    signingConfigs {
        // Khóa cố định để bản build ở máy nào cũng cài đè lên nhau được.
        // Khóa này nằm công khai trong repo; muốn đưa lên cửa hàng thì phải tạo khóa riêng.
        create("fixed") {
            storeFile = file("signing.p12")
            storeType = "PKCS12"
            storePassword = "pixdesk2026"
            keyAlias = "1"
            keyPassword = "pixdesk2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("fixed")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
