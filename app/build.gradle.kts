import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.imageio.ImageIO

plugins {
    id("com.android.application")
}

val netHackDir = layout.projectDirectory.dir("src/main/cpp/NetHack")
val coreBranch = providers.exec {
    commandLine("git", "-C", netHackDir.asFile.absolutePath, "rev-parse", "--abbrev-ref", "HEAD")
}.standardOutput.asText.get().trim()
val isCn = coreBranch == "NetHack-5.0-and-cn"

android {
    namespace = "com.yywspace.anethack"
    compileSdk = 34

    defaultConfig {
        applicationId = if (isCn) "com.yywspace.anethack.cn" else "com.yywspace.anethack"
        minSdk = 29
        targetSdk = 34
        versionCode = 14
        // 版本格式：<native版本>-app<主版本>.<次版本>.<修订版本>
        versionName = "5.0.0-app3.5.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "IS_CN_CORE", isCn.toString())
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

val generateNetHackAssets = tasks.register<Exec>("generateNetHackAssets") {
    group = "build"
    description = "Generate NetHack game data and copy core data files"
    inputs.dir(netHackDir.dir("dat"))
    inputs.dir(netHackDir.dir("src"))
    inputs.dir(netHackDir.dir("win/share"))
    outputs.file(netHackAssetsDir.file("nhdat"))
    outputs.file(netHackAssetsDir.file("symbols"))
    outputs.file(netHackAssetsDir.file("license"))
    outputs.file(layout.projectDirectory.file("src/main/cpp/tile.c"))
    outputs.file(layout.projectDirectory.file("src/main/assets/tiles/default_tiles_16x16.png"))

    val core = netHackDir.asFile
    val stage = core.resolve(".nhdat-build")
    // 优先使用 MSYS2_ROOT，未设置时使用默认安装目录。
    val msysRoot = File(System.getenv("MSYS2_ROOT") ?: "D:/MySoftware/mysys64")
    val makeExe = msysRoot.resolve("mingw64/bin/mingw32-make.exe")
    val gccExe = msysRoot.resolve("mingw64/bin/gcc.exe")
    if (!makeExe.isFile || !gccExe.isFile) {
        throw GradleException(
            "MSYS2 not found at $msysRoot; set MSYS2_ROOT or edit the default in app/build.gradle.kts"
        )
    }

    workingDir = stage
    commandLine(
        makeExe.absolutePath,
        "-f", "GNUmakefile",
        "dlb", "tilemap", "../win/win32/tiles.bmp"
    )
    environment(
        "PATH",
        "$msysRoot/usr/bin;$msysRoot/mingw64/bin;" + System.getenv("PATH")
    )

    doFirst {
        stage.deleteRecursively()
        stage.mkdirs()
        core.resolve("sys/windows/GNUmakefile").copyTo(stage.resolve("GNUmakefile"), overwrite = true)
        // Windows GNUmakefile expects the Lua sources under lib/lua-5.4.8.
        val luaRoot = core.resolve("lib/lua-5.4.8")
        luaRoot.mkdirs()
        val luaLink = luaRoot.resolve("src")
        if (!luaLink.exists()) {
            val luaDir = core.parentFile.resolve("Lua/lua")
            ProcessBuilder(
                "cmd", "/c", "mklink", "/J", luaLink.path, luaDir.path
            ).inheritIO().start().waitFor()
        }
    }

    doLast {
        val built = core.resolve("binary").listFiles()
            ?.filter { it.name.startsWith("nhdat") }
            ?.maxByOrNull { it.lastModified() }
            ?: throw GradleException("nhdat was not generated")
        built.copyTo(netHackAssetsDir.file("nhdat").asFile, overwrite = true)
        core.resolve("dat/symbols").copyTo(
            netHackAssetsDir.file("symbols").asFile,
            overwrite = true
        )
        core.resolve("dat/license").copyTo(
            netHackAssetsDir.file("license").asFile,
            overwrite = true
        )
        // tilemap writes into core src/, which CMake also globs; move it out.
        val tileArchive = layout.projectDirectory.file("src/main/cpp/tile.c").asFile
        tileArchive.parentFile.mkdirs()
        Files.move(
            core.resolve("src/tile.c").toPath(),
            tileArchive.toPath(),
            StandardCopyOption.REPLACE_EXISTING
        )
        val tiles = ImageIO.read(core.resolve("win/win32/tiles.bmp"))
        requireNotNull(tiles) { "tiles.bmp could not be read" }
        ImageIO.write(
            tiles,
            "png",
            layout.projectDirectory.file("src/main/assets/tiles/default_tiles_16x16.png").asFile
        )
        stage.deleteRecursively()
    }
}

tasks.named("preBuild") {
    dependsOn(generateNetHackAssets)
}
