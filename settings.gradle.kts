pluginManagement {
	repositories {
		maven("https://maven.fabricmc.net/") { name = "Fabric" }
		maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
		mavenCentral()
		gradlePluginPortal()
	}
}

plugins {
	id("dev.kikugie.stonecutter") version "0.10.1"
	// Applies the right Fabric Loom per version: the remapping one for obfuscated 1.21.x, plain Loom for 26.x.
	id("dev.kikugie.loom-back-compat") version "0.4.3"
}

stonecutter {
	create(rootProject) {
		// One build per Minecraft version. Versions whose jars come out identical are shipped as one jar
		// (see tools/release/group_jars.py); all of them are also bundled into one universal jar.
		versions("1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11",
			"26.1", "26.1.1", "26.1.2", "26.2", "26.3", "26.4")
		vcsVersion = "1.21.11"
	}
}

rootProject.name = "wynnmobile"
