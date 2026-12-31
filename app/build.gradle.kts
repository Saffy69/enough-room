plugins {
    id("com.android.application") version "8.8.0"
    id("org.jetbrains.kotlin.android") version "2.0.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.0"
}

android {
    namespace = "org.enoughroom.spatial"
    compileSdk = 35
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "org.enoughroom.spatial"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
        ndk { abiFilters.add("arm64-v8a") }
    }

    sourceSets["main"].java.srcDir("../geometry/src/main/java")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("com.pico.spatial:bom:6.3.4"))
    implementation("com.pico.spatial.foundation:foundation")
    implementation("com.pico.spatial.core:core")
    implementation("com.pico.spatial.tracking:tracking")
    implementation("com.pico.spatial.sense:sense")
    implementation("com.pico.spatial.ui:foundation")
    implementation("com.pico.spatial.ui:platform")
    implementation("com.pico.spatial.ui:design")
}

configurations.all {
    exclude(group = "androidx.compose.ui", module = "ui")
    exclude(group = "androidx.compose.ui", module = "ui-graphics")
    exclude(group = "androidx.compose.ui", module = "ui-text")
    exclude(group = "androidx.compose.foundation", module = "foundation")
}

// Cache all reports at build time so a drag or chair change is an instant lookup.
val compileStudies by tasks.registering(JavaCompile::class) {
    source("../geometry/src/main/java", "../tools/java/org/enoughroom/tools/BuildStudies.java")
    classpath = files()
    options.release.set(17)
    destinationDirectory.set(layout.buildDirectory.dir("study-classes"))
}
val studyAssets = layout.buildDirectory.dir("generated/study-assets")
val generateStudies by tasks.registering(JavaExec::class) {
    classpath = files(compileStudies)
    mainClass.set("org.enoughroom.tools.BuildStudies")
    args(studyAssets.get().asFile.absolutePath)
    maxHeapSize = "192m"
    outputs.dir(studyAssets)
}
android.sourceSets["main"].assets.srcDir(studyAssets)
tasks.named("preBuild") { dependsOn(generateStudies) }
