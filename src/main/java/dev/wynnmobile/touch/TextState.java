package dev.wynnmobile.touch;

/**
 * A text box's contents as the TouchController protocol describes it (UTF-16 indices): the text,
 * the selection (selLeft: the cursor is at its left end) and the keyboard's composing region.
 */
public record TextState(String text, int selStart, int selLen, boolean selLeft, int compStart, int compLen) {
	/** A box with the cursor at one spot and nothing selected or being composed. */
	public static TextState at(String text, int cursor) {
		return new TextState(text, cursor, 0, true, 0, 0);
	}

	public int cursor() { return selLeft ? selStart : selStart + selLen; }

	/** The other end of the selection. */
	public int anchor() { return selLeft ? selStart + selLen : selStart; }
}
