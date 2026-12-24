import java.util.Properties

plugins {
    id("com.android.application")
}

val netHackDir = layout.projectDirectory.dir("src/main/cpp/NetHack")
val coreBranch = providers.exec {
    commandLine("git", "-C", netHackDir.asFile.absolutePath, "rev-parse", "--abbrev-ref", "HEAD")
}.standardOutput.asText.get().trim()
val coreRevision = providers.exec {
    commandLine("git", "-C", netHackDir.asFile.absolutePath, "rev-parse", "HEAD")
}.standardOutput.asText.get().trim()
val isCn = coreBranch == "NetHack-5.0-and-cn"

android {
    namespace = "com.yywspace.anethack"
    compileSdk = 34

    defaultConfig {
        applicationId = if (isCn) "com.yywspace.anethack.cn" else "com.yywspace.anethack"
        minSdk = 29
        targetSdk = 34
        versionCode = 16
        // 版本格式：<native版本>-app<主版本>.<次版本>.<修订版本>[-preN]；preN 为可选预发布后缀
        versionName = "5.0.0-app3.5.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "IS_CN_CORE", isCn.toString())
        externalNativeBuild {
            cmake {
                arguments.add("-DIS_CN_CORE=${if (isCn) "ON" else "OFF"}")
            }
        }
    }

    signingConfigs {
        create("release") {
            val file = rootProject.file("keystore.properties")
            val properties = Properties()
            if (file.exists()) {
                file.inputStream().use { properties.load(it) }
            }
            storeFile = properties.getProperty("storeFile")?.let { rootProject.file(it) }
            storePassword = properties.getProperty("storePassword")
            keyAlias = properties.getProperty("keyAlias")
            keyPassword = properties.getProperty("keyPassword")
        }
    }

    buildTypes {
        create("minified") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".minified"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    ndkVersion = "28.2.13676358"
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.add("-XXLanguage:+ExplicitBackingFields")
    }
}

val appVersionName = android.defaultConfig.versionName

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set(
                "ANetHack-$appVersionName${if (isCn) "-cn" else ""}.apk"
            )
        }
    }
}



dependencies {

    implementation("androidx.core:core-ktx:1.13.0")
    implementation("androidx.activity:activity-ktx:1.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.10.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("androidx.preference:preference:1.2.1")
    implementation("com.github.getActivity:XXPermissions:20.0")
    implementation("com.google.code.gson:gson:2.15.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}

val netHackAssetsDir = layout.projectDirectory.dir("src/main/assets/nethackdir")
val generateAssetsScript = rootProject.file("scripts/generate-nethack-assets.ps1")

val prepareAboutDocuments = tasks.register<Copy>("prepareAboutDocuments") {
    from(rootProject.file("LICENSE"))
    from(rootProject.file("THIRD_PARTY_NOTICES.md"))
    into(layout.projectDirectory.dir("src/main/assets"))
    rename("THIRD_PARTY_NOTICES.md", "third_party_notices.md")
}

val generateNetHackAssets = tasks.register<Exec>("generateNetHackAssets") {
    group = "build"
    description = "Generate NetHack game data and copy core data files"
    inputs.file(generateAssetsScript)
    inputs.property("coreBranch", coreBranch)
    inputs.property("coreRevision", coreRevision)
    inputs.dir(netHackDir.dir("dat"))
    inputs.dir(netHackDir.dir("src"))
    inputs.dir(netHackDir.dir("sound/wav"))
    inputs.dir(netHackDir.dir("win/share"))
    inputs.file(netHackDir.file("sys/windows/GNUmakefile"))
    outputs.file(netHackAssetsDir.file("nhdat"))
    outputs.file(netHackAssetsDir.file("symbols"))
    outputs.file(netHackAssetsDir.file("license"))
    outputs.file(layout.projectDirectory.file("src/main/cpp/tile.c"))
    outputs.file(layout.projectDirectory.file("src/main/assets/tiles/default_tiles_16x16.png"))
    outputs.dir(layout.projectDirectory.dir("src/main/assets/sound"))

    workingDir = rootProject.projectDir
    commandLine(
        "powershell",
        "-NoProfile",
        "-ExecutionPolicy", "Bypass",
        "-File", generateAssetsScript.absolutePath
    )
}

tasks.named("preBuild") {
    dependsOn(generateNetHackAssets, prepareAboutDocuments)
}
