package dev.wynnmobile.gui;

import dev.wynnmobile.control.Draw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Colours and small drawing helpers shared by the settings screens. */
final class Theme {
	static final int TEXT = 0xFFF2F4F8, SUBTLE = 0xFFB4BCCB, FAINT = 0xFF7D8696;
	static final int ACCENT = 0xFF6FA8FF, ACCENT_DIM = 0xFF2F4F80;
	static final int HEADER = 0xF0141820, SIDEBAR = 0xC0121620, LINE = 0x30FFFFFF;
	static final int CARD = 0x66222834, CARD_HOVER = 0x80293040;
	static final int TAB_SELECTED = 0x40FFFFFF, TAB_HOVER = 0x18FFFFFF;
	static final int CONTROL = 0xFF2A303C, CONTROL_HOVER = 0xFF343B4A;

	static final int ICON_CAMERA = 0, ICON_CONTROLS = 1, ICON_COMBAT = 2, ICON_AIM = 3, ICON_BUTTONS = 4, ICON_FAIR = 5;

	private Theme() {}

	static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	static void button(GuiGraphics g, Font font, int x, int y, int w, int h, String text, boolean primary, boolean enabled, int mx, int my) {
		boolean hover = enabled && inside(mx, my, x, y, w, h);
		int bg = !enabled ? 0xFF22262E : primary ? (hover ? 0xFF86B6FF : ACCENT) : hover ? CONTROL_HOVER : CONTROL;
		g.fill(x, y, x + w, y + h, bg);
		int fg = !enabled ? FAINT : primary ? 0xFF0B1220 : TEXT;
		g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, fg, false);
	}

	/** Tiny 12x12 icons built from rectangles, centred on (cx, cy). */
	static void icon(GuiGraphics g, int which, int cx, int cy, int c) {
		int x = cx - 6, y = cy - 6;
		switch (which) {
			case ICON_CAMERA -> {
				g.fill(x, y + 3, x + 9, y + 11, c);
				g.fill(x + 9, y + 5, x + 12, y + 9, c);
				g.fill(x + 3, y + 1, x + 6, y + 3, c);
			}
			case ICON_CONTROLS -> {
				Draw.ring(g, cx, cy, 6, c);
				Draw.disc(g, cx + 1, cy - 1, 2.5f, c);
			}
			case ICON_COMBAT -> {
				for (int i = 0; i < 9; i++) g.fill(x + 2 + i, y + 9 - i, x + 4 + i, y + 11 - i, c);
				g.fill(x + 1, y + 7, x + 6, y + 9, c);
			}
			case ICON_AIM -> {
				Draw.ring(g, cx, cy, 6, c);
				g.fill(cx - 1, y, cx + 1, y + 4, c);
				g.fill(cx - 1, y + 8, cx + 1, y + 12, c);
				g.fill(x, cy - 1, x + 4, cy + 1, c);
				g.fill(x + 8, cy - 1, x + 12, cy + 1, c);
			}
			case ICON_BUTTONS -> {
				Draw.disc(g, cx - 3, cy + 2, 3.5f, c);
				Draw.disc(g, cx + 3, cy - 3, 2.5f, c);
				Draw.disc(g, cx + 4, cy + 3, 2f, c);
			}
			case ICON_FAIR -> {
				g.fill(x + 2, y, x + 10, y + 7, c);
				g.fill(x + 3, y + 7, x + 9, y + 9, c);
				g.fill(x + 5, y + 9, x + 7, y + 12, c);
			}
			default -> {}
		}
	}

	static int mix(int a, int b, float t) {
		int r = 0;
		for (int s = 0; s < 32; s += 8) {
			int ca = (a >>> s) & 0xFF, cb = (b >>> s) & 0xFF;
			r |= Math.round(ca + (cb - ca) * t) << s;
		}
		return r;
	}
}
