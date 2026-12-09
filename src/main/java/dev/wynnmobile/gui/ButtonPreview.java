package dev.wynnmobile.gui;

import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.Draw;
import net.minecraft.client.gui.GuiGraphics;

/** A live sample of the HUD buttons at the current size and opacity, over a game-like backdrop. */
final class ButtonPreview extends Rows.Row {
	@Override
	int height(int width) {
		return 112;
	}

	@Override
	void render(GuiGraphics g, Rows.Ctx c) {
		WMConfig cfg = WMConfig.get();
		g.fillGradient(x, y, x + w, y + h / 2, 0xFF4F7FC0, 0xFF9CC3EA);
		g.fill(x, y + h / 2, x + w, y + h, 0xFF4C7A3A);
		for (int i = 0; i < 5; i++) {
			int hx = x + 20 + i * (w / 5);
			g.fill(hx, y + h / 2 - 7, hx + 22, y + h / 2, 0xFF3D6331);
		}
		float s = cfg.scale, op = cfg.opacity;
		// Same proportions as the real HUD on a screen as tall as this card.
		float u = h / 9f * s;
		// joystick
		float jx = x + 2.2f * u, jy = y + h - 1.9f * u;
		Draw.disc(g, jx, jy, 1.35f * u, Draw.alpha(0x1E2230, op * 0.3f));
		Draw.ring(g, jx, jy, 1.35f * u, Draw.alpha(0xFFFFFF, op * 0.5f));
		Draw.disc(g, jx, jy, 0.57f * u, Draw.alpha(0xDDE3F0, Math.min(1, op * 0.5f + 0.2f)));
		// attack and spells
		float ax = x + w - 2.0f * u, ay = y + h - 2.0f * u;
		button(g, ax, ay, 1.25f * u, 0x5A2A2A, 0xFF8A80, "Attack", op);
		for (int i = 0; i < 4; i++) {
			// same arc as the real HUD defaults
			double a = Math.toRadians(196 - i * 32);
			float r = 2.75f * u;
			button(g, ax + (float) Math.cos(a) * r, ay - (float) Math.sin(a) * r, 0.72f * u, 0x23324F, 0x8AB4FF, String.valueOf(i + 1), op);
		}
		String label = "Preview: " + Math.round(s * 100) + "% size, " + Math.round(op * 100) + "% opacity";
		g.fill(x, y, x + c.font().width(label) + 10, y + 13, 0x90000000);
		g.drawString(c.font(), label, x + 5, y + 3, Theme.TEXT, false);
	}

	private static void button(GuiGraphics g, float cx, float cy, float r, int color, int accent, String text, float op) {
		Draw.disc(g, cx, cy, r, Draw.alpha(color, op * 0.85f));
		Draw.ring(g, cx, cy, r, Draw.alpha(accent, op));
		Draw.label(g, text, cx, cy, Draw.alpha(0xFFFFFF, Math.min(1f, op + 0.3f)));
	}
}
