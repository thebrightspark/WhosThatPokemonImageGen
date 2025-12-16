plugins {
	kotlin("jvm") version "2.2.21"
}

group = "brightspark"
version = "1.0-SNAPSHOT"

repositories {
	mavenCentral()
}

dependencies {
	val ktorVersion = "3.3.3"
	implementation("io.ktor:ktor-client-core:${ktorVersion}")
	implementation("io.ktor:ktor-client-cio:${ktorVersion}")
}

kotlin {
	jvmToolchain(21)
}
