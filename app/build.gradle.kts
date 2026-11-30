// SPDX-License-Identifier: GPL-3.0-or-later
// Modulo dell'app. Nessuna dipendenza esterna: solo il framework Android (e la libreria standard di Kotlin).
import java.util.Properties

plugins {
    id("com.android.application")
}

/*
 * Firma di rilascio.
 * Keystore e password NON stanno nel repository: si leggono da un file locale
 * (predefinito: keystore.properties nella cartella del progetto, escluso da git).
 * Per usare un altro file:  ./gradlew bundleRelease -Pfirma=upload.properties
 * Se il file non esiste la build di rilascio resta NON firmata: così chiunque
 * (anche F-Droid) può compilare il progetto senza le chiavi.
 */
val fileFirma = rootProject.file(
    (project.findProperty("firma") as String?) ?: "keystore.properties"
)
val datiFirma: Properties? = if (fileFirma.isFile) {
    Properties().apply { fileFirma.inputStream().use { load(it) } }
} else {
    null
}

android {
    namespace = "io.github.tonybbdevs.svegliati"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.tonybbdevs.svegliati"
        minSdk = 26
        targetSdk = 36
        // versionCode: intero che DEVE crescere a ogni pubblicazione (Play e F-Droid).
        // versionName: quello che vedono gli utenti.
        versionCode = 5
        versionName = "1.0.0"
    }

    signingConfigs {
        if (datiFirma != null) {
            create("rilascio") {
                storeFile = rootProject.file(datiFirma.getProperty("storeFile"))
                storePassword = datiFirma.getProperty("storePassword")
                keyAlias = datiFirma.getProperty("keyAlias")
                keyPassword = datiFirma.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8: rimuove il codice non usato e offusca i nomi interni.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (datiFirma != null) signingConfig = signingConfigs.getByName("rilascio")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Niente blocco "dipendenze" cifrato con una chiave di Google dentro APK/AAB:
    // non abbiamo dipendenze e F-Droid lo richiede per le build riproducibili.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    // Unica dipendenza: JUnit, solo per i test delle classi pure (app/src/test).
    testImplementation("junit:junit:4.13.2")
}
