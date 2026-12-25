plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.amrit.uichat"
    compileSdk = 34
    defaultConfig { applicationId = "com.amrit.uichat"; minSdk = 24; targetSdk = 34; versionCode = 4; versionName = "4.0" }
    signingConfigs { create("release") { storeFile = file("release.jks"); storePassword = "uichat123"; keyAlias = "uichat"; keyPassword = "uichat123" } }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("release") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17"; freeCompilerArgs += listOf("-opt-in=androidx.compose.foundation.ExperimentalFoundationApi", "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api", "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi") }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui"); implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3"); implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.1"); implementation("androidx.core:core-ktx:1.13.1"); implementation("org.osmdroid:osmdroid-android:6.1.18")
    listOf("camera-camera2", "camera-lifecycle", "camera-view", "camera-video").forEach { implementation("androidx.camera:$it:1.3.4") }
}
