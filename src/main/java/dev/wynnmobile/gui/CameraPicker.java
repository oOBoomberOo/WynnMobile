package dev.wynnmobile.gui;

import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.Draw;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Two cards, First person and Action camera, each with a small animated preview that acts out
 * how you move, look, aim and tap in that mode, and a short list of the differences.
 */
final class CameraPicker extends Rows.Row {
	private static final String[][] POINTS = {
		{
			"Move: joystick, you walk where you look",
			"Look: drag the right side (or gyro)",
			"Attack: tap it; drag on it to aim",
			"Tap the world: turn toward that spot",
			"Best for: precise aim, parkour",
		},
		{
			"Move: joystick, you face where you run",
			"Aim: drag from Attack toward a direction",
			"Tap the world: face that spot",
			"Drag empty space: swing the camera",
			"Best for: fights, relaxed play",
		},
	};
	private static final String[][] CAPTIONS = {
		{"Joystick: walk forward", "Drag right side: look", "Tap Attack: hit what you aim at"},
		{"Joystick: run, you face that way", "Drag from Attack: aim", "Tap a spot: face it"},
	};
	private static final long PHASE_MS = 2200;

	private boolean stacked;
	private int cardW, cardH, previewH;

	@Override
	int height(int width) {
		stacked = width < 330;
		cardW = stacked ? width : (width - 6) / 2;
		previewH = Math.round(cardW * 0.42f);
		cardH = 18 + previewH + 6 + POINTS[0].length * 9 + 8;
		return stacked ? cardH * 2 + 6 : cardH;
	}

	private int cardX(int i) { return stacked ? x : x + i * (cardW + 6); }

	private int cardY(int i) { return stacked ? y + i * (cardH + 6) : y; }

	@Override
	void render(GuiGraphics g, Rows.Ctx c) {
		int selected = WMConfig.get().cameraMode == WMConfig.CameraMode.ACTION ? 1 : 0;
		long now = System.currentTimeMillis();
		for (int i = 0; i < 2; i++) {
			int cx = cardX(i), cy = cardY(i);
			boolean sel = i == selected;
			boolean hover = c.hover(cx, cy, cardW, cardH);
			g.fill(cx, cy, cx + cardW, cy + cardH, hover && !sel ? Theme.CARD_HOVER : Theme.CARD);
			if (sel) dev.wynnmobile.control.Draw.outline(g, cx, cy, cardW, cardH, Theme.ACCENT);
			Font f = c.font();
			g.drawString(f, i == 0 ? "First person" : "Action camera", cx + 7, cy + 6, Theme.TEXT, false);
			String tag = sel ? "IN USE" : "Tap to use";
			int tw = f.width(tag);
			if (sel) {
				g.fill(cx + cardW - tw - 12, cy + 4, cx + cardW - 4, cy + 16, Theme.ACCENT);
				g.drawString(f, tag, cx + cardW - tw - 8, cy + 6, 0xFF0B1220, false);
			} else {
				g.drawString(f, tag, cx + cardW - tw - 7, cy + 6, Theme.FAINT, false);
			}

			int px = cx + 5, py = cy + 18, pw = cardW - 10;
			g.enableScissor(px, py, px + pw, py + previewH); // nested: intersects with the list clip
			int phase = (int) ((now / PHASE_MS) % 3);
			float t = (now % PHASE_MS) / (float) PHASE_MS;
			if (i == 0) firstPerson(g, px, py, pw, previewH, phase, t);
			else action(g, px, py, pw, previewH, phase, t);
			// caption band
			String cap = CAPTIONS[i][phase];
			g.fill(px, py + previewH - 12, px + pw, py + previewH, 0xB0000000);
			g.drawString(f, cap, px + (pw - f.width(cap)) / 2, py + previewH - 10, 0xFFFFE082, false);
			for (int d = 0; d < 3; d++) g.fill(px + pw - 16 + d * 5, py + 3, px + pw - 13 + d * 5, py + 6, d == phase ? 0xFFFFFFFF : 0x66FFFFFF);
			g.disableScissor();

			int ly = py + previewH + 6;
			for (String p : POINTS[i]) {
				List<FormattedCharSequence> lines = f.split(Component.literal(p), Math.round((pw - 4) / 0.85f));
				Rows.drawSmall(g, f, lines.get(0), px + 2, ly, p.startsWith("Best") ? Theme.ACCENT : Theme.SUBTLE);
				ly += 9;
			}
		}
	}

	@Override
	void click(double mx, double my) {
		for (int i = 0; i < 2; i++) {
			if (Theme.inside(mx, my, cardX(i), cardY(i), cardW, cardH)) {
				WMConfig.CameraMode m = i == 0 ? WMConfig.CameraMode.FREE : WMConfig.CameraMode.ACTION;
				if (WMConfig.get().cameraMode != m) dev.wynnmobile.camera.ActionCamera.toggle();
			}
		}
	}

	// ---------------------------------------------------------------- previews

	private static float ease(float t) {
		t = Math.clamp(t, 0f, 1f);
		return t * t * (3 - 2 * t);
	}

	private static void finger(GuiGraphics g, float x, float y, boolean down) {
		Draw.disc(g, x, y, down ? 5 : 4, down ? 0xCCFFFFFF : 0x66FFFFFF);
		if (down) Draw.ring(g, x, y, 7, 0x88FFFFFF);
	}

	private static void joystick(GuiGraphics g, float jx, float jy, float r, float kx, float ky) {
		Draw.disc(g, jx, jy, r, 0x551E2230);
		Draw.ring(g, jx, jy, r, 0xAAFFFFFF);
		Draw.disc(g, jx + kx * r, jy + ky * r, r * 0.42f, 0xDDDDE3F0);
	}

	private static void attackButton(GuiGraphics g, float ax, float ay, float r, boolean pressed) {
		Draw.disc(g, ax, ay, r, pressed ? 0xE04A5570 : 0xB05A2A2A);
		Draw.ring(g, ax, ay, r, 0xFFFF8A80);
		Draw.smallLabel(g, "Attack", ax, ay, 0xFFFFFFFF);
	}

	/** Eye-level view: the world pans as you look; the mob ends up under the crosshair. */
	private static void firstPerson(GuiGraphics g, int x, int y, int w, int h, int phase, float t) {
		int horizon = y + Math.round(h * 0.5f);
		g.fillGradient(x, y, x + w, horizon, 0xFF4F7FC0, 0xFF9CC3EA);
		g.fill(x, horizon, x + w, y + h, 0xFF4C7A3A);
		// view offset: the mob starts right of centre and is brought to the middle in phase 1
		float look = phase == 0 ? 0 : phase == 1 ? ease(t * 1.3f) : 1;
		float ox = (1 - look) * w * 0.28f;
		// distant hills move with the view
		for (int i = -1; i < 4; i++) {
			int hx = Math.round(x + ((i * w * 0.4f + ox * 0.6f) % (w * 1.6f)));
			g.fill(hx, horizon - 8, hx + 26, horizon, 0xFF3D6331);
			g.fill(hx + 6, horizon - 12, hx + 18, horizon - 8, 0xFF3D6331);
		}
		// ground stripes scroll while walking
		float walk = phase == 0 ? t : 0;
		for (int i = 0; i < 4; i++) {
			float d = ((i + walk * 2) % 4) / 4f;
			int sy = Math.round(horizon + (h - horizon + y) * d * d);
			g.fill(x, sy, x + w, sy + 1, 0x22000000);
		}
		// mob
		float approach = phase == 0 ? 1 + 0.25f * t : 1.25f;
		int mw = Math.round(9 * approach), mh = Math.round(16 * approach);
		int mx = Math.round(x + w / 2f + ox - mw / 2f), my = horizon - mh + 4;
		boolean inAim = look > 0.97f;
		boolean hit = phase == 2 && t > 0.3f && t < 0.5f;
		g.fill(mx, my, mx + mw, my + mh, hit ? 0xFFFF6060 : 0xFF6D4C41);
		g.fill(mx + 1, my - 6, mx + mw - 1, my, hit ? 0xFFFF8080 : 0xFF8D6E63);
		if (inAim) dev.wynnmobile.control.Draw.outline(g, mx - 1, my - 7, mw + 2, mh + 8, 0xFFFF4A4A);
		// crosshair
		int chx = x + w / 2, chy = y + h / 2 - 4;
		g.fill(chx - 4, chy, chx + 5, chy + 1, 0xFFFFFFFF);
		g.fill(chx, chy - 4, chx + 1, chy + 5, 0xFFFFFFFF);
		// controls
		float jr = h * 0.17f;
		float jx = x + jr + 6, jy = y + h - jr - 15;
		joystick(g, jx, jy, jr, 0, phase == 0 ? -0.8f * ease(t * 3) : 0);
		float ar = h * 0.15f, ax = x + w - ar - 8, ay = y + h - ar - 15;
		boolean tap = phase == 2 && t > 0.25f && t < 0.45f;
		attackButton(g, ax, ay, ar, tap);
		if (phase == 0) finger(g, jx, jy - 0.8f * jr * ease(t * 3), true);
		else if (phase == 1) {
			float s = ease(t * 1.3f);
			finger(g, x + w * 0.62f + (1 - s) * w * 0.18f, y + h * 0.42f, t < 0.8f);
		} else finger(g, ax, ay, tap);
	}

	/** View from behind and above: the character turns to face movement, drags and taps. */
	private static void action(GuiGraphics g, int x, int y, int w, int h, int phase, float t) {
		g.fill(x, y, x + w, y + h, 0xFF4C7A3A);
		for (int i = 1; i < 6; i++) {
			int gy = y + Math.round(h * i / 6f);
			g.fill(x, gy, x + w, gy + 1, 0x18000000);
		}
		for (int i = 1; i < 8; i++) {
			int gx = x + Math.round(w * i / 8f);
			g.fill(gx, y, gx + 1, y + h, 0x18000000);
		}
		float mobX = x + w * 0.72f, mobY = y + h * 0.28f;
		float baseX = x + w * 0.42f, baseY = y + h * 0.55f;
		float pxp = baseX, pyp = baseY, facing;
		float jr = h * 0.17f, jx = x + jr + 6, jy = y + h - jr - 15;
		float ar = h * 0.15f, ax = x + w - ar - 8, ay = y + h - ar - 15;
		float kx = 0, ky = 0;
		float fx = -1, fy = -1;
		boolean fdown = false;
		if (phase == 0) {
			// run in a small arc, facing the direction of travel
			float a = (float) (t * Math.PI * 1.2 - Math.PI * 0.2);
			kx = (float) Math.sin(a);
			ky = (float) -Math.cos(a);
			float r = w * 0.08f;
			pxp = baseX + (float) (Math.sin(a) * r);
			pyp = baseY - (float) (Math.cos(a) * r) + r;
			facing = a;
			fx = jx + kx * jr * 0.8f;
			fy = jy + ky * jr * 0.8f;
			fdown = true;
		} else if (phase == 1) {
			// drag from Attack up and to the left: aim turns to that direction
			float s = ease(t * 1.4f);
			float dx = -w * 0.16f * s, dy = -h * 0.28f * s;
			fx = ax + dx;
			fy = ay + dy;
			fdown = t < 0.85f;
			facing = s < 0.05f ? (float) (Math.PI * 0.5) : (float) Math.atan2(dx, -dy);
			drawLine(g, ax, ay, fx, fy, 0x88FFFFFF);
		} else {
			// tap on the mob: face it
			float toMob = (float) Math.atan2(mobX - baseX, -(mobY - baseY));
			float from = (float) Math.atan2(-w * 0.16f, h * 0.28f);
			facing = t < 0.3f ? from : from + (toMob - from) * ease((t - 0.3f) * 4);
			fx = mobX;
			fy = mobY;
			fdown = t > 0.2f && t < 0.4f;
			if (t > 0.2f) {
				float rr = 4 + (t - 0.2f) * 30;
				Draw.ring(g, mobX, mobY, rr, Draw.alpha(0xFFFFFF, Math.max(0, 1 - (t - 0.2f) * 1.6f)));
			}
		}
		// mob
		g.fill(Math.round(mobX - 4), Math.round(mobY - 4), Math.round(mobX + 4), Math.round(mobY + 4), 0xFF6D4C41);
		// camera hint: the view sits behind and above the player
		Draw.disc(g, pxp, pyp + 1, 6.5f, 0x55000000);
		Draw.disc(g, pxp, pyp, 5.5f, 0xFF42A5F5);
		Draw.arrow(g, pxp + (float) Math.sin(facing) * 10, pyp - (float) Math.cos(facing) * 10, 6, facing, 0xFFFFE082);
		joystick(g, jx, jy, jr, kx * 0.8f, ky * 0.8f);
		attackButton(g, ax, ay, ar, phase == 1 && fdown);
		if (fx >= 0) finger(g, fx, fy, fdown);
	}

	private static void drawLine(GuiGraphics g, float x0, float y0, float x1, float y1, int color) {
		int n = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) / 3;
		for (int i = 0; i <= n; i += 2) {
			float s = n == 0 ? 0 : i / (float) n;
			int px = Math.round(x0 + (x1 - x0) * s), py = Math.round(y0 + (y1 - y0) * s);
			g.fill(px, py, px + 1, py + 1, color);
		}
	}
}
