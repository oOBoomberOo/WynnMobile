package dev.wynnmobile.gui.wynntils;

import dev.wynnmobile.control.Draw;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The menu a hold opens: a small card beside the finger listing what else can be done with the
 * thing under it. Tap an entry to do it; tap anywhere else to close it.
 */
public final class ActionSheet {
	public record Item(String label, Runnable run) {}

	private static final int ROW = 20, PAD = 6;

	public final List<Item> items;
	private final String title;
	private final long openedAt = System.currentTimeMillis();
	private int x, y, w, h, titleH;
	private int pressed = -1;

	public ActionSheet(String title, List<Item> items) {
		this.title = title;
		this.items = items;
	}

	/** Places the card beside the anchor point, on whichever side has room. */
	public void place(double ax, double ay, int screenW, int screenH) {
		Font font = Minecraft.getInstance().font;
		int tw = title == null ? 0 : Math.min(160, font.width(title));
		w = tw + PAD * 2;
		for (Item it : items) w = Math.max(w, font.width(it.label()) + PAD * 2 + 8);
		w = Math.min(w, screenW - 8);
		titleH = title == null ? 0 : 14;
		h = titleH + items.size() * ROW + 2;
		int gap = 18; // clear of the finger
		x = (int) (ax + gap + w <= screenW - 4 ? ax + gap : ax - gap - w);
		x = Math.max(4, Math.min(screenW - w - 4, x));
		y = (int) Math.max(4, Math.min(screenH - h - 4, ay - h / 2.0));
	}

	public boolean contains(double px, double py) {
		return px >= x && px < x + w && py >= y && py < y + h;
	}

	public int itemAt(double px, double py) {
		if (!contains(px, py)) return -1;
		int i = (int) ((py - y - titleH - 1) / ROW);
		return py < y + titleH + 1 || i < 0 || i >= items.size() ? -1 : i;
	}

	public void setPressed(int i) {
		pressed = i;
	}

	public void render(GuiGraphics g) {
		Font font = Minecraft.getInstance().font;
		float t = Math.min(1f, (System.currentTimeMillis() - openedAt) / 110f);
		float ease = 1 - (1 - t) * (1 - t);
		Draw.push(g);
		Draw.translate(g, x + w / 2f, y + h / 2f);
		Draw.scale(g, 0.92f + 0.08f * ease);
		Draw.translate(g, -(x + w / 2f), -(y + h / 2f));
		int a = Math.round(0xF0 * ease);
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, (Math.round(0x60 * ease) << 24));
		g.fill(x, y, x + w, y + h, (a << 24) | 0x181C24);
		g.fill(x, y, x + w, y + 1, Draw.alpha(0x6FA8FF, ease));
		if (title != null) {
			String s = font.plainSubstrByWidth(title, w - PAD * 2);
			g.drawString(font, s, x + PAD, y + 4, Draw.alpha(0x9AA4B5, ease), false);
		}
		for (int i = 0; i < items.size(); i++) {
			int ry = y + titleH + 1 + i * ROW;
			if (i > 0 || title != null) g.fill(x + PAD, ry, x + w - PAD, ry + 1, Draw.alpha(0x2A3140, ease));
			if (i == pressed) g.fill(x, ry + 1, x + w, ry + ROW, Draw.alpha(0x2C3E5E, ease));
			String s = font.plainSubstrByWidth(items.get(i).label(), w - PAD * 2);
			g.drawString(font, s, x + PAD, ry + (ROW - 8) / 2 + 1, Draw.alpha(0xE6EBF2, ease), true);
		}
		Draw.pop(g);
	}
}
