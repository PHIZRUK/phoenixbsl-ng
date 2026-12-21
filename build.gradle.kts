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
