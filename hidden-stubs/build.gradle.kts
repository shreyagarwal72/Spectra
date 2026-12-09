plugins {
    id("java-library")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

val androidStubs by sourceSets.creating

sourceSets.main {
    compileClasspath += androidStubs.output
}
