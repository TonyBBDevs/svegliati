// SPDX-License-Identifier: GPL-3.0-or-later
// App finte per gli screenshot di Svegliati! (progetto Gradle separato, non fa parte dell'app).
// Compilazione dalla cartella principale:  ./gradlew -p strumenti/app-finte assembleDebug
pluginManagement {
    repositories {
        google()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "AppFinte"
