package dev.wynnmobile.gui;

import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.Control;
import dev.wynnmobile.control.Draw;
import dev.wynnmobile.control.TouchHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag any control to move it; select one to resize or hide it. */
public class LayoutEditorScreen extends Screen {
	private final Screen parent;
	private Control selected;
	private boolean selectedJoystick, dragging;
	private double grabDx, grabDy;

	public LayoutEditorScreen(Screen parent) {
		super(Component.literal("Edit layout"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		TouchHud.layout(width, height);
		int bw = 60, y = height / 2 - 82, x = width / 2 - bw / 2;
		addRenderableWidget(Button.builder(Component.literal("Bigger"), b -> resize(0.1f)).bounds(x, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Smaller"), b -> resize(-0.1f)).bounds(x, y + 22, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Solider"), b -> fade(0.1f)).bounds(x - bw / 2 - 1, y + 44, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Clearer"), b -> fade(-0.1f)).bounds(x + bw / 2 + 1, y + 44, bw, 20).build());
		y += 22;
		addRenderableWidget(Button.builder(Component.literal("Hide"), b -> toggleHidden()).bounds(x, y + 44, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Reset all"), b -> {
			TouchHud.resetLayout();
			TouchHud.layout(width, height);
			selected = null;
			selectedJoystick = false;
		}).bounds(x, y + 66, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x, y + 92, bw, 20).build());
	}

	private WMConfig.Placement selectedPlacement() {
		if (selectedJoystick) return TouchHud.joystickPlacement();
		return selected != null ? selected.placement : null;
	}

	private void resize(float d) {
		WMConfig.Placement p = selectedPlacement();
		if (p != null) p.size = Math.max(0.5f, Math.min(2.5f, p.size + d));
		TouchHud.layout(width, height);
	}

	/** Per-button transparency; starts from the global opacity the first time. */
	private void fade(float d) {
		WMConfig.Placement p = selectedPlacement();
		if (p == null) return;
		float cur = p.opacity >= 0 ? p.opacity : WMConfig.get().opacity;
		p.opacity = Math.max(0.1f, Math.min(1f, cur + d));
	}

	private void toggleHidden() {
		if (selected != null) selected.placement.hidden = !selected.placement.hidden;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		double mx = event.x(), my = event.y();
		selected = null;
		selectedJoystick = false;
		for (int i = TouchHud.controls().size() - 1; i >= 0; i--) {
			Control c = TouchHud.controls().get(i);
			if (c.contains((float) mx, (float) my)) {
				selected = c;
				break;
			}
		}
		WMConfig.Placement jp = TouchHud.joystickPlacement();
		if (selected == null && jp != null) {
			double jx = jp.x * width, jy = jp.y * height, jr = 1.35f * TouchHud.unit * jp.size;
			if ((mx - jx) * (mx - jx) + (my - jy) * (my - jy) <= jr * jr) selectedJoystick = true;
		}
		WMConfig.Placement p = selectedPlacement();
		if (p != null) {
			dragging = true;
			grabDx = p.x * width - mx;
			grabDy = p.y * height - my;
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		WMConfig.Placement p = selectedPlacement();
		if (dragging && p != null) {
			p.x = (float) Math.max(0.02, Math.min(0.98, (event.x() + grabDx) / width));
			p.y = (float) Math.max(0.02, Math.min(0.98, (event.y() + grabDy) / height));
			TouchHud.layout(width, height);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		g.fill(0, 0, width, height, 0x88000000);
		WMConfig.Placement jp = TouchHud.joystickPlacement();
		if (jp != null) {
			float jr = 1.35f * TouchHud.unit * jp.size;
			Draw.disc(g, jp.x * width, jp.y * height, jr, 0x661E2230);
			Draw.ring(g, jp.x * width, jp.y * height, jr, selectedJoystick ? 0xFFFFD54F : 0xAAFFFFFF);
			Draw.label(g, "Move", jp.x * width, jp.y * height, 0xFFFFFFFF);
		}
		float global = WMConfig.get().opacity;
		for (Control c : TouchHud.controls()) {
			float own = c.placement.opacity >= 0 ? c.placement.opacity : global;
			float a = c.placement.hidden ? Math.min(0.25f, own) : own;
			c.render(g, a);
			if (c == selected) Draw.ring(g, c.cx, c.cy, c.r + 3, 0xFFFFD54F);
		}
		super.render(g, mouseX, mouseY, partial);
		WMConfig.Placement sp = selectedPlacement();
		String info = sp == null ? "Drag controls to move them. Tap one to select it."
			: String.format("Selected: size %d%%, opacity %d%%%s", Math.round(sp.size * 100),
				Math.round((sp.opacity >= 0 ? sp.opacity : global) * 100), sp.opacity >= 0 ? "" : " (global)");
		g.drawCenteredString(font, info, width / 2, 6, 0xFFFFFFFF);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {}

	@Override
	public void onClose() {
		WMConfig.save();
		minecraft.setScreen(parent);
	}
}
