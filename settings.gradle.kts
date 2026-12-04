// Lets Gradle fetch the JDK 21 toolchain on a machine that only has a newer JDK installed, which
// is what the JDK 23 leg of the CI matrix is: Gradle runs on 23, compiles with the 21 toolchain.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.9.0"
}

rootProject.name = "expense-tracker"
