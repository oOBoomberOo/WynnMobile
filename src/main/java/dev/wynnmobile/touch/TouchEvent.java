package dev.wynnmobile.touch;

/** A pointer event in normalised (0..1) window coordinates. */
public record TouchEvent(Type type, int id, float x, float y) {
	public enum Type { DOWN_OR_MOVE, UP, CLEAR }
}
