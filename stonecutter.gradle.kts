plugins {
	id("dev.kikugie.stonecutter")
}

stonecutter active "1.21.11"

// One jar per group of versions whose builds are identical (checked by comparing the class files).
// The first version of each group is the one shipped; its jar declares the whole range.
val releaseGroups = linkedMapOf(
	"1.21.4" to "1.21.4", "1.21.5" to "1.21.5", "1.21.6" to "1.21.6-1.21.8", "1.21.9" to "1.21.9-1.21.10",
	"1.21.11" to "1.21.11", "26.1" to "26.1-26.1.2", "26.2" to "26.2", "26.3" to "26.3", "26.4" to "26.4",
)
val modVersion = property("mod_version") as String
val releaseDir = layout.buildDirectory.dir("release")

val releaseJars = tasks.register<Copy>("releaseJars") {
	group = "project"
	description = "Collects one jar per Minecraft version group into build/release/versions."
	releaseGroups.forEach { (node, label) ->
		dependsOn(":$node:build")
		from(project(":$node").layout.buildDirectory.dir("libs")) {
			include("*-$modVersion+$node.jar") // only this version: old builds stay in libs
			rename { "wynnmobile-touchcontroller-$modVersion+mc$label.jar" }
		}
	}
	into(releaseDir.map { it.dir("versions") })
}

// One download for every version. Fabric Loader picks the nested jar whose Minecraft range matches
// the game. To keep it small, every distinct file is stored once: files are grouped by the set of
// versions that share the exact same bytes, and each such group becomes a small nested "part" jar
// that only loads on those versions (Fabric skips nested jars whose requirements don't match).
// Files every version shares sit in the outer jar. The game's class loader sees all loaded jars
// together, so each version still gets every file it needs.
//
// The outer jar's mod ID is "touchcontroller": Zalith Launcher only starts its multi-touch channel
// (TOUCH_CONTROLLER_PROXY_SOCKET) when an enabled mod has that ID, and it reads only the outer
// fabric.mod.json. The real mod inside keeps the ID "wynnmobile". Amethyst checks the file name
// instead, which also contains "touchcontroller". The real TouchController mod can't be installed
// alongside, but the two can't share the launcher's channel anyway.
val universalJar = tasks.register("universalJar") {
	group = "project"
	description = "Builds the all-versions jar that bundles every version group's jar."
	dependsOn(releaseJars)
	val out = releaseDir.map { it.file("wynnmobile-touchcontroller-$modVersion.jar") }
	val versionsDir = releaseDir.map { it.dir("versions") }
	val icon = file("src/main/resources/assets/wynnmobile/icon.png")
	val license = file("LICENSE")
	inputs.files(releaseJars)
	outputs.file(out)
	doLast {
		fun readJar(f: File): Map<String, ByteArray> = java.util.zip.ZipFile(f).use { z ->
			z.entries().asSequence().filter { !it.isDirectory }.associate { it.name to z.getInputStream(it).readBytes() }
		}
		fun jarBytes(files: Map<String, ByteArray>): ByteArray {
			val bos = java.io.ByteArrayOutputStream()
			java.util.zip.ZipOutputStream(bos).use { zos ->
				for ((name, data) in files.toSortedMap()) {
					val e = java.util.zip.ZipEntry(name)
					e.time = 315532800000L // fixed date: reproducible jars
					zos.putNextEntry(e); zos.write(data); zos.closeEntry()
				}
			}
			return bos.toByteArray()
		}
		fun range(label: String): String {
			val p = label.split("-")
			return if (p.size == 2) "\">=${p[0]} <=${p[1]}\"" else "\"$label\""
		}
		val labels = releaseGroups.values.toList()
		val jars = labels.associateWith { readJar(versionsDir.get().file("wynnmobile-touchcontroller-$modVersion+mc$it.jar").asFile) }
		val ownOnly = setOf("fabric.mod.json", "wynnmobile.mixins.json", "META-INF/MANIFEST.MF")

		// For every file: which versions carry exactly this content?
		val buckets = linkedMapOf<List<String>, MutableMap<String, ByteArray>>()
		val own = labels.associateWith { sortedMapOf<String, ByteArray>() }
		for (name in jars.values.flatMap { it.keys }.toSortedSet()) {
			val byContent = linkedMapOf<String, MutableList<String>>()
			val bytesOf = mutableMapOf<String, ByteArray>()
			for (l in labels) {
				val data = jars.getValue(l)[name] ?: continue
				val h = java.security.MessageDigest.getInstance("SHA-1").digest(data).joinToString("") { "%02x".format(it) }
				byContent.getOrPut(h) { mutableListOf() } += l
				bytesOf[h] = data
			}
			for ((h, users) in byContent) {
				if (users.size == 1 || name in ownOnly) users.forEach { own.getValue(it)[name] = bytesOf.getValue(h) }
				else buckets.getOrPut(users) { sortedMapOf() }[name] = bytesOf.getValue(h)
			}
		}

		val outer = sortedMapOf<String, ByteArray>()
		val nested = mutableListOf<String>()
		var part = 0
		for ((users, files) in buckets) {
			if (users.size == labels.size) { outer.putAll(files); continue }
			part++
			files["fabric.mod.json"] = """{"schemaVersion":1,"id":"wynnmobile_part$part","version":"$modVersion","name":"WynnMobile shared files","environment":"client","depends":{"minecraft":[${users.joinToString(",") { range(it) }}]},"custom":{"modmenu":{"parent":"wynnmobile"}}}""".toByteArray()
			val n = "META-INF/jars/wynnmobile-part$part.jar"
			outer[n] = jarBytes(files); nested += n
		}
		for (l in labels) {
			val n = "META-INF/jars/wynnmobile-touchcontroller-$modVersion+mc$l.jar"
			outer[n] = jarBytes(own.getValue(l)); nested += n
		}
		val list = nested.joinToString(",\n    ") { "{ \"file\": \"$it\" }" }
		outer["fabric.mod.json"] = """
			|{
			|  "schemaVersion": 1,
			|  "id": "touchcontroller",
			|  "version": "$modVersion",
			|  "name": "WynnMobile (all versions)",
			|  "description": "Contains WynnMobile for every supported Minecraft version and loads the right one.",
			|  "license": "MIT",
			|  "icon": "assets/wynnmobile/icon.png",
			|  "environment": "client",
			|  "depends": { "wynnmobile": "*" },
			|  "jars": [
			|    $list
			|  ],
			|  "custom": { "modmenu": { "parent": "wynnmobile" } }
			|}
			|""".trimMargin().toByteArray()
		outer["assets/wynnmobile/icon.png"] = icon.readBytes()
		outer["LICENSE"] = license.readBytes()
		out.get().asFile.writeBytes(jarBytes(outer))
		logger.lifecycle("Universal jar: $part shared parts, ${out.get().asFile.length() / 1024} KB")
	}
}

tasks.register("release") {
	group = "project"
	description = "Builds the per-version jars and the all-versions jar into build/release."
	dependsOn(universalJar)
}

tasks.register("chiseledBuild") {
	group = "project"
	description = "Builds every Minecraft version."
	dependsOn(stonecutter.tasks.names("build").map { it.values })
}

// Plain renames between versions. The source uses the 1.21.11 names; older or newer nodes get theirs
// swapped in, in the generated copy only. Each must be a unique, order-independent 1:1 swap.
stonecutter parameters {
	replacements {
		string(current.parsed < "1.21.11") {
			replace("net.minecraft.resources.Identifier", "net.minecraft.resources.ResourceLocation")
			replace("Identifier.fromNamespaceAndPath", "ResourceLocation.fromNamespaceAndPath")
			replace("Identifier ", "ResourceLocation ")
			replace("animal.equine.AbstractHorse", "animal.horse.AbstractHorse")
			replace("(Level level, Entity entity, boolean detached", "(net.minecraft.world.level.BlockGetter level, Entity entity, boolean detached")
			replace("cam.forwardVector()", "cam.getLookVector()")
			replace("cam.upVector()", "cam.getUpVector()")
			replace("cam.leftVector()", "cam.getLeftVector()")
		}
		string(current.parsed < "1.21.6") {
			replace("net.minecraft.client.renderer.RenderPipelines", "net.minecraft.client.renderer.RenderType")
			replace("RenderPipelines.GUI_TEXTURED", "RenderType::guiTextured")
			replace("cam.position()", "cam.getPosition()")
		}
		// 26.1: the GUI draws by "extracting" render state; several classes and methods were renamed.
		string(current.parsed >= "26.1") {
			replace("net.minecraft.client.gui.GuiGraphics;", "net.minecraft.client.gui.GuiGraphicsExtractor;")
			replace("(GuiGraphics ", "(GuiGraphicsExtractor ")
			replace("g.drawString(", "g.text(")
			replace("g.drawCenteredString(", "g.centeredText(")
			replace("net.minecraft.world.inventory.ClickType", "net.minecraft.world.inventory.ContainerInput")
			replace("ClickType type", "ContainerInput type")
			replace("ClickType.THROW", "ContainerInput.THROW")
			replace("Screens.getButtons(", "Screens.getWidgets(")
			replace("client.keybinding.v1.KeyBindingHelper", "client.keymapping.v1.KeyMappingHelper")
			replace("KeyBindingHelper.registerKeyBinding(", "KeyMappingHelper.registerKeyMapping(")
			replace(".displayClientMessage(", ".sendSystemMessage(")
		}
		// 26.2: the old Gui (HUD) is now Hud; Gui manages screens.
		string(current.parsed >= "26.2") {
			replace("import net.minecraft.client.gui.Gui;", "import net.minecraft.client.gui.Hud;")
			replace("@Mixin(Gui.class)", "@Mixin(Hud.class)")
		}
		string(current.parsed >= "26.4") {
			replace("net.minecraft.client.renderer.RenderPipelines", "net.minecraft.client.gui.GuiPipeline")
			replace("RenderPipelines.GUI_TEXTURED", "GuiPipeline.TEXTURED")
		}
		string(current.parsed < "1.21.9") {
			replace("getWindow().handle()", "getWindow().getWindow()")
		}
	}
}
