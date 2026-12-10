package dev.wynnmobile;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Game state that moved between Minecraft versions, behind one name. */
public final class MC {
	private MC() {}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	/** The open screen (menu), or null in game. */
	public static Screen screen() {
		//? if >=26.2 {
		/*return mc().gui.screen();
		*///?} else {
		return mc().screen;
		//?}
	}

	public static void setScreen(Screen screen) {
		//? if >=26.2 {
		/*mc().gui.setScreen(screen);
		*///?} else {
		mc().setScreen(screen);
		//?}
	}

	/** A loading overlay is showing. */
	public static boolean overlayOpen() {
		//? if >=26.2 {
		/*return mc().gui.overlay() != null;
		*///?} else {
		return mc().getOverlay() != null;
		//?}
	}

	/** The HUD is hidden (F1). */
	public static boolean hudHidden() {
		//? if >=26.2 {
		/*return mc().gui.hud.isHidden();
		*///?} else {
		return mc().options.hideGui;
		//?}
	}

	public static Camera camera() {
		//? if >=26.2 {
		/*return mc().gameRenderer.mainCamera();
		*///?} else {
		return mc().gameRenderer.getMainCamera();
		//?}
	}
}
