plugins {
    kotlin("jvm") version "2.1.0"
    application
    id("org.jetbrains.kotlinx.kover") version "0.9.11"
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(kotlin("stdlib"))
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("com.chenliyi.expense.MainKt")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

tasks.test {
    useJUnitPlatform()
}

// Static analysis: run detekt as part of `check` so a clean `build` cannot skip it.
detekt {
    buildUponDefaultConfig = true
    ignoreFailures = false
}

tasks.check {
    dependsOn(tasks.detekt)
    // Coverage reports are produced by the build itself, so `gradlew build` on a clean
    // clone leaves the HTML and XML reports under build/reports/kover/.
    dependsOn(tasks.named("koverHtmlReport"), tasks.named("koverXmlReport"))
}
