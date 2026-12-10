plugins {
	id("dev.kikugie.loom-back-compat")
}

val mc: String = stonecutter.current.version
fun at(range: String) = stonecutter.eval(mc, range)

data class Deps(val fabricApi: String, val modMenu: String)

val deps = when (mc) {
	"1.21.4" -> Deps("0.119.4+1.21.4", "13.0.4")
	"1.21.5" -> Deps("0.128.2+1.21.5", "14.0.2")
	"1.21.6" -> Deps("0.128.2+1.21.6", "15.0.2")
	"1.21.7" -> Deps("0.129.0+1.21.7", "15.0.2")
	"1.21.8" -> Deps("0.136.1+1.21.8", "15.0.2")
	"1.21.9" -> Deps("0.134.1+1.21.9", "16.0.1")
	"1.21.10" -> Deps("0.138.4+1.21.10", "16.0.1")
	"1.21.11" -> Deps("0.141.7+1.21.11", "17.0.1")
	"26.1" -> Deps("0.145.1+26.1", "18.0.2")
	"26.1.1" -> Deps("0.145.4+26.1.1", "18.0.2")
	"26.1.2" -> Deps("0.155.4+26.1.2", "18.0.2")
	"26.2" -> Deps("0.161.1+26.2", "20.0.4")
	"26.3" -> Deps("0.169.0+26.3", "21.0.2")
	"26.4" -> Deps("0.169.3+26.4", "21.0.2")
	else -> error("No dependencies set for Minecraft $mc")
}
val javaVersion = if (at(">=26.1")) 25 else 21

// Versions whose builds come out identical share one jar. This is the Minecraft range each jar declares.
val mcRange = when (mc) {
	"1.21.6", "1.21.7", "1.21.8" -> ">=1.21.6 <=1.21.8"
	"1.21.9", "1.21.10" -> ">=1.21.9 <=1.21.10"
	"26.1", "26.1.1", "26.1.2" -> ">=26.1 <=26.1.2"
	else -> mc
}

version = "${property("mod_version")}+$mc"
group = "dev.wynnmobile"
// The name must contain "touchcontroller": Amethyst then opens its multi-touch channel automatically.
base { archivesName.set("wynnmobile-touchcontroller") }

repositories {
	maven("https://maven.terraformersmc.com/releases/") { name = "TerraformersMC" }
}

dependencies {
	minecraft("com.mojang:minecraft:$mc")
	loomx.applyMojangMappings()
	modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")
	modImplementation("net.fabricmc.fabric-api:fabric-api:${deps.fabricApi}")
	// Optional: Mod Menu opens our settings from the mods list. Not required at run time.
	modCompileOnly("com.terraformersmc:modmenu:${deps.modMenu}")
}

loom {
	runConfigs.all {
		runDir = "../../run/$mc"
		vmArg("-Dwynnmobile.auditMixins=true")
	}
}

tasks.processResources {
	val props = mapOf("version" to project.version, "minecraft" to mcRange, "java" to javaVersion)
	inputs.properties(props)
	filesMatching("fabric.mod.json") { expand(props) }
	filesMatching("wynnmobile.mixins.json") { expand(props) }
}

tasks.withType<JavaCompile>().configureEach { options.release.set(javaVersion) }

java {
	sourceCompatibility = JavaVersion.toVersion(javaVersion)
	targetCompatibility = JavaVersion.toVersion(javaVersion)
}

tasks.jar { from(rootProject.file("LICENSE")) }

// Production-style test runs (real launcher setup, not the development one):
//   ./gradlew release :<mc>:prodServer      a Fabric server for this version (run/prod-server-<mc>)
//   ./gradlew :<mc>:prodClient -PprodArgs="--quickPlayMultiplayer localhost"
// The client loads the all-versions jar from build/release plus Fabric API, as a player would.
val prodFabricApi = configurations.detachedConfiguration(dependencies.create("net.fabricmc.fabric-api:fabric-api:${deps.fabricApi}"))
	.apply { isTransitive = false }

tasks.register<net.fabricmc.loom.task.prod.ClientProductionRunTask>("prodClient") {
	mods.from(rootProject.layout.buildDirectory.file("release/wynnmobile-touchcontroller-${project.property("mod_version")}.jar"))
	mods.from(prodFabricApi)
	runDir.set(rootProject.file("run/prod-$mc"))
	jvmArgs.add("-Dwynnmobile.auditMixins=true")
	providers.gradleProperty("prodArgs").orNull?.let { programArgs.addAll(it.split(" ")) }
}

tasks.register<net.fabricmc.loom.task.prod.ServerProductionRunTask>("prodServer") {
	mods.from(prodFabricApi)
	runDir.set(rootProject.file("run/prod-server-$mc"))
	programArgs.add("nogui")
}
