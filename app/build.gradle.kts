import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

val googleWebClientId = localProperties.getProperty("GOOGLE_WEB_CLIENT_ID") ?: "789101112-mockwebclientid.apps.googleusercontent.com"

android {
    namespace = "com.miempresa.rutatrujillo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.miempresa.rutatrujillo"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        manifestPlaceholders["appName"] = "TruxiGo"
    }

    flavorDimensions += "role"
    productFlavors {
        create("pasajero") {
            dimension = "role"
            applicationIdSuffix = ".pasajero"
            manifestPlaceholders["appName"] = "TruxiGo"
            buildConfigField("String", "APP_ROLE", "\"PASAJERO\"")
        }
        create("conductor") {
            dimension = "role"
            applicationIdSuffix = ".conductor"
            manifestPlaceholders["appName"] = "TruxiGo Conductor"
            buildConfigField("String", "APP_ROLE", "\"CONDUCTOR\"")
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Navegación en Jetpack Compose
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Íconos extendidos de Material Design
    implementation("androidx.compose.material:material-icons-extended:1.6.3")

    // Google Maps y Ubicación para Jetpack Compose
    implementation("com.google.maps.android:maps-compose:4.3.0")
    implementation("com.google.android.gms:play-services-maps:18.2.0")
    implementation("com.google.android.gms:play-services-location:21.0.0")

    // Retrofit y OkHttp para API REST (Spring Boot)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.11.0")

    // Inicio de sesión con Google (Credential Manager) + Firebase Auth & Push FCM (Plan Spark Gratis)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    // WorkManager y Ubicación del Conductor
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Cola de posiciones sin conexión (Room DB)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    annotationProcessor("androidx.room:room-compiler:2.6.1")

    // Sesión DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}
