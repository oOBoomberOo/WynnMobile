package dev.wynnmobile.control;

/** One finger on the screen, in GUI-scaled coordinates. */
public final class Pointer {
	public final int id;
	public float x, y, startX, startY, lastX, lastY;
	public final long downAt = System.currentTimeMillis();
	public Object owner;
	public boolean moved;

	public Pointer(int id, float x, float y) {
		this.id = id;
		this.x = this.startX = this.lastX = x;
		this.y = this.startY = this.lastY = y;
	}

	public boolean isTap() {
		return !moved && System.currentTimeMillis() - downAt < 300;
	}
}
