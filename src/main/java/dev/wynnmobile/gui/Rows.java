package dev.wynnmobile.gui;

import dev.wynnmobile.control.Draw;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** The rows that make up a settings page. */
final class Rows {
	private Rows() {}

	/** Per-frame render context. */
	record Ctx(Font font, int mx, int my, int clipTop, int clipBottom) {
		boolean hover(int x, int y, int w, int h) {
			return my >= clipTop && my < clipBottom && Theme.inside(mx, my, x, y, w, h);
		}
	}

	abstract static class Row {
		int x, y, w, h;
		BooleanSupplier enabled = () -> true;

		abstract int height(int width);

		abstract void render(GuiGraphics g, Ctx c);

		void click(double mx, double my) {}

		void place(int x, int y, int w, int h) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
		}

		boolean contains(double mx, double my) {
			return Theme.inside(mx, my, x, y, w, h);
		}

		boolean isEnabled() {
			return enabled.getAsBoolean();
		}

		@SuppressWarnings("unchecked")
		<T extends Row> T enabledWhen(BooleanSupplier s) {
			enabled = s;
			return (T) this;
		}
	}

	static Font font() {
		return Minecraft.getInstance().font;
	}

	// ---------------------------------------------------------------- simple rows

	static final class Header extends Row {
		final String text;

		Header(String text) { this.text = text; }

		@Override int height(int width) { return 16; }

		@Override
		void render(GuiGraphics g, Ctx c) {
			g.drawString(c.font(), text.toUpperCase(), x + 2, y + 6, Theme.ACCENT, false);
			g.fill(x + 6 + c.font().width(text.toUpperCase()), y + 10, x + w, y + 11, Theme.LINE);
		}
	}

	static final class Text extends Row {
		final String text;
		final int color;
		private List<FormattedCharSequence> lines;
		private int linesFor = -1;

		Text(String text, int color) {
			this.text = text;
			this.color = color;
		}

		private List<FormattedCharSequence> lines(int width) {
			if (linesFor != width) {
				lines = font().split(Component.literal(text), width - 8);
				linesFor = width;
			}
			return lines;
		}

		@Override int height(int width) { return lines(width).size() * 10 + 2; }

		@Override
		void render(GuiGraphics g, Ctx c) {
			int ly = y + 1;
			for (FormattedCharSequence l : lines(w)) {
				g.drawString(c.font(), l, x + 4, ly, color, false);
				ly += 10;
			}
		}
	}

	// ---------------------------------------------------------------- option rows

	/** A card with a title, optional description on the left and a control on the right. */
	abstract static class Option extends Row {
		final String label, desc;
		private List<FormattedCharSequence> descLines;
		private int descFor = -1;

		Option(String label, String desc) {
			this.label = label;
			this.desc = desc;
		}

		abstract int controlWidth(int width);

		String value() { return null; }

		int textWidth(int width) { return width - controlWidth(width) - 26; }

		List<FormattedCharSequence> desc(int width) {
			if (desc == null) return List.of();
			if (descFor != width) {
				descLines = font().split(Component.literal(desc), Math.max(60, textWidth(width)));
				descFor = width;
			}
			return descLines;
		}

		@Override
		int height(int width) {
			return Math.max(30, 18 + desc(width).size() * 9 + 5);
		}

		@Override
		void render(GuiGraphics g, Ctx c) {
			boolean on = isEnabled();
			g.fill(x, y, x + w, y + h, c.hover(x, y, w, h) && on ? Theme.CARD_HOVER : Theme.CARD);
			int tx = x + 8;
			g.drawString(c.font(), label, tx, y + 7, on ? Theme.TEXT : Theme.FAINT, false);
			String v = value();
			if (v != null) g.drawString(c.font(), v, tx + c.font().width(label) + 8, y + 7, on ? Theme.ACCENT : Theme.FAINT, false);
			int dy = y + 19;
			for (FormattedCharSequence l : desc(w)) {
				drawSmall(g, c.font(), l, tx, dy, on ? Theme.FAINT : 0xFF555C68);
				dy += 9;
			}
			renderControl(g, c, x + w - controlWidth(w) - 8, y, controlWidth(w), h, on);
		}

		abstract void renderControl(GuiGraphics g, Ctx c, int cx, int cy, int cw, int ch, boolean on);

		int controlX() { return x + w - controlWidth(w) - 8; }
	}

	/** Descriptions use a slightly smaller font so cards stay compact. */
	static void drawSmall(GuiGraphics g, Font font, FormattedCharSequence s, int x, int y, int color) {
		dev.wynnmobile.control.Draw.push(g);
		dev.wynnmobile.control.Draw.translate(g, x, y);
		dev.wynnmobile.control.Draw.scale(g, 0.85f);
		g.drawString(font, s, 0, 0, color, false);
		dev.wynnmobile.control.Draw.pop(g);
	}

	static final class Toggle extends Option {
		final BooleanSupplier get;
		final Consumer<Boolean> set;

		Toggle(String label, String desc, BooleanSupplier get, Consumer<Boolean> set) {
			super(label, desc);
			this.get = get;
			this.set = set;
		}

		@Override int controlWidth(int width) { return 34; }

		@Override
		int textWidth(int width) {
			return width - 34 - 26;
		}

		@Override
		void renderControl(GuiGraphics g, Ctx c, int cx, int cy, int cw, int ch, boolean on) {
			boolean v = get.getAsBoolean();
			int ty = cy + ch / 2 - 7;
			int track = !on ? 0xFF2A2E36 : v ? Theme.ACCENT : 0xFF3A4150;
			Draw.disc(g, cx + 7, ty + 7, 7, track);
			Draw.disc(g, cx + cw - 7, ty + 7, 7, track);
			g.fill(cx + 7, ty, cx + cw - 7, ty + 14, track);
			float kx = v ? cx + cw - 7 : cx + 7;
			Draw.disc(g, kx, ty + 7, 5.5f, on ? 0xFFFFFFFF : 0xFF808080);
		}

		@Override
		void click(double mx, double my) {
			if (isEnabled()) set.accept(!get.getAsBoolean());
		}
	}

	/** Segmented control: one chip per option. */
	static final class Choice extends Option {
		final String[] options;
		final IntSupplier get;
		final IntConsumer set;

		Choice(String label, String desc, String[] options, IntSupplier get, IntConsumer set) {
			super(label, desc);
			this.options = options;
			this.get = get;
			this.set = set;
		}

		private int chipW() {
			int m = 0;
			for (String o : options) m = Math.max(m, font().width(o));
			return m + 12;
		}

		@Override int controlWidth(int width) { return chipW() * options.length; }

		@Override
		void renderControl(GuiGraphics g, Ctx c, int cx, int cy, int cw, int ch, boolean on) {
			int sel = get.getAsInt(), cwid = chipW(), y0 = cy + ch / 2 - 9;
			g.fill(cx - 1, y0 - 1, cx + cw + 1, y0 + 19, 0xFF1A1E26);
			for (int i = 0; i < options.length; i++) {
				int x0 = cx + i * cwid;
				boolean s = i == sel;
				boolean hov = on && c.hover(x0, y0, cwid, 18);
				int bg = s ? (on ? Theme.ACCENT : Theme.ACCENT_DIM) : hov ? Theme.CONTROL_HOVER : Theme.CONTROL;
				g.fill(x0 + (i > 0 ? 1 : 0), y0, x0 + cwid, y0 + 18, bg);
				int fg = s ? 0xFF0B1220 : on ? Theme.SUBTLE : Theme.FAINT;
				g.drawString(c.font(), options[i], x0 + (cwid - c.font().width(options[i])) / 2, y0 + 5, fg, false);
			}
		}

		@Override
		void click(double mx, double my) {
			if (!isEnabled()) return;
			int i = (int) ((mx - controlX()) / chipW());
			if (mx >= controlX() && i >= 0 && i < options.length) set.accept(i);
		}
	}

	/** A track with a draggable knob plus - and + for exact steps. */
	static final class Slider extends Option {
		final float min, max, step;
		final Supplier<Float> get;
		final Consumer<Float> set;
		final Function<Float, String> fmt;

		Slider(String label, String desc, float min, float max, float step, Supplier<Float> get, Consumer<Float> set, Function<Float, String> fmt) {
			super(label, desc);
			this.min = min;
			this.max = max;
			this.step = step;
			this.get = get;
			this.set = set;
			this.fmt = fmt;
		}

		@Override int controlWidth(int width) { return Math.max(110, Math.min(170, width / 3)); }

		@Override String value() { return fmt.apply(get.get()); }

		private int trackX0() { return controlX() + 22; }

		private int trackX1() { return controlX() + controlWidth(w) - 22; }

		boolean onTrack(double mx, double my) {
			return mx >= trackX0() - 4 && mx <= trackX1() + 4;
		}

		void dragTo(double mx) {
			float t = (float) ((mx - trackX0()) / (trackX1() - trackX0()));
			setValue(min + Math.max(0, Math.min(1, t)) * (max - min));
		}

		private void setValue(float v) {
			v = Math.round((v - min) / step) * step + min;
			v = Math.max(min, Math.min(max, v));
			set.accept(v);
		}

		@Override
		void renderControl(GuiGraphics g, Ctx c, int cx, int cy, int cw, int ch, boolean on) {
			int mid = cy + ch / 2;
			stepButton(g, c, cx, mid - 9, "-", on);
			stepButton(g, c, cx + cw - 18, mid - 9, "+", on);
			int t0 = trackX0(), t1 = trackX1();
			float t = (get.get() - min) / (max - min);
			int kx = Math.round(t0 + (t1 - t0) * Math.max(0, Math.min(1, t)));
			g.fill(t0, mid - 1, t1, mid + 2, 0xFF3A4150);
			g.fill(t0, mid - 1, kx, mid + 2, on ? Theme.ACCENT : Theme.ACCENT_DIM);
			Draw.disc(g, kx, mid + 0.5f, 6, on ? 0xFFFFFFFF : 0xFF808080);
		}

		private void stepButton(GuiGraphics g, Ctx c, int bx, int by, String s, boolean on) {
			boolean hov = on && c.hover(bx, by, 18, 18);
			g.fill(bx, by, bx + 18, by + 18, hov ? Theme.CONTROL_HOVER : Theme.CONTROL);
			g.drawString(c.font(), s, bx + 9 - c.font().width(s) / 2, by + 5, on ? Theme.TEXT : Theme.FAINT, false);
		}

		@Override
		void click(double mx, double my) {
			if (!isEnabled()) return;
			int cx = controlX(), cw = controlWidth(w);
			if (mx >= cx && mx < cx + 20) setValue(get.get() - step);
			else if (mx >= cx + cw - 20 && mx < cx + cw) setValue(get.get() + step);
		}
	}

	static final class Action extends Option {
		final String button;
		final Runnable run;

		Action(String label, String desc, String button, Runnable run) {
			super(label, desc);
			this.button = button;
			this.run = run;
		}

		@Override int controlWidth(int width) { return font().width(button) + 20; }

		@Override
		void renderControl(GuiGraphics g, Ctx c, int cx, int cy, int cw, int ch, boolean on) {
			Theme.button(g, c.font(), cx, cy + ch / 2 - 9, cw, 18, button, false, on, c.mx(), c.my());
		}

		@Override
		void click(double mx, double my) {
			if (isEnabled() && mx >= controlX()) run.run();
		}
	}
}
