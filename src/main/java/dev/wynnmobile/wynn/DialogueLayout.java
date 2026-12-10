package dev.wynnmobile.wynn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * Where the dialogue box and its choices are on screen. Wynncraft draws them as action bar text in
 * custom fonts, positioned with spacing characters, so the only reliable way to find them is to lay
 * the text out exactly as the game does (Gui.renderOverlayMessage: centred, 68 above the bottom,
 * drawn at y -4) and look at the glyphs. Since 1.21.6 Font.prepareText gives every glyph's box and
 * style; on 1.21.4-1.21.5 we fall back to a band above the hotbar and choices are not tappable.
 */
public final class DialogueLayout {
	/** A box in GUI pixels. */
	public record Rect(float x0, float y0, float x1, float y1) {
		public boolean contains(float x, float y) {
			return x >= x0 && x < x1 && y >= y0 && y < y1;
		}

		public Rect union(Rect o) {
			return new Rect(Math.min(x0, o.x0), Math.min(y0, o.y0), Math.max(x1, o.x1), Math.max(y1, o.y1));
		}

		public Rect grow(float d) {
			return new Rect(x0 - d, y0 - d, x1 + d, y1 + d);
		}

		/** Overlapping, or within gap pixels of each other side by side on the same line. */
		boolean near(Rect o, float gap) {
			boolean vert = y0 < o.y1 && o.y0 < y1;
			return vert && x0 - gap < o.x1 && o.x0 - gap < x1;
		}

		public float width() { return x1 - x0; }
		public float height() { return y1 - y0; }
	}

	private static Component laidOut;
	private static float laidW = -1, laidH = -1;
	private static Rect box;
	private static final List<Rect> choices = new ArrayList<>();
	private static int lastLoggedChoices = -1;

	private DialogueLayout() {}

	/** The dialogue box, or null when no dialogue shows. */
	public static Rect box() {
		update();
		return box;
	}

	/** Choice boxes in order (choice 1 first). Empty when there are no choices or they can't be located. */
	public static List<Rect> choices() {
		update();
		return choices;
	}

	private static void update() {
		Minecraft mc = Minecraft.getInstance();
		Component msg = Dialogue.message();
		float w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		if (msg == laidOut && w == laidW && h == laidH) return;
		laidOut = msg;
		laidW = w;
		laidH = h;
		box = null;
		choices.clear();
		if (msg == null) return;
		Font font = mc.font;
		float ox = (int) w / 2 - font.width(msg) / 2, oy = h - 68 - 4;
		List<Rect> dialogue = new ArrayList<>(), choiceGlyphs = new ArrayList<>();
		collect(font, msg, ox, oy, dialogue, choiceGlyphs);
		if (dialogue.isEmpty()) {
			// No glyph boxes found: the band above the hotbar, where Wynncraft draws its box.
			float bw = Math.min(w * 0.6f, 360);
			box = new Rect(w / 2 - bw / 2, h * 0.45f, w / 2 + bw / 2, h - 26);
			return;
		}
		Rect b = dialogue.get(0);
		for (Rect r : dialogue) b = b.union(r);
		box = b;
		choices.addAll(cluster(choiceGlyphs));
		if (Dialogue.hasChoices() && choices.size() != lastLoggedChoices) {
			// Choice layouts are found from glyphs; log what was found so a wrong count can be reported.
			lastLoggedChoices = choices.size();
			dev.wynnmobile.WynnMobile.LOGGER.info("Dialogue choices found: {} in box {}", choices.size(), box);
		}
	}

	private static void collect(Font font, Component msg, float ox, float oy, List<Rect> dialogue, List<Rect> choiceGlyphs) {
		//? if >=1.21.11 {
		Font.PreparedText text = font.prepareText(msg.getVisualOrderText(), ox, oy, -1, false, false, 0);
		text.visit(new Font.GlyphVisitor() {
			@Override
			public void acceptGlyph(net.minecraft.client.gui.font.TextRenderable.Styled g) {
				add(g.style(), new Rect(g.left(), g.top(), g.right(), g.bottom()), dialogue, choiceGlyphs);
			}
		});
		//?} else if >=1.21.9 {
		/*Font.PreparedText text = font.prepareText(msg.getVisualOrderText(), ox, oy, -1, false, 0);
		text.visit(new Font.GlyphVisitor() {
			@Override
			public void acceptGlyph(net.minecraft.client.gui.font.TextRenderable g) {
				add(styleOf(g), new Rect(g.left(), g.top(), g.right(), g.bottom()), dialogue, choiceGlyphs);
			}

			@Override
			public void acceptEffect(net.minecraft.client.gui.font.TextRenderable e) {}
		});
		*///?} else if >=1.21.6 {
		/*Font.PreparedText text = font.prepareText(msg.getVisualOrderText(), ox, oy, -1, false, 0);
		text.visit(new Font.GlyphVisitor() {
			@Override
			public void acceptGlyph(net.minecraft.client.gui.font.glyphs.BakedGlyph.GlyphInstance g) {
				add(g.style(), new Rect(g.left(), g.top(), g.right(), g.bottom()), dialogue, choiceGlyphs);
			}

			@Override
			public void acceptEffect(net.minecraft.client.gui.font.glyphs.BakedGlyph glyph, net.minecraft.client.gui.font.glyphs.BakedGlyph.Effect e) {}
		});
		*///?} else {
		/*collectByDrawing(font, msg, ox, oy, dialogue, choiceGlyphs);
		*///?}
	}

	//? if <1.21.6 {
	/*/^*
	 * 1.21.4-1.21.5 have no text layout API: the font lays glyphs out only while drawing them. So
	 * draw the text into a recorder instead of the screen, with each character's colour replaced by
	 * a code for what it is (dialogue, choice, other). Every glyph arrives as one quad of 4 vertices
	 * with its colour, so its box and kind come straight from the vertices.
	 ^/
	private static final int OTHER = 0x000001, DIALOGUE = 0x000002, CHOICE = 0x000003;

	private static void collectByDrawing(Font font, Component msg, float ox, float oy, List<Rect> dialogue, List<Rect> choiceGlyphs) {
		net.minecraft.util.FormattedCharSequence source = msg.getVisualOrderText();
		net.minecraft.util.FormattedCharSequence coded = sink -> source.accept((index, style, cp) -> {
			String path = Dialogue.fontPath(style);
			int code = Dialogue.isChoiceFont(path) ? CHOICE : Dialogue.isDialogueFont(path) ? DIALOGUE : OTHER;
			return sink.accept(index, style.withColor(code).withObfuscated(false), cp);
		});
		QuadRecorder rec = new QuadRecorder();
		font.drawInBatch(coded, ox, oy, 0xFF000000 | OTHER, false, new org.joml.Matrix4f(), type -> rec,
			Font.DisplayMode.NORMAL, 0, 0xF000F0);
		for (float[] q : rec.quads) {
			int code = (int) q[4];
			Rect r = new Rect(q[0], q[1], q[2], q[3]);
			if (r.width() <= 0 || r.height() <= 0 || code == OTHER) continue;
			dialogue.add(r);
			if (code == CHOICE) choiceGlyphs.add(r);
		}
	}

	/^* Collects the box and colour code of every quad drawn into it. ^/
	private static final class QuadRecorder implements com.mojang.blaze3d.vertex.VertexConsumer {
		final List<float[]> quads = new ArrayList<>();
		private float minX, minY, maxX, maxY;
		private int vertices, code;

		@Override
		public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) {
			if (vertices % 4 == 0) {
				minX = maxX = x;
				minY = maxY = y;
			} else {
				minX = Math.min(minX, x);
				maxX = Math.max(maxX, x);
				minY = Math.min(minY, y);
				maxY = Math.max(maxY, y);
			}
			if (++vertices % 4 == 0) quads.add(new float[] {minX, minY, maxX, maxY, code});
			return this;
		}

		@Override
		public com.mojang.blaze3d.vertex.VertexConsumer setColor(int r, int g, int b, int a) {
			code = (r << 16) | (g << 8) | b;
			if (vertices % 4 == 0 && !quads.isEmpty()) quads.get(quads.size() - 1)[4] = code; // colour set after the 4th vertex
			return this;
		}

		@Override public com.mojang.blaze3d.vertex.VertexConsumer setUv(float u, float v) { return this; }
		@Override public com.mojang.blaze3d.vertex.VertexConsumer setUv1(int u, int v) { return this; }
		@Override public com.mojang.blaze3d.vertex.VertexConsumer setUv2(int u, int v) { return this; }
		@Override public com.mojang.blaze3d.vertex.VertexConsumer setNormal(float x, float y, float z) { return this; }
	}
	*///?}

	private static void add(Style style, Rect r, List<Rect> dialogue, List<Rect> choiceGlyphs) {
		String path = Dialogue.fontPath(style);
		if (!Dialogue.isDialogueFont(path) || r.width() <= 0 || r.height() <= 0) return;
		dialogue.add(r);
		if (Dialogue.isChoiceFont(path)) choiceGlyphs.add(r);
	}

	/**
	 * On 1.21.9-1.21.10 the glyph record is not public; its style is its only Style component,
	 * found by type so it works under any mappings.
	 */
	static Style styleOf(Object glyph) {
		try {
			for (var c : glyph.getClass().getRecordComponents()) {
				if (c.getType() == Style.class) {
					var m = c.getAccessor();
					m.setAccessible(true);
					return (Style) m.invoke(glyph);
				}
			}
		} catch (ReflectiveOperationException | RuntimeException ignored) {
		}
		return null;
	}

	/**
	 * Groups choice glyphs into one box per option: glyphs that overlap or sit close together on
	 * the same line form one option (its background and its words). Options are numbered top to
	 * bottom, then left to right, the order Wynncraft numbers them.
	 */
	static List<Rect> cluster(List<Rect> glyphs) {
		List<Rect> groups = new ArrayList<>();
		for (Rect g : glyphs) {
			Rect merged = g;
			boolean again = true;
			while (again) {
				again = false;
				for (int i = 0; i < groups.size(); i++) {
					if (groups.get(i).near(merged, 6)) {
						merged = merged.union(groups.remove(i));
						again = true;
						break;
					}
				}
			}
			groups.add(merged);
		}
		groups.removeIf(r -> r.width() < 4 || r.height() < 4);
		groups.sort(Comparator.comparingDouble((Rect r) -> Math.round(r.y0() / 4f)).thenComparingDouble(Rect::x0));
		while (groups.size() > 9) groups.remove(groups.size() - 1);
		return groups;
	}

	/** The choice under a point (0-based), or -1. */
	public static int choiceAt(float x, float y) {
		List<Rect> cs = choices();
		for (int i = 0; i < cs.size(); i++) {
			if (cs.get(i).grow(2).contains(x, y)) return i;
		}
		return -1;
	}
}
