plugins {
    alias(libs.plugins.android.application)
}

// Indirizzo del server FieldMate. Con l'emulatore 10.0.2.2 è il computer su cui gira il server.
// Per un telefono vero aggiungere in gradle.properties: fieldmateServer=http://IP-DEL-COMPUTER:3000/api/
val indirizzoServer = providers.gradleProperty("fieldmateServer").getOrElse("http://10.0.2.2:3000/api/")

android {
    namespace = "com.rnpz.fieldmate"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.rnpz.fieldmate"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "SERVER_URL", "\"$indirizzoServer\"")
    }

    buildTypes {
        debug {
            // il server di prova è in HTTP: consentito solo nella versione di debug
            manifestPlaceholders["httpConsentito"] = "true"
        }
        release {
            manifestPlaceholders["httpConsentito"] = "false"
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    // interfaccia (View + XML, Material 3)
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.recyclerview)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    // MVVM: ViewModel e LiveData
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)
    // database locale (Room) e sincronizzazione in background (WorkManager)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    implementation(libs.work.runtime)
    // rete: Retrofit + Gson
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.gson)
    // mappa (OpenStreetMap)
    implementation(libs.osmdroid)

    testImplementation(libs.junit)
}
