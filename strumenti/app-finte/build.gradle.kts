// SPDX-License-Identifier: GPL-3.0-or-later
// Quattro app finte ("Social", "Video brevi", "Notizie", "Giochi"), una per variante: servono
// solo a mostrare app bloccate negli screenshot senza usare marchi di altri.
plugins {
    id("com.android.application") version "9.5.2"
}

android {
    namespace = "io.github.tonybbdevs.finta"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    flavorDimensions += "app"
    productFlavors {
        create("social") {
            dimension = "app"
            applicationId = "io.github.tonybbdevs.finta.social"
            resValue("string", "nome", "Social")
        }
        create("video") {
            dimension = "app"
            applicationId = "io.github.tonybbdevs.finta.video"
            resValue("string", "nome", "Video brevi")
        }
        create("notizie") {
            dimension = "app"
            applicationId = "io.github.tonybbdevs.finta.notizie"
            resValue("string", "nome", "Notizie")
        }
        create("giochi") {
            dimension = "app"
            applicationId = "io.github.tonybbdevs.finta.giochi"
            resValue("string", "nome", "Giochi")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        resValues = true
    }

    lint {
        checkReleaseBuilds = false
    }
}
