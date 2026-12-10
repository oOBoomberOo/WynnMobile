package dev.wynnmobile.control;

import dev.wynnmobile.config.WMConfig;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;

/** An on-screen touch button. Positions are stored as screen fractions in the config. */
public class Control {
	public final String id;
	public final float baseRadius; // in layout units
	public Supplier<String> label;
	public Supplier<String> subLabel = () -> null;
	public BooleanSupplier visible = () -> true;
	public BooleanSupplier highlighted = () -> false;
	public int color = 0x2A2F3A;
	public int accent = 0xFFFFFF;
	public boolean square;
	/** Shown in the layout editor (screen-specific controls, like the character screen's, are not). */
	public boolean editable = true;
	/** Touch area as a multiple of the drawn radius. */
	public float touchScale = 1.15f;
	public Runnable onPress = () -> {};
	public Runnable onRelease = () -> {};
	/** Called every client tick while held. */
	public Runnable whileHeld = () -> {};
	/** Optional drag handler while held (dx, dy in GUI pixels). */
	public DragHandler onDrag;

	public WMConfig.Placement placement;
	public float cx, cy, r;
	public Pointer heldBy;

	public interface DragHandler {
		void drag(Pointer p, float dx, float dy);
	}

	public Control(String id, float baseRadius, String label) {
		this.id = id;
		this.baseRadius = baseRadius;
		this.label = () -> label;
	}

	public boolean isVisible() {
		return (placement == null || !placement.hidden) && visible.getAsBoolean();
	}

	public void layout(float screenW, float screenH, float unit) {
		cx = placement.x * screenW;
		cy = placement.y * screenH;
		r = baseRadius * unit * placement.size;
	}

	public boolean contains(float x, float y) {
		float dx = x - cx, dy = y - cy;
		float rr = r * touchScale; // generous hit area for thumbs
		return dx * dx + dy * dy <= rr * rr;
	}

	public void draw(GuiGraphics g, float opacity) {
		boolean pressed = heldBy != null || highlighted.getAsBoolean();
		float a = pressed ? Math.min(1f, opacity + 0.25f) : opacity;
		Draw.shape(g, square ? Draw.ROUNDED : Draw.DISC, cx, cy, r, Draw.alpha(pressed ? 0x4A5570 : color, a * 0.85f));
		if (!square) Draw.ring(g, cx, cy, r, Draw.alpha(accent, a));
		String text = label.get();
		String sub = subLabel.get();
		int textColor = Draw.alpha(highlighted.getAsBoolean() ? 0xFFD54F : 0xFFFFFF, Math.min(1f, a + 0.3f));
		if (sub != null) {
			Draw.label(g, text, cx, cy - r * 0.18f, textColor);
			Draw.smallLabel(g, sub, cx, cy + r * 0.42f, textColor);
		} else {
			Draw.label(g, text, cx, cy, textColor);
		}
	}
}
