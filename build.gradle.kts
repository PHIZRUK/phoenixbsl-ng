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
    dependsOn(tasks.shadowJar)
    executable("jpackage")
    args(
        "--name", "phoenixbsl-ng",
        "--type", "msi",
        "--input", "build/libs",
        "--main-jar", "phoenixbsl-ng-$version.jar",
        "--win-dir-chooser",
        "--win-shortcut",
        "--win-menu",
        "--app-version", version.toString(),
        "--vendor", "071vvp (fork of otymko)"
    )
}

javafx {
    version = "21.0.5"
    modules("javafx.controls", "javafx.fxml")
}

val portableRuntimeDir = layout.buildDirectory.dir("portable/runtime")
val portableStageDir = layout.buildDirectory.dir("portable/stage")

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
        "java.base,java.desktop,java.logging,java.xml,java.naming,java.management,java.scripting,java.net.http,jdk.unsupported,jdk.crypto.ec,jdk.zipfs",
        "--strip-debug",
        "--no-header-files",
        "--no-man-pages",
        "--compress=zip-6",
        "--output", runtimeDir.absolutePath
    )
}

val preparePortableFiles = tasks.register("preparePortableFiles") {
    dependsOn(tasks.shadowJar, createPortableRuntime)
    val stageDir = portableStageDir.get().asFile
    outputs.dir(stageDir)
    doLast {
        stageDir.mkdirs()
        File(stageDir, "app").mkdirs()
        File(stageDir, "data").mkdirs()
        File(stageDir, "portable.flag").writeText("portable\n", Charsets.UTF_8)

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
            Phoenix BSL NG v${project.version} (Portable Edition)
            ======================================================

            1. Распакуйте архив в любой каталог (установка и права администратора не требуются,
               Java 21 уже встроена в папку runtime\).
            2. Поместите bsl-language-server в папку app\bsl-language-server\:
               - либо bsl-language-server.exe (из bsl-language-server_win.zip),
               - либо bsl-language-server.jar (в Настройках включите "Использовать BSL LS jar",
                 встроенная Java из runtime\ подхватится автоматически).
            3. Запустите phoenixbsl-ng.cmd (или phoenixbsl-ng-debug.cmd для просмотра логов в консоли).

            Настройки (Configuration.json) и логи хранятся локально в папке data\.
            Если папка приложения доступна только на чтение (общая папка на RDP-сервере),
            настройки автоматически сохранятся в %USERPROFILE%\phoenixbsl\.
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
    from(portableRuntimeDir) {
        into("$rootPrefix/runtime")
    }
}
