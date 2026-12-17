import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// La única fuente de la versión. La etiqueta de cada release debe coincidir: v0.1.0.
val versionApp = "0.1.0"

/** La clave de firma llega por variables de entorno (GitHub) o por «firma.properties», que nunca se sube. */
val firma = Properties().apply { rootProject.file("firma.properties").takeIf { it.exists() }?.inputStream()?.use(::load) }
fun firma(nombre: String): String? = System.getenv(nombre)?.ifBlank { null } ?: firma.getProperty(nombre)

android {
    namespace = "com.fastpos.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fastpos.app"
        minSdk = 26 // Android 8. El equipo objetivo usa Android 11 (API 30).
        targetSdk = 36
        versionCode = versionApp.split('.').map(String::toInt).let { (mayor, menor, arreglo) -> mayor * 10_000 + menor * 100 + arreglo }
        versionName = versionApp
    }

    val firmaFinal = firma("FIRMA_ARCHIVO")?.let { archivo ->
        signingConfigs.create("final") {
            storeFile = rootProject.file(archivo)
            storePassword = firma("FIRMA_CLAVE")
            keyAlias = firma("FIRMA_ALIAS")
            keyPassword = firma("FIRMA_CLAVE")
        }
    }

    buildTypes {
        release {
            // Sin la clave se compila igual, pero el APK queda sin firmar y no se puede instalar.
            signingConfig = firmaFinal
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // La versión de trabajo: optimizada como la final, pero se instala desde Android Studio e incluye un menú de ejemplo.
        // «release» queda solo para entregar al cliente.
        create("rapida") {
            isDefault = true
            initWith(getByName("release"))
            applicationIdSuffix = ".rapida"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    testBuildType = "rapida"
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { it.setForkEvery(1) }
    }
}

// La de depuración no se usa: es mucho más lenta y no sirve para juzgar la app.
androidComponents {
    beforeVariants(selector().withBuildType("debug")) { it.enable = false }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

// Historial del esquema: hace falta para escribir migraciones sin perder ventas.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.zxing)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.espresso)
    testImplementation(libs.compose.ui.test.junit4)
}
