package dev.wynnmobile.control;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Shape drawing helpers on top of tinted white textures. */
public final class Draw {
	public static final Identifier DISC = tex("disc"), RING = tex("ring"), ARROW = tex("arrow"), ROUNDED = tex("rounded");

	private Draw() {}

	private static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath("wynnmobile", "textures/gui/" + name + ".png");
	}

	public static void shape(GuiGraphics g, Identifier tex, float cx, float cy, float r, int argb) {
		int size = Math.max(2, Math.round(r * 2));
		int texSize = tex == ARROW ? 64 : 128;
		g.blit(RenderPipelines.GUI_TEXTURED, tex, Math.round(cx - size / 2f), Math.round(cy - size / 2f), 0, 0, size, size, texSize, texSize, texSize, texSize, argb);
	}

	public static void disc(GuiGraphics g, float cx, float cy, float r, int argb) { shape(g, DISC, cx, cy, r, argb); }

	public static void ring(GuiGraphics g, float cx, float cy, float r, int argb) { shape(g, RING, cx, cy, r, argb); }

	/** Arrow pointing along the given angle (radians, 0 = up, clockwise). */
	public static void arrow(GuiGraphics g, float cx, float cy, float r, float angle, int argb) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().rotate(angle);
		shape(g, ARROW, 0, 0, r, argb);
		g.pose().popMatrix();
	}

	public static void label(GuiGraphics g, String text, float cx, float cy, int argb) {
		var font = Minecraft.getInstance().font;
		g.drawString(font, text, Math.round(cx - font.width(text) / 2f), Math.round(cy - 4), argb, true);
	}

	public static void smallLabel(GuiGraphics g, String text, float cx, float cy, int argb) {
		var font = Minecraft.getInstance().font;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(0.6f, 0.6f);
		g.drawString(font, text, -font.width(text) / 2, -4, argb, true);
		g.pose().popMatrix();
	}

	public static int alpha(int rgb, float a) {
		int ai = Math.max(0, Math.min(255, Math.round(a * 255)));
		return (ai << 24) | (rgb & 0xFFFFFF);
	}
}
