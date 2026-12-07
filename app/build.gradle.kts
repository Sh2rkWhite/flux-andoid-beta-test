plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    // Applied only when app/google-services.json is present, so the project builds without Firebase.
    id("com.google.gms.google-services") apply false
}

val hasFirebaseConfig = file("google-services.json").exists()
if (hasFirebaseConfig) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "com.flux.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.flux.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("FLUX_KEYSTORE_FILE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("FLUX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("FLUX_KEY_ALIAS")
                keyPassword = System.getenv("FLUX_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val rel = signingConfigs.getByName("release")
            if (rel.storeFile != null) signingConfig = rel
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources { noCompress += listOf("bin", "tgs") }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}


dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("com.airbnb.android:lottie-compose:6.6.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("dev.chrisbanes.haze:haze:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Firestore sync (chats + messages). Inactive until google-services.json is added.
    val firebaseBom = platform("com.google.firebase:firebase-bom:33.7.0")
    implementation(firebaseBom)
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
}

// ---------------------------------------------------------------------------------------------
// Gift assets. The iOS app bundles them from Flux/Resources (NFT packs + Plush Pepe), built from
// https://cdn.changes.tg/gifts. They are copied into the APK assets under gifts/ and verified, so a
// build without gifts fails instead of producing an APK with an empty shop.
// ---------------------------------------------------------------------------------------------
val iosResources: File = listOf("ios/Flux/Resources", "Flux/Resources").map { rootProject.file(it) }
    .firstOrNull { it.isDirectory } ?: rootProject.file("Flux/Resources")
val giftAssetsDir = layout.buildDirectory.dir("generated/giftAssets")

val copyGiftAssets = tasks.register<Copy>("copyGiftAssets") {
    from(iosResources) { include("NFT/**", "PlushPepe/**") }
    into(giftAssetsDir.map { it.dir("gifts") })
}

val verifyGiftAssets = tasks.register("verifyGiftAssets") {
    dependsOn(copyGiftAssets)
    val rootDir = giftAssetsDir.map { it.dir("gifts").asFile }
    doLast {
        val root = rootDir.get()
        fun files(sub: String, filter: (File) -> Boolean) = File(root, sub).walkTopDown().filter { it.isFile && filter(it) }.toList()
        val nftJson = files("NFT") { it.extension == "json" }
        val packs = files("NFT") { it.extension == "bin" }
        val atlases = files("") { it.name.endsWith("_patterns_atlas.png") }
        val ppModels = files("PlushPepe") { it.extension == "tgs" }
        val ppPngs = files("PlushPepe") { it.extension == "png" && !it.name.contains("atlas") }
        val problems = mutableListOf<String>()
        if (nftJson.size < 4) problems += "NFT collection json: ${nftJson.size} (expected 4)"
        if (packs.size < 4) problems += "NFT asset packs (.bin): ${packs.size} (expected 4)"
        if (atlases.size < 5) problems += "pattern atlases: ${atlases.size} (expected 5)"
        if (ppModels.size < 50) problems += "Plush Pepe .tgs models: ${ppModels.size} (expected >= 50)"
        if (ppPngs.size < 50) problems += "Plush Pepe .png models: ${ppPngs.size} (expected >= 50)"
        val slurper = groovy.json.JsonSlurper()
        val lines = (nftJson + files("PlushPepe") { it.extension == "json" }).map { jf ->
            @Suppress("UNCHECKED_CAST")
            val d = slurper.parse(jf) as Map<String, Any?>
            fun n(k: String) = (d[k] as? List<*>)?.size ?: 0
            "${d["gift"]}: models=${n("models")} backdrops=${n("backdrops")} patterns=${n("patterns")}"
        }
        val summary = "source=${iosResources.path} | packs=${packs.size} atlases=${atlases.size} plushPepe tgs=${ppModels.size} png=${ppPngs.size} | " +
            lines.joinToString(" | ")
        println("::notice title=Gift assets::$summary")
        if (problems.isNotEmpty()) {
            throw GradleException("Gift assets are missing or incomplete (" + problems.joinToString("; ") +
                "). Expected them in ${iosResources.path}/NFT and ${iosResources.path}/PlushPepe.")
        }
    }
}

android.sourceSets.getByName("main").assets.srcDir(giftAssetsDir)
tasks.configureEach {
    if (name.startsWith("merge") && name.endsWith("Assets")) dependsOn(verifyGiftAssets)
    if (name.startsWith("lintVital") || name.startsWith("generate") && name.endsWith("LintModel")) dependsOn(verifyGiftAssets)
}
