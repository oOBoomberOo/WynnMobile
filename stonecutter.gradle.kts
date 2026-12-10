plugins {
	id("dev.kikugie.stonecutter")
}

stonecutter active "1.21.11"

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
