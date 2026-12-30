import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La clave de firma propia (key.properties, fuera de git). Sin ella, la versión final se firma con la de depuración,
// así cualquiera puede compilar el código.
val clave = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// La versión puente: el paquete de antes (Kora), con la misma firma, que solo sirve para darle sus datos a Graphis.
// ./gradlew assembleRelease -Ppuente=true
val puente = (findProperty("puente") as String?) == "true"

android {
    namespace = "com.nocheconfy.graphis"
    compileSdk = 36

    defaultConfig {
        applicationId = if (puente) "com.nocheconfy.kora" else "com.nocheconfy.graphis"
        minSdk = 29
        targetSdk = 36
        versionCode = if (puente) 6 else 7
        versionName = if (puente) "0.4.1" else "0.5.0"
        manifestPlaceholders["etiqueta"] = if (puente) "Graphis (antes)" else "Graphis"
        manifestPlaceholders["puente"] = puente.toString()
        buildConfigField("boolean", "PUENTE", puente.toString())
    }

    signingConfigs {
        create("propia") {
            if (!clave.isEmpty) {
                storeFile = file(clave.getProperty("storeFile"))
                storeType = clave.getProperty("storeType")
                storePassword = clave.getProperty("storePassword")
                keyAlias = clave.getProperty("keyAlias")
                keyPassword = clave.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName(if (clave.isEmpty) "debug" else "propia")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.maxHeapSize = "800m"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    val compose = "1.11.0-beta02"
    val tinta = "1.0.0"
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose-android:2.10.0")
    implementation("androidx.compose.ui:ui-android:$compose")
    implementation("androidx.compose.foundation:foundation-android:$compose")
    implementation("androidx.compose.animation:animation-android:$compose")
    // androidx.ink: el trazo con poca latencia, los pinceles y el dibujado (Apache 2.0)
    implementation("androidx.ink:ink-authoring-compose:$tinta")
    implementation("androidx.ink:ink-brush:$tinta")
    implementation("androidx.ink:ink-geometry:$tinta")
    implementation("androidx.ink:ink-rendering:$tinta")
    implementation("androidx.ink:ink-strokes:$tinta")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20180813")
}
