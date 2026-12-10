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

	/** A 1-pixel rectangle outline (GuiGraphics' own outline method changes name between versions). */
	public static void outline(GuiGraphics g, int x, int y, int w, int h, int argb) {
		g.fill(x, y, x + w, y + 1, argb);
		g.fill(x, y + h - 1, x + w, y + h, argb);
		g.fill(x, y + 1, x + 1, y + h - 1, argb);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
	}

	public static void disc(GuiGraphics g, float cx, float cy, float r, int argb) { shape(g, DISC, cx, cy, r, argb); }

	public static void ring(GuiGraphics g, float cx, float cy, float r, int argb) { shape(g, RING, cx, cy, r, argb); }

	/** Arrow pointing along the given angle (radians, 0 = up, clockwise). */
	public static void arrow(GuiGraphics g, float cx, float cy, float r, float angle, int argb) {
		push(g);
		translate(g, cx, cy);
		rotate(g, angle);
		shape(g, ARROW, 0, 0, r, argb);
		pop(g);
	}

	public static void label(GuiGraphics g, String text, float cx, float cy, int argb) {
		var font = Minecraft.getInstance().font;
		g.drawString(font, text, Math.round(cx - font.width(text) / 2f), Math.round(cy - 4), argb, true);
	}

	public static void smallLabel(GuiGraphics g, String text, float cx, float cy, int argb) {
		var font = Minecraft.getInstance().font;
		push(g);
		translate(g, cx, cy);
		scale(g, 0.6f);
		g.drawString(font, text, -font.width(text) / 2, -4, argb, true);
		pop(g);
	}

	// GUI transforms: a 2D matrix stack since 1.21.6, a 3D PoseStack before.
	//? if >=1.21.6 {
	public static void push(GuiGraphics g) { g.pose().pushMatrix(); }
	public static void pop(GuiGraphics g) { g.pose().popMatrix(); }
	public static void translate(GuiGraphics g, float x, float y) { g.pose().translate(x, y); }
	public static void scale(GuiGraphics g, float s) { g.pose().scale(s, s); }
	public static void rotate(GuiGraphics g, float radians) { g.pose().rotate(radians); }
	//?} else {
	/*public static void push(GuiGraphics g) { g.pose().pushPose(); }
	public static void pop(GuiGraphics g) { g.pose().popPose(); }
	public static void translate(GuiGraphics g, float x, float y) { g.pose().translate(x, y, 0); }
	public static void scale(GuiGraphics g, float s) { g.pose().scale(s, s, 1); }
	public static void rotate(GuiGraphics g, float radians) { g.pose().mulPose(com.mojang.math.Axis.ZP.rotation(radians)); }
	public static void translate3(GuiGraphics g, float z) { g.pose().translate(0, 0, z); }
	*///?}

	public static int alpha(int rgb, float a) {
		int ai = Math.max(0, Math.min(255, Math.round(a * 255)));
		return (ai << 24) | (rgb & 0xFFFFFF);
	}
}
