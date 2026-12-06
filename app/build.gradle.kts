import java.security.MessageDigest

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "org.bramble.launcher"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.bramble.launcher"
        minSdk = 30
        targetSdk = 35
        versionCode = 6
        versionName = "0.2.0"
        manifestPlaceholders["appLabel"] = "Bramble"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug { manifestPlaceholders["testOnly"] = "true" }
        release { manifestPlaceholders["testOnly"] = "false"; isMinifyEnabled = false }
        create("alpha") {
            initWith(getByName("release"))
            versionNameSuffix = "-alpha.5"
            signingConfig = signingConfigs.getByName("debug")
            manifestPlaceholders["testOnly"] = "false"
            manifestPlaceholders["appLabel"] = "Bramble Alpha"
            matchingFallbacks += listOf("release")
        }
        create("base") {
            initWith(getByName("alpha"))
            versionNameSuffix = "-alpha.5-base"
            manifestPlaceholders["appLabel"] = "Bramble Base Alpha"
            matchingFallbacks += listOf("alpha", "release")
        }
    }
    // The public base APK contains Bramble and its reader, without companion installation APKs.
    sourceSets.getByName("main").assets.setSrcDirs(emptyList<String>())
    listOf("debug", "release", "alpha").forEach { sourceSets.getByName(it).assets.srcDir("src/main/assets") }
    sourceSets.getByName("base").assets.srcDir(layout.buildDirectory.dir("generated/baseAssets"))
    // Preserve an established local signing identity; fresh machines use AGP's generated debug key.
    val establishedDevelopmentKey = file("${System.getProperty("user.home")}/.android/debug.keystore")
    if (establishedDevelopmentKey.isFile) signingConfigs.getByName("debug").storeFile = establishedDevelopmentKey
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = true }
    androidResources { noCompress += "apk" }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("net.sf.kxml:kxml2:2.3.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    androidTestImplementation("junit:junit:4.13.2")
}
val verifyIncludedApks = tasks.register("verifyIncludedApks") {
    inputs.dir("src/main/assets/included-apps")
    doLast {
        @Suppress("UNCHECKED_CAST")
        val entries=groovy.json.JsonSlurper().parse(file("src/main/assets/included-apps/catalog.json")) as List<Map<String,Any>>
        entries.forEach { entry ->
            val apk=file("src/main/assets/"+entry["asset"])
            check(apk.isFile) { "Missing included APK: ${entry["packageName"]}. Run tools/Prepare-IncludedApps.py." }
            val digest=MessageDigest.getInstance("SHA-256")
            apk.inputStream().use { input -> val buffer=ByteArray(65536); while(true) { val count=input.read(buffer); if(count<0) break; digest.update(buffer,0,count) } }
            check(digest.digest().joinToString("") { "%02x".format(it) }==entry["sha256"]) { "Included APK integrity check failed: ${entry["packageName"]}" }
        }
    }
}
tasks.matching { it.name in setOf("preDebugBuild", "preReleaseBuild", "preAlphaBuild") }.configureEach { dependsOn(verifyIncludedApks) }
val prepareBaseAssets = tasks.register<Sync>("prepareBaseAssets") {
    from("src/main/assets") { exclude("included-apps/**") }
    into(layout.buildDirectory.dir("generated/baseAssets"))
    doLast {
        val catalog=layout.buildDirectory.file("generated/baseAssets/included-apps/catalog.json").get().asFile
        catalog.parentFile.mkdirs(); catalog.writeText("[]\n")
    }
}
tasks.matching { it.name == "preBaseBuild" }.configureEach { dependsOn(prepareBaseAssets) }
