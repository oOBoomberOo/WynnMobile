package dev.wynnmobile.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;

/**
 * Base for WynnMobile's screens: mouse input arrives as plain coordinates, whatever form this
 * Minecraft version delivers it in. A handler returns true when it used the event; otherwise the
 * normal screen handling runs.
 */
public abstract class WMScreen extends Screen {
	protected WMScreen(Component title) {
		super(title);
	}

	/** True: let buttons and other widgets see a click before onClick does. */
	protected boolean widgetsFirst() {
		return false;
	}

	protected boolean onClick(double x, double y, int button) {
		return false;
	}

	protected boolean onDrag(double x, double y, int button, double dx, double dy) {
		return false;
	}

	protected boolean onRelease(double x, double y, int button) {
		return false;
	}

	/** Draws the screen; call drawWidgets for the buttons. */
	protected void drawScreen(GuiGraphics g, int mouseX, int mouseY, float partial) {
		drawWidgets(g, mouseX, mouseY, partial);
	}

	protected void drawBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		drawDefaultBackground(g, mouseX, mouseY, partial);
	}

	//? if >=26.4 {
	/*@Override
	public void extractRenderState(GuiGraphics g) {
		drawScreen(g, g.mouseX(), g.mouseY(), g.partialTicks());
	}

	protected final void drawWidgets(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.extractRenderState(g);
	}

	@Override
	public void extractBackground(GuiGraphics g) {
		drawBackground(g, g.mouseX(), g.mouseY(), g.partialTicks());
	}

	protected final void drawDefaultBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.extractBackground(g);
	}
	*///?} else if >=26.1 {
	/*@Override
	public void extractRenderState(GuiGraphics g, int mouseX, int mouseY, float partial) {
		drawScreen(g, mouseX, mouseY, partial);
	}

	protected final void drawWidgets(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.extractRenderState(g, mouseX, mouseY, partial);
	}

	@Override
	public void extractBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		drawBackground(g, mouseX, mouseY, partial);
	}

	protected final void drawDefaultBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.extractBackground(g, mouseX, mouseY, partial);
	}
	*///?} else {
	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		drawScreen(g, mouseX, mouseY, partial);
	}

	protected final void drawWidgets(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		drawBackground(g, mouseX, mouseY, partial);
	}

	protected final void drawDefaultBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.renderBackground(g, mouseX, mouseY, partial);
	}
	//?}

	//? if >=1.21.9 {
	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (widgetsFirst() && super.mouseClicked(e, doubleClick)) return true;
		if (onClick(e.x(), e.y(), e.button())) return true;
		return !widgetsFirst() && super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		return onDrag(e.x(), e.y(), e.button(), dx, dy) || super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		return onRelease(e.x(), e.y(), e.button()) || super.mouseReleased(e);
	}
	//?} else {
	/*@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (widgetsFirst() && super.mouseClicked(x, y, button)) return true;
		if (onClick(x, y, button)) return true;
		return !widgetsFirst() && super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		return onDrag(x, y, button, dx, dy) || super.mouseDragged(x, y, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		return onRelease(x, y, button) || super.mouseReleased(x, y, button);
	}
	*///?}
}
