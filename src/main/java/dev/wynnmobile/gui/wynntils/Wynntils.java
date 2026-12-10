package dev.wynnmobile.gui.wynntils;

import dev.wynnmobile.WynnMobile;
import java.lang.reflect.Method;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Recognising Wynntils' screens and widgets by class name, without depending on Wynntils. */
public final class Wynntils {
	static final String SCREEN = "com.wynntils.core.consumers.screens.WynntilsScreen";
	private static final String LIST = "com.wynntils.screens.base.WynntilsListScreen";
	private static final String TEXT_BOX = "com.wynntils.screens.base.widgets.TextInputBoxWidget";

	private Wynntils() {}

	/** A Wynntils screen that is not a container (containers use the inventory gestures). */
	public static boolean isScreen(Screen s) {
		return s != null && extendsClass(s, SCREEN);
	}

	static boolean extendsClass(Object o, String name) {
		for (Class<?> c = o == null ? null : o.getClass(); c != null; c = c.getSuperclass()) {
			if (c.getName().equals(name)) return true;
		}
		return false;
	}

	/** How a one-finger drag behaves on this screen. */
	enum Mode {
		/** Drag scrolls the list under the finger; sideways drags reach sliders. */
		SCROLL,
		/** A book of pages: a swipe turns one page. */
		PAGED,
		/** A grid that moves a block at a time (the content book): a vertical drag steps it. */
		STEPPED,
		/** A map: drag pans, pinch zooms. */
		MAP,
		/** Things are dragged directly (overlay editor, colour picker, wheels). */
		FREE
	}

	static Mode mode(Screen s) {
		if (MapTouch.isMap(s)) return Mode.MAP;
		String name = s.getClass().getSimpleName();
		switch (name) {
			case "OverlayManagementScreen", "ColorPickerScreen", "EmoteWheelScreen", "EmoteWheelConfigScreen", "HadesInteractionWheelScreen" -> {
				return Mode.FREE;
			}
			case "WynntilsContentBookScreen" -> {
				return Mode.STEPPED;
			}
			default -> {
				return extendsClass(s, LIST) ? Mode.PAGED : Mode.SCROLL;
			}
		}
	}

	static boolean isTextBox(Object widget) {
		return widget instanceof EditBox || extendsClass(widget, TEXT_BOX);
	}

	/** The text box the screen is typing into, if it is at (x, y). */
	static boolean textBoxAt(Screen s, double x, double y) {
		Object focused = focusedTextInput(s);
		if (focused instanceof AbstractWidget w && w.isMouseOver(x, y)) return true;
		var child = s.getChildAt(x, y);
		return child.isPresent() && isTextBox(child.get()) && child.get().isFocused();
	}

	private static Method focusedMethod;

	private static Object focusedTextInput(Screen s) {
		try {
			if (focusedMethod == null || !focusedMethod.getDeclaringClass().isInstance(s)) {
				focusedMethod = s.getClass().getMethod("getFocusedTextInput");
			}
			return focusedMethod.invoke(s);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	private static boolean keyboardShown;

	/** Shows or hides the phone keyboard (through the launcher). */
	static void keyboard(boolean show) {
		if (keyboardShown == show) return;
		keyboardShown = show;
		if (WynnMobile.proxy() != null) WynnMobile.proxy().showKeyboard(show);
	}
}
