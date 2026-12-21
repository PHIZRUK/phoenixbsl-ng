import java.net.URI

plugins {
    java
    jacoco
    id("org.openjfx.javafxplugin") version "0.1.0"
    id("com.gradleup.shadow") version "8.3.5"
    id("io.freefair.lombok") version "8.11"
}

repositories {
    mavenCentral()
}

group = "com.github.otymko.phoenixbsl"
version = "0.6.0"

dependencies {
    implementation("net.java.dev.jna:jna-platform:5.15.0")
    implementation("org.eclipse.lsp4j:org.eclipse.lsp4j:0.23.1")
    implementation("ch.qos.logback:logback-classic:1.5.12")
    implementation("lc.kra.system:system-hook:3.8")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.18.2")
    implementation("io.github.mkpaz:atlantafx-base:2.0.1")

    testImplementation("com.hynnet:jacob:1.18")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.assertj:assertj-core:3.26.3")
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:unchecked")
    options.compilerArgs.add("-Xlint:deprecation")
}

tasks.jar {
    val mainClass = "com.github.otymko.phoenixbsl.PhoenixLauncher"
    manifest {
        attributes["Main-Class"] = mainClass
        attributes["Implementation-Version"] = project.version
    }
    enabled = false
    dependsOn(tasks.shadowJar)
}

tasks.shadowJar {
    archiveBaseName.set("phoenixbsl-ng")
    archiveClassifier.set("")
    manifest {
        attributes["Main-Class"] = "com.github.otymko.phoenixbsl.PhoenixLauncher"
        attributes["Implementation-Version"] = project.version
    }
    mergeServiceFiles()
}

tasks.register<Exec>("jpackage") {
    dependsOn(tasks.shadowJar, "createPortableRuntime", "downloadBslLs")
    val msiInputDir = layout.buildDirectory.dir("jpackage/input").get().asFile
    val distDir = layout.buildDirectory.dir("distributions").get().asFile
    doFirst {
        msiInputDir.deleteRecursively()
        msiInputDir.mkdirs()
        tasks.shadowJar.get().archiveFile.get().asFile.copyTo(
            File(msiInputDir, "phoenixbsl-ng-$version.jar"), overwrite = true
        )
        val bslDir = File(msiInputDir, "bsl-language-server")
        bslDir.mkdirs()
        layout.buildDirectory.file("portable/cache/bsl-language-server-1.0.7-exec.jar").get().asFile.copyTo(
            File(bslDir, "bsl-language-server.jar"), overwrite = true
        )
        distDir.mkdirs()
        File(distDir, "phoenixbsl-ng-$version.msi").delete()
    }
    val jpackageExe = File(System.getProperty("java.home"), "bin/jpackage.exe").takeIf { it.exists() }
        ?: File(System.getProperty("java.home"), "bin/jpackage")
    executable(jpackageExe.absolutePath)
    args(
        "--name", "phoenixbsl-ng",
        "--type", "msi",
        "--dest", distDir.absolutePath,
        "--input", msiInputDir.absolutePath,
        "--main-jar", "phoenixbsl-ng-$version.jar",
        "--runtime-image", layout.buildDirectory.dir("portable/runtime").get().asFile.absolutePath,
        "--win-dir-chooser",
        "--win-shortcut",
        "--win-menu",
        "--win-per-user-install",
        "--app-version", version.toString(),
        "--vendor", "PHIZRUK (fork of otymko)"
    )
}

javafx {
    version = "21.0.5"
    modules("javafx.controls", "javafx.fxml")
}

val bslLsVersion = "1.0.7"
val bslLsDownloadUrl = "https://github.com/1c-syntax/bsl-language-server/releases/download/v$bslLsVersion/bsl-language-server-$bslLsVersion-exec.jar"
val bslLsCacheFile = layout.buildDirectory.file("portable/cache/bsl-language-server-$bslLsVersion-exec.jar")
val portableRuntimeDir = layout.buildDirectory.dir("portable/runtime")
val portableStageDir = layout.buildDirectory.dir("portable/stage")

val downloadBslLs = tasks.register("downloadBslLs") {
    val targetFile = bslLsCacheFile.get().asFile
    outputs.file(targetFile)
    doLast {
        if (!targetFile.exists() || targetFile.length() < 10_000_000L) {
            targetFile.parentFile.mkdirs()
            logger.lifecycle("Downloading BSL Language Server v$bslLsVersion from $bslLsDownloadUrl ...")
            URI(bslLsDownloadUrl).toURL().openStream().use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            logger.lifecycle("Downloaded: ${targetFile.absolutePath} (${targetFile.length()} bytes)")
        }
    }
}

val createPortableRuntime = tasks.register<Exec>("createPortableRuntime") {
    val runtimeDir = portableRuntimeDir.get().asFile
    outputs.dir(runtimeDir)
    doFirst {
        if (runtimeDir.exists()) {
            runtimeDir.deleteRecursively()
        }
    }
    val jlinkExe = File(System.getProperty("java.home"), "bin/jlink.exe").takeIf { it.exists() }
        ?: File(System.getProperty("java.home"), "bin/jlink")
    executable(jlinkExe.absolutePath)
    args(
        "--add-modules",
        listOf(
            "java.base",
            "java.compiler",
            "java.desktop",
            "java.instrument",
            "java.logging",
            "java.management",
            "java.naming",
            "java.net.http",
            "java.prefs",
            "java.rmi",
            "java.scripting",
            "java.security.jgss",
            "java.sql",
            "java.xml",
            "jdk.crypto.ec",
            "jdk.management",
            "jdk.unsupported",
            "jdk.zipfs"
        ).joinToString(","),
        "--strip-debug",
        "--no-header-files",
        "--no-man-pages",
        "--compress=zip-6",
        "--output", runtimeDir.absolutePath
    )
}

val preparePortableFiles = tasks.register("preparePortableFiles") {
    dependsOn(tasks.shadowJar, createPortableRuntime, downloadBslLs)
    val stageDir = portableStageDir.get().asFile
    outputs.dir(stageDir)
    doLast {
        stageDir.mkdirs()
        File(stageDir, "app/bsl-language-server").mkdirs()
        File(stageDir, "data").mkdirs()
        File(stageDir, "portable.flag").writeText("portable\n", Charsets.UTF_8)

        File(stageDir, "data/Configuration.json").writeText(
            """
            {
              "usePathToJarBSLLS": true,
              "pathToBSLLS": "app/bsl-language-server/bsl-language-server.jar",
              "pathToJava": "java",
              "useCustomBSLLSConfiguration": false,
              "pathToBSLLSConfiguration": ".bsl-language-server.json",
              "useGroupIssuesBySeverity": false,
              "project": "Базовый проект",
              "projects": []
            }
            """.trimIndent() + "\r\n",
            Charsets.UTF_8
        )

        File(stageDir, "phoenixbsl-ng.cmd").writeText(
            """
            @echo off
            setlocal
            cd /d "%~dp0"
            start "" "%~dp0runtime\bin\javaw.exe" -Dphoenix.home="%~dp0data" -jar "%~dp0lib\phoenixbsl-ng-${project.version}.jar"
            """.trimIndent() + "\r\n",
            Charsets.UTF_8
        )

        File(stageDir, "phoenixbsl-ng-debug.cmd").writeText(
            """
            @echo off
            setlocal
            cd /d "%~dp0"
            "%~dp0runtime\bin\java.exe" -Dphoenix.home="%~dp0data" -jar "%~dp0lib\phoenixbsl-ng-${project.version}.jar"
            pause
            """.trimIndent() + "\r\n",
            Charsets.UTF_8
        )

        File(stageDir, "README-PORTABLE.txt").writeText(
            """
            Phoenix BSL NG v${project.version} (Portable Edition — All-in-One)
            ===================================================================

            Всё уже включено:
            - Встроенная Java 21 LTS (runtime\)
            - Встроенный BSL Language Server v$bslLsVersion (app\bsl-language-server\bsl-language-server.jar, LGPL-3.0: https://github.com/1c-syntax/bsl-language-server)
            - Преднастроенный конфиг в data\Configuration.json

            Запуск:
            1. Распакуйте архив в любой каталог (установка и права администратора не требуются).
            2. Запустите phoenixbsl-ng.cmd (значок появится в трее) или phoenixbsl-ng-debug.cmd (с консолью).
            3. В Конфигураторе 1С откройте модуль и нажмите:
               - Ctrl+I — анализ кода
               - Ctrl+K — форматирование
               - Ctrl+J — быстрые исправления

            Настройки и логи хранятся локально в папке data\.
            """.trimIndent() + "\r\n",
            Charsets.UTF_8
        )
    }
}

tasks.register<Zip>("portableZip") {
    dependsOn(preparePortableFiles)
    archiveFileName.set("phoenixbsl-ng-${project.version}-portable-win64.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))

    val rootPrefix = "phoenixbsl-ng-${project.version}-portable"
    from(portableStageDir) {
        into(rootPrefix)
    }
    from(tasks.shadowJar.flatMap { it.archiveFile }) {
        into("$rootPrefix/lib")
    }
    from(bslLsCacheFile) {
        into("$rootPrefix/app/bsl-language-server")
        rename { "bsl-language-server.jar" }
    }
    from(portableRuntimeDir) {
        into("$rootPrefix/runtime")
    }
}
