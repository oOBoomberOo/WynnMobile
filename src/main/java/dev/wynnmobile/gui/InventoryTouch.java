package dev.wynnmobile.gui;

import dev.wynnmobile.Actions;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.Draw;
import dev.wynnmobile.mixin.ContainerScreenInvoker;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;

/**
 * Gesture controls for every inventory, chest and shop menu (the player's own scheme):
 *
 * <ul>
 *   <li>Tap an item: select it (its tooltip shows away from the finger). Nothing is clicked.</li>
 *   <li>Tap a selected item's stack again quickly (double tap): Shift-click it.</li>
 *   <li>With an item selected, tap an empty slot or the same kind of item: move it there.
 *       Tap a different item: select that one instead.</li>
 *   <li>With an item selected, double tap anywhere: Shift right-click the selected item.</li>
 *   <li>Hold an item: pick it up. While holding one, tap an item to right-click onto it (powders),
 *       tap an empty slot to place it, hold an empty slot to place one, tap outside to drop it.</li>
 *   <li>Drag an item: move it (swaps with what is there). Drag a held stack across slots to split it.</li>
 * </ul>
 *
 * The launcher sends every touch as a left click, so we hold every touch back until we know
 * which gesture it is, then send only the container clicks it stands for (straight to the menu,
 * the same packets a mouse click makes). Nothing repeats or runs on its own. The code avoids the
 * screen's own mouse handling, which differs a lot between Minecraft versions (26.4 rebuilt it).
 */
public final class InventoryTouch {
	private static final double SLOP = 5;
	private static final long DOUBLE_MS = 280;

	// Container click kinds (renamed ContainerInput in 26.1).
	//? if >=26.1 {
	/*private static final net.minecraft.world.inventory.ContainerInput PICKUP = net.minecraft.world.inventory.ContainerInput.PICKUP,
		QUICK_MOVE = net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, SWAP = net.minecraft.world.inventory.ContainerInput.SWAP,
		QUICK_CRAFT = net.minecraft.world.inventory.ContainerInput.QUICK_CRAFT;
	*///?} else {
	private static final ClickType PICKUP = ClickType.PICKUP, QUICK_MOVE = ClickType.QUICK_MOVE, SWAP = ClickType.SWAP, QUICK_CRAFT = ClickType.QUICK_CRAFT;
	//?}

	private enum State { IDLE, PENDING, DRAG_ITEM, DRAG_SPREAD, SWALLOW }

	private static State state = State.IDLE;
	private static double downX, downY, fingerX, fingerY;
	private static long downAt;
	private static Slot downSlot;
	/** Slots a held stack is being spread over (vanilla drag split). */
	private static final Set<Slot> spread = new LinkedHashSet<>();
	/** The selected item, and when it was selected (a quick second tap on it is a double tap). */
	private static Slot selected;
	private static long selectedAt;
	/** A tap made while an item is selected waits briefly in case it is the first of a double tap. */
	private static boolean tapWaiting;
	/**
	 * The current press is not on a slot, so the screen also gets it (and its release): creative tabs,
	 * the creative scrollbar and other parts that are not widgets. Our gestures still see it, so it
	 * closes the tooltip and counts for "double tap anywhere".
	 */
	private static boolean passThrough;
	private static Slot waitSlot;
	private static long waitAt;
	private static float[] panel;

	private InventoryTouch() {}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof AbstractContainerScreen<?> acs) || !WynnMobile.isActive()) return;
			reset();
			// The ✕ (CloseButton, drawn in afterRender just above the menu) closes on the finger's lift
			// (onRelease), not on the press: a menu that closed on the press would leave the rest of the
			// touch to land on the game behind it.
			CloseButton.place(null, acs, menuBox(acs), false);
			CloseButton.watch(acs);
			//? if >=1.21.9 {
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> e.button() != 0 || onPress(acs, e.x(), e.y()));
			ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> e.button() != 0 || onRelease(acs));
			//?} else {
			/*ScreenMouseEvents.allowMouseClick(screen).register((s, x, y, button) -> button != 0 || onPress(acs, x, y));
			ScreenMouseEvents.allowMouseRelease(screen).register((s, x, y, button) -> button != 0 || onRelease(acs));
			*///?}
			//? if >=26.4 {
			/*ScreenEvents.afterExtract(screen).register((s, g) -> afterRender(g, acs));
			*///?} else if >=26.1 {
			/*ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> afterRender(g, acs));
			*///?} else {
			ScreenEvents.afterRender(screen).register((s, g, mx, my, delta) -> afterRender(g, acs));
			//?}
			ScreenEvents.remove(screen).register(s -> {
				reset();
				CloseButton.forget(s);
			});
		});
	}

	private static void reset() {
		state = State.IDLE;
		downSlot = null;
		spread.clear();
		tapWaiting = false;
		deselect();
	}

	private static void deselect() {
		selected = null;
		panel = null;
		bubbles = null;
	}

	// ---- Quick actions (pouches) -----------------------------------------------------------

	/** Floating bubbles over the selected item, for items with a one-tap job (pouches). */
	private static QuickActions bubbles;
	/** The second click of a two-click action, sent once the server has seen the first. */
	private static Runnable pendingClick;
	private static long pendingAt;
	private static final long SECOND_CLICK_MS = 250;

	private enum Pouch { NONE, INGREDIENT, EMERALD }

	private static String lastLoggedName;

	/** Wynncraft's pouches by name (as Wynntils' IngredientPouch/EmeraldPouchAnnotator match them). */
	private static Pouch pouchOf(ItemStack stack) {
		if (stack.isEmpty()) return Pouch.NONE;
		String name = cleanName(stack.getHoverName().getString());
		if (name.startsWith("Emerald Pouch")) return Pouch.EMERALD;
		// The ingredient pouch is named after its owner ("Boomber's Pouch"), with Wynncraft's
		// curly apostrophe, padding and alignment characters in the raw name.
		if (name.endsWith(" Pouch") || name.equals("Ingredient Pouch")) return Pouch.INGREDIENT;
		if (name.toLowerCase(java.util.Locale.ROOT).contains("pouch")) {
			// Unexpected pouch name: log it once (escaped) so the pattern can be fixed from a log.
			String raw = stack.getHoverName().getString();
			if (!raw.equals(lastLoggedName)) {
				lastLoggedName = raw;
				StringBuilder esc = new StringBuilder();
				raw.codePoints().forEach(cp -> esc.append(cp < 0x20 || cp > 0x7E ? String.format("\\u{%X}", cp) : String.valueOf((char) cp)));
				WynnMobile.LOGGER.info("Unrecognised pouch name: {}", esc);
			}
		}
		return Pouch.NONE;
	}

	/**
	 * An item name as text, without Wynncraft's layout characters (what Wynntils' normalizeBadString
	 * and stripItemNameMarkers remove): "ÀÀÀ" is a space, "À" and "֎" are padding, ’ is ', and
	 * private-use characters (custom font glyphs, alignment spaces) are dropped.
	 */
	static String cleanName(String raw) {
		String s = raw.replace("ÀÀÀ", " ").replace("À", "").replace("֎", "").replace('\u2019', '\'');
		StringBuilder out = new StringBuilder(s.length());
		s.codePoints().forEach(cp -> {
			int type = Character.getType(cp);
			if (type == Character.PRIVATE_USE || type == Character.SURROGATE || type == Character.FORMAT || type == Character.UNASSIGNED) return;
			out.appendCodePoint(cp);
		});
		return out.toString().replaceAll("\\s+", " ").trim();
	}

	private static QuickActions bubblesFor(AbstractContainerScreen<?> s, Slot slot) {
		if (!WMConfig.get().pouchQuickActions) return null;
		List<QuickActions.Action> actions = switch (pouchOf(slot.getItem())) {
			// The ingredient pouch opens with a left click; Shift right-click then left click sells everything in it.
			case INGREDIENT -> List.of(
				new QuickActions.Action("Open", QuickActions.GREEN, QuickActions.GREEN_FILL, () -> pouchClick(s, slot, false)),
				new QuickActions.Action("Sell all", QuickActions.GOLD, QuickActions.GOLD_FILL, () -> {
					click(s, slot, 1, QUICK_MOVE);
					int index = slot.index;
					pendingAt = System.currentTimeMillis() + SECOND_CLICK_MS;
					pendingClick = () -> {
						if (dev.wynnmobile.MC.screen() != s || index >= s.getMenu().slots.size()) return;
						click(s, s.getMenu().slots.get(index), 0, PICKUP);
					};
					deselect();
				}));
			// The emerald pouch opens with a right click.
			case EMERALD -> List.of(new QuickActions.Action("Open", QuickActions.GREEN, QuickActions.GREEN_FILL, () -> pouchClick(s, slot, true)));
			case NONE -> null;
		};
		if (actions == null) return null;
		ContainerScreenInvoker i = inv(s);
		float x = i.wynnmobile$leftPos() + slot.x, y = i.wynnmobile$topPos() + slot.y;
		return new QuickActions(actions, x - 2, y - 2, x + 18, y + 18);
	}

	private static void pouchClick(AbstractContainerScreen<?> s, Slot slot, boolean right) {
		deselect();
		if (slot.hasItem()) click(s, slot, right ? 1 : 0, PICKUP);
	}

	/** Called when a two-finger scroll starts: forget the finger's gesture so it does nothing. */
	public static void cancelGesture() {
		if (state != State.IDLE) state = State.SWALLOW;
		tapWaiting = false;
		spread.clear();
	}

	/** Called by the tooltip mixins: hide the hover tooltip whenever touch controls run. */
	public static boolean hideVanillaTooltip() {
		return WynnMobile.isActive() && dev.wynnmobile.MC.screen() instanceof AbstractContainerScreen<?>;
	}

	private static ContainerScreenInvoker inv(AbstractContainerScreen<?> s) {
		return (ContainerScreenInvoker) s;
	}

	private static boolean carrying(AbstractContainerScreen<?> s) {
		return !s.getMenu().getCarried().isEmpty();
	}

	private static boolean outsideMenu(AbstractContainerScreen<?> s, double x, double y) {
		ContainerScreenInvoker i = inv(s);
		return x < i.wynnmobile$leftPos() || y < i.wynnmobile$topPos()
			|| x >= i.wynnmobile$leftPos() + i.wynnmobile$imageWidth() || y >= i.wynnmobile$topPos() + i.wynnmobile$imageHeight();
	}

	/** The slot under a point, found the same way on every version. */
	private static Slot slotAt(AbstractContainerScreen<?> s, double x, double y) {
		ContainerScreenInvoker i = inv(s);
		double rx = x - i.wynnmobile$leftPos(), ry = y - i.wynnmobile$topPos();
		for (Slot slot : s.getMenu().slots) {
			if (slot.isActive() && rx >= slot.x - 1 && rx < slot.x + 17 && ry >= slot.y - 1 && ry < slot.y + 17) return slot;
		}
		return null;
	}

	/** A child widget (our close button, the recipe book...) under the point; slots don't count. */
	public static boolean widgetAt(Screen s, double x, double y) {
		var child = s.getChildAt(x, y);
		//? if >=26.4 {
		/*if (child.isPresent() && child.get() instanceof net.minecraft.client.gui.components.inventory.SlotGroup) return false;
		*///?}
		return child.isPresent();
	}

	private static double mouseX() {
		var mc = Minecraft.getInstance();
		//? if >=26.4 {
		/*return mc.mouseHandler.getScaledXPos(mc.getWindow());
		*///?} else {
		return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
		//?}
	}

	private static double mouseY() {
		var mc = Minecraft.getInstance();
		//? if >=26.4 {
		/*return mc.mouseHandler.getScaledYPos(mc.getWindow());
		*///?} else {
		return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
		//?}
	}

	// ---- Input ---------------------------------------------------------------------------

	/** The finger went down on the ✕: it closes the screen if it lifts there too. */
	private static boolean closeHeld;

	/** When the tooltip was last tapped (F sent), and how long its item may be away from its slot. */
	private static long pageFlipAt;
	/** The tooltip shown has pages (F flips them). */
	private static boolean panelPaged;

	/**
	 * Items with tooltip pages end their lore with Wynncraft's page dots, drawn in its tooltip/page
	 * font (the line Wynntils' WynnItemParser.parseTooltipPage reads).
	 */
	static boolean hasPages(ItemStack stack) {
		net.minecraft.world.item.component.ItemLore lore = stack.get(net.minecraft.core.component.DataComponents.LORE);
		if (lore == null) return false;
		for (Component line : lore.lines()) {
			boolean[] found = {false};
			line.visit((style, text) -> {
				if ("tooltip/page".equals(dev.wynnmobile.wynn.Dialogue.fontPath(style))) found[0] = true;
				return found[0] ? java.util.Optional.of(Boolean.TRUE) : java.util.Optional.empty();
			}/*? if >=26.4 {*//*, Boolean.FALSE*//*?}*/, net.minecraft.network.chat.Style.EMPTY);
			if (found[0]) return true;
		}
		return false;
	}
	private static final long PAGE_FLIP_MS = 1500;

	private static boolean overClose(Screen s, double x, double y) {
		return CloseButton.hit(s, x, y);
	}

	/** The menu's box; the creative tabs above it count as part of it. */
	private static CloseButton.Menu menuBox(AbstractContainerScreen<?> s) {
		ContainerScreenInvoker i = inv(s);
		int l = i.wynnmobile$leftPos(), t = i.wynnmobile$topPos();
		int tabs = s instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen ? 28 : 0;
		return new CloseButton.Menu(l, t - tabs, l + i.wynnmobile$imageWidth(), t + i.wynnmobile$imageHeight());
	}

	private static boolean onPress(AbstractContainerScreen<?> s, double x, double y) {
		fingerX = x;
		fingerY = y;
		passThrough = false;
		closeHeld = false;
		if (overClose(s, x, y)) {
			closeHeld = true;
			tapWaiting = false;
			state = State.SWALLOW;
			return false;
		}
		if (bubbles != null && bubbles.hit(x, y) >= 0) {
			tapWaiting = false;
			bubbles.tap(x, y);
			state = State.SWALLOW;
			return false;
		}
		if (tapWaiting && System.currentTimeMillis() - waitAt < DOUBLE_MS) {
			// Second tap of a double tap while an item is selected: Shift right-click it.
			tapWaiting = false;
			Slot sel = selected;
			deselect();
			if (sel != null && sel.hasItem()) click(s, sel, 1, QUICK_MOVE);
			state = State.SWALLOW;
			return false;
		}
		state = State.IDLE;
		if (widgetAt(s, x, y)) return true;
		if (selected != null && selected.hasItem() && onPanel(x, y)) {
			// Tapping the tooltip presses F (swap-hand key) on the item, which Wynncraft uses to
			// flip the tooltip between stats, lore and powders. Items without pages: nothing.
			if (panelPaged) {
				click(s, selected, 40, SWAP);
				pageFlipAt = System.currentTimeMillis();
			}
			state = State.SWALLOW;
			return false;
		}
		state = State.PENDING;
		downX = x;
		downY = y;
		downAt = System.currentTimeMillis();
		downSlot = slotAt(s, x, y);
		// Off the slots with empty hands, the screen's own handling is harmless and sometimes needed.
		// With an item held, vanilla would drop it outside the menu, which our tap already decides.
		passThrough = downSlot == null && !carrying(s);
		if (passThrough) TextSync.tapped(s, x, y); // the anvil's name box: bring the keyboard back
		return passThrough;
	}

	/** Called every frame: the finger position comes from the cursor (no drag events on older versions). */
	private static void track(AbstractContainerScreen<?> s) {
		long now = System.currentTimeMillis();
		if (state == State.IDLE || state == State.SWALLOW) {
			if (tapWaiting && now - waitAt >= DOUBLE_MS) resolveWaitingTap(s);
			return;
		}
		fingerX = mouseX();
		fingerY = mouseY();
		Slot here = slotAt(s, fingerX, fingerY);
		switch (state) {
			case PENDING -> {
				if (here != downSlot || Math.hypot(fingerX - downX, fingerY - downY) > SLOP) {
					if (carrying(s)) {
						state = State.DRAG_SPREAD;
						spread.clear();
					} else if (downSlot != null && downSlot.hasItem()) {
						// Pick the item up now; it follows the finger and lands where it lifts.
						deselect();
						click(s, downSlot, 0, PICKUP);
						state = State.DRAG_ITEM;
					} else {
						state = State.SWALLOW;
					}
				} else if (now - downAt >= holdMs()) {
					hold(s);
				}
			}
			case DRAG_SPREAD -> {
				ItemStack carried = s.getMenu().getCarried();
				if (here != null && !carried.isEmpty() && carried.getCount() > spread.size()
					&& AbstractContainerMenu.canItemQuickReplace(here, carried, true) && here.mayPlace(carried) && s.getMenu().canDragTo(here)) {
					spread.add(here);
				}
			}
			default -> {}
		}
	}

	private static boolean onRelease(AbstractContainerScreen<?> s) {
		boolean held = closeHeld;
		closeHeld = false;
		// A still tap that lifts on the ✕ closes, also when the press was read a frame late.
		if ((held || state == State.PENDING) && overClose(s, mouseX(), mouseY())) {
			passThrough = false;
			state = State.IDLE;
			s.onClose();
			return false;
		}
		boolean pass = passThrough;
		passThrough = false;
		boolean result = release(s);
		return pass || result;
	}

	private static boolean release(AbstractContainerScreen<?> s) {
		double x = mouseX(), y = mouseY();
		switch (state) {
			case PENDING -> {
				state = State.IDLE;
				tap(s);
			}
			case DRAG_ITEM -> {
				state = State.IDLE;
				if (!carrying(s)) return false;
				Slot target = slotAt(s, x, y), from = downSlot;
				if (target != null) {
					click(s, target, 0, PICKUP);
					// Landed on a different item: that one is now held, so it goes where the first came from.
					if (carrying(s) && from != null && !from.hasItem() && target != from) click(s, from, 0, PICKUP);
				} else if (outsideMenu(s, x, y)) {
					click(s, null, 0, PICKUP); // outside the menu: drop it
				}
			}
			case DRAG_SPREAD -> {
				state = State.IDLE;
				if (spread.isEmpty()) return false;
				// The same three-step drag click vanilla sends when you drag a held stack over slots.
				click(s, null, AbstractContainerMenu.getQuickcraftMask(0, 0), QUICK_CRAFT);
				for (Slot slot : spread) click(s, slot, AbstractContainerMenu.getQuickcraftMask(1, 0), QUICK_CRAFT);
				click(s, null, AbstractContainerMenu.getQuickcraftMask(2, 0), QUICK_CRAFT);
				spread.clear();
			}
			case SWALLOW -> state = State.IDLE;
			default -> {
				return true;
			}
		}
		return false;
	}

	/** A short touch that did not move. */
	private static void tap(AbstractContainerScreen<?> s) {
		long now = System.currentTimeMillis();
		Slot slot = downSlot;
		if (carrying(s)) {
			// Holding an item: right-click it onto another item (powders, pouches),
			// otherwise place it (or drop it, outside the menu).
			deselect();
			if (slot != null && slot.hasItem()) click(s, slot, 1, PICKUP);
			else if (slot != null) click(s, slot, 0, PICKUP);
			else if (outsideMenu(s, downX, downY)) click(s, null, 0, PICKUP);
			return;
		}
		if (selected == null) {
			if (slot != null && slot.hasItem()) select(s, slot, now);
			return;
		}
		if (slot == selected && now - selectedAt < DOUBLE_MS) {
			// Double tap on an item: Shift-click it.
			deselect();
			click(s, slot, 0, QUICK_MOVE);
			return;
		}
		// Wait a moment: this may be the first tap of "double tap anywhere".
		tapWaiting = true;
		waitSlot = slot;
		waitAt = now;
	}

	/** A single tap made while an item was selected, once it is clearly not a double tap. */
	private static void resolveWaitingTap(AbstractContainerScreen<?> s) {
		tapWaiting = false;
		Slot sel = selected, slot = waitSlot;
		// Tapping the selected item again, an empty spot or outside the menu just closes the tooltip.
		if (sel == null || !sel.hasItem() || slot == null || slot == sel) {
			deselect();
			return;
		}
		if (slot.hasItem() && !ItemStack.isSameItemSameComponents(slot.getItem(), sel.getItem())) {
			select(s, slot, System.currentTimeMillis());
			return;
		}
		// Move the selected stack to the tapped slot (empty, or the same item to stack onto).
		deselect();
		click(s, sel, 0, PICKUP);
		click(s, slot, 0, PICKUP);
		if (carrying(s) && !sel.hasItem()) click(s, sel, 0, PICKUP); // whatever did not fit goes back
	}

	private static boolean onPanel(double x, double y) {
		return panel != null && x >= panel[0] && x < panel[2] && y >= panel[1] && y < panel[3];
	}

	private static void select(AbstractContainerScreen<?> s, Slot slot, long now) {
		selected = slot;
		selectedAt = now;
		bubbles = bubblesFor(s, slot);
	}

	/** Holding still long enough: pick the item up, or (while holding one) place one item. */
	private static void hold(AbstractContainerScreen<?> s) {
		deselect();
		state = State.SWALLOW;
		Slot slot = downSlot;
		if (slot == null) return;
		if (carrying(s)) click(s, slot, 1, PICKUP);
		else if (slot.hasItem()) click(s, slot, 0, PICKUP);
		else return;
		Actions.haptic();
	}

	/** One container click, as the screen itself would send it for a mouse click (slot null = outside). */
	private static void click(AbstractContainerScreen<?> s, Slot slot, int button, ClickType type) {
		int index = slot == null ? -999 : slot.index;
		//? if >=26.4 {
		/*net.minecraft.client.gui.components.inventory.SlotWidget widget = null;
		if (slot != null) {
			for (var group : inv(s).wynnmobile$slotGroups()) for (var w : group.children()) if (w.slot() == slot) widget = w;
		}
		inv(s).wynnmobile$slotClicked(widget, index, button, type);
		*///?} else {
		inv(s).wynnmobile$slotClicked(slot, index, button, type);
		//?}
	}

	private static int holdMs() {
		return WMConfig.get().inventoryHoldMs;
	}

	// ---- Drawing -------------------------------------------------------------------------

	private static void afterRender(GuiGraphics g, AbstractContainerScreen<?> s) {
		if (pendingClick != null && System.currentTimeMillis() >= pendingAt) {
			Runnable r = pendingClick;
			pendingClick = null;
			r.run();
		}
		track(s);
		CloseButton.place(g, s, menuBox(s), state != State.IDLE || closeHeld);
		// The F swap empties the slot for a moment until Wynncraft puts the item back with its next
		// page: keep the selection while it is away (briefly), so the new page shows by itself.
		if (selected != null && !selected.hasItem() && System.currentTimeMillis() - pageFlipAt > PAGE_FLIP_MS) deselect();
		long now = System.currentTimeMillis();
		ContainerScreenInvoker inv = inv(s);
		int lx = inv.wynnmobile$leftPos(), ty = inv.wynnmobile$topPos();
		Font font = Minecraft.getInstance().font;
		if (state == State.PENDING && downSlot != null && (downSlot.hasItem() || carrying(s))) {
			// A ring that grows while the finger is held, so the hold is discoverable.
			float t = Math.min(1f, (now - downAt) / (float) holdMs());
			if (t > 0.3f) {
				float a = (t - 0.3f) / 0.7f;
				Draw.ring(g, lx + downSlot.x + 8, ty + downSlot.y + 8, 8 + 6 * a, Draw.alpha(0xFFFFFF, 0.25f + 0.5f * a));
			}
		}
		for (Slot slot : spread) g.fill(lx + slot.x, ty + slot.y, lx + slot.x + 16, ty + slot.y + 16, 0x60FFFFFF);
		if (selected != null) {
			int x = lx + selected.x - 2, y = ty + selected.y - 2;
			Draw.outline(g, x, y, 20, 20, 0xFF6FA8FF);
			Draw.outline(g, x + 1, y + 1, 18, 18, 0x806FA8FF);
		}
		if (state == State.DRAG_ITEM && carrying(s) && outsideMenu(s, fingerX, fingerY)) {
			// Dragging an item off the menu: show that lifting here drops it.
			String t = "Drop";
			int w = font.width(t) + 8, x = (int) fingerX - w / 2, y = (int) fingerY - 28;
			g.fill(x, y, x + w, y + 13, 0xE0401818);
			g.fill(x, y + 11, x + w, y + 13, 0xFFFF6B6B);
			g.drawString(font, t, x + 4, y + 2, 0xFFFFFFFF, true);
		}
		CloseButton.draw(g, s);
		drawHint(g, s, font);
		drawTooltip(g, s, font);
		if (bubbles != null && selected != null) {
			//? if >=1.21.6 {
			g.nextStratum();
			//?}
			Draw.push(g);
			//? if <1.21.6 {
			/*Draw.translate3(g, 500);
			*///?}
			bubbles.render(g, s.width, s.height);
			Draw.pop(g);
		}
	}

	/** One faint line in the bottom-left corner naming what the next gestures do. */
	private static void drawHint(GuiGraphics g, AbstractContainerScreen<?> s, Font font) {
		String hint = carrying(s) ? "Tap item: right-click onto it   Tap empty: place   Hold empty: place 1   Tap outside: drop"
			: selected != null ? (panelPaged ? "Tap empty slot: move here   Tap tooltip: F   Tap item again: close   Double tap anywhere: Shift right-click" : "Tap empty slot: move here   Tap item again: close   Double tap anywhere: Shift right-click")
			: "Tap: select   Double tap: Shift-click   Hold: pick up   Drag: move";
		float sc = 0.6f;
		int max = Math.round((s.width - 8) / sc);
		while (font.width(hint) > max && hint.lastIndexOf("   ") > 0) hint = hint.substring(0, hint.lastIndexOf("   "));
		Draw.push(g);
		Draw.translate(g, 4, s.height - 8);
		Draw.scale(g, sc);
		g.drawString(font, hint, 0, 0, 0xB0B4BCCB, true);
		Draw.pop(g);
	}

	/**
	 * The selected item's tooltip, beside the menu on the side away from it. Wynncraft tooltips
	 * can be 40 lines tall, so rather than shrink them until they are unreadable on a phone they
	 * flow into side-by-side columns. Tapping it presses F.
	 */
	private static void drawTooltip(GuiGraphics g, AbstractContainerScreen<?> s, Font font) {
		Slot slot = selected;
		if (slot == null || !slot.hasItem()) {
			panel = null;
			return;
		}
		ContainerScreenInvoker inv = inv(s);
		float itemX = inv.wynnmobile$leftPos() + slot.x + 8;
		ItemStack stack = slot.getItem();
		List<ClientTooltipComponent> parts = new ArrayList<>();
		for (Component line : Screen.getTooltipFromItem(Minecraft.getInstance(), stack)) parts.add(ClientTooltipComponent.create(line.getVisualOrderText()));
		Optional<TooltipComponent> image = stack.getTooltipImage();
		image.ifPresent(t -> parts.add(parts.isEmpty() ? 0 : 1, ClientTooltipComponent.create(t)));
		if (parts.isEmpty()) return;
		Identifier style = stack.get(DataComponents.TOOLTIP_STYLE);

		int gw = s.width, gh = s.height;
		float room = gw - 6;
		List<List<ClientTooltipComponent>> best = null;
		int bestW = 0, bestH = 0;
		float scale = 0;
		for (int n = 1; n <= 3; n++) {
			List<List<ClientTooltipComponent>> cols = columns(parts, font, n);
			int cw = 0, ch = 0;
			for (List<ClientTooltipComponent> col : cols) {
				cw = Math.max(cw, width(col, font));
				ch = Math.max(ch, height(col, font));
			}
			int tw = cols.size() * (cw + 10) - 10;
			float widthShare = n == 1 ? 0.45f : 1f;
			float sc = Math.min(1f, Math.min((gh - 10f) / (ch + 22f), room * widthShare / (tw + 8f)));
			if (sc > scale + 0.05f) {
				scale = sc;
				best = cols;
				bestW = cw;
				bestH = ch;
			}
			if (sc >= 1f) break;
		}
		scale = Math.max(0.4f, scale);
		int total = best.size() * (bestW + 10) - 10;
		float vh = gh / scale;
		// Beside the menu, on the side away from the item, level with the item when it fits.
		boolean right = itemX < gw / 2f;
		int menuL = inv.wynnmobile$leftPos(), menuR = menuL + inv.wynnmobile$imageWidth();
		float maxX = room / scale - total - 6;
		int px = Math.max(8, Math.round(right ? Math.min(maxX, (menuR + 8) / scale) : (menuL - 8) / scale - total));
		float itemY = inv.wynnmobile$topPos() + slot.y + 8;
		int py = Math.round(Math.max(6, Math.min(vh - bestH - 20, itemY / scale - bestH / 2f)));
		String fLabel = "Tap: next page (F)";
		boolean paged = hasPages(slot.getItem());
		int fw = font.width(fLabel) + 8;
		int chipX = px + Math.max(0, total - fw + 4), chipY = py + bestH + 6;
		panel = paged
			? new float[] {(px - 5) * scale, (py - 5) * scale, Math.max(px + total + 5, chipX + fw) * scale, (chipY + 12) * scale}
			: new float[] {(px - 5) * scale, (py - 5) * scale, (px + total + 5) * scale, (py + bestH + 5) * scale};
		panelPaged = paged;

		//? if >=1.21.6 {
		g.nextStratum();
		//?}
		Draw.push(g);
		Draw.scale(g, scale);
		for (int i = 0; i < best.size(); i++) {
			final int cx = px + i * (bestW + 10);
			tooltipAt(g, font, best.get(i), (sw, sh, x, y, tw, th) -> new Vector2i(cx, py), style);
		}
		//? if <1.21.6 {
		/*Draw.translate3(g, 400);
		*///?}
		if (paged) {
			g.fill(chipX, chipY, chipX + fw, chipY + 12, 0xE0181C24);
			g.fill(chipX, chipY + 11, chipX + fw, chipY + 12, 0xFF6FA8FF);
			g.drawString(font, fLabel, chipX + 4, chipY + 2, 0xFFD8DEE8, true);
		}
		Draw.pop(g);
	}

	private static void tooltipAt(GuiGraphics g, Font font, List<ClientTooltipComponent> lines, ClientTooltipPositioner pos, Identifier style) {
		//? if >=26.4 {
		/*g.tooltip(font, lines, 0, 0, pos, style, 0);
		*///?} else if >=26.3 {
		/*g.tooltip(font, lines, 0, 0, pos, style, false);
		*///?} else if >=26.1 {
		/*g.tooltip(font, lines, 0, 0, pos, style);
		*///?} else if >=1.21.6 {
		g.renderTooltip(font, lines, 0, 0, pos, style);
		//?} else {
		/*((dev.wynnmobile.mixin.GuiGraphicsAccessor) g).wynnmobile$renderTooltip(font, lines, 0, 0, pos, style);
		*///?}
	}

	/** Splits tooltip lines into n columns of roughly equal height, keeping their order. */
	private static List<List<ClientTooltipComponent>> columns(List<ClientTooltipComponent> parts, Font font, int n) {
		List<List<ClientTooltipComponent>> out = new ArrayList<>();
		if (n == 1) {
			out.add(parts);
			return out;
		}
		int target = (height(parts, font) + n - 1) / n;
		List<ClientTooltipComponent> cur = new ArrayList<>();
		int h = 0;
		for (ClientTooltipComponent c : parts) {
			int ch = c.getHeight(font);
			if (!cur.isEmpty() && h + ch > target && out.size() < n - 1) {
				out.add(cur);
				cur = new ArrayList<>();
				h = 0;
			}
			cur.add(c);
			h += ch;
		}
		out.add(cur);
		return out;
	}

	private static int width(List<ClientTooltipComponent> parts, Font font) {
		int w = 0;
		for (ClientTooltipComponent c : parts) w = Math.max(w, c.getWidth(font));
		return w;
	}

	/** Same height sum as GuiGraphics.renderTooltip. */
	private static int height(List<ClientTooltipComponent> parts, Font font) {
		int h = parts.size() == 1 ? -2 : 0;
		for (ClientTooltipComponent c : parts) h += c.getHeight(font);
		return h + (parts.size() > 1 ? 2 : 0);
	}

}
