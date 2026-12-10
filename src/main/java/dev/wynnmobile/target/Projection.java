package dev.wynnmobile.target;

import dev.wynnmobile.mixin.GameRendererInvoker;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Maps between world positions and GUI-scaled screen positions using the current camera. */
public final class Projection {
	private static Vec3 pos = Vec3.ZERO;
	private static final Vector3f fwd = new Vector3f(), up = new Vector3f(), right = new Vector3f();
	private static float tanHalf = 1, aspect = 1, w = 1, h = 1;

	private Projection() {}

	public static void update() {
		Minecraft mc = Minecraft.getInstance();
		Camera cam = dev.wynnmobile.MC.camera();
		if (!cam.isInitialized()) return;
		pos = cam.position();
		Vector3fc f = cam.forwardVector(), u = cam.upVector(), l = cam.leftVector();
		fwd.set(f);
		up.set(u);
		right.set(l).negate();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		//? if >=26.1 {
		/*float fov = cam.getFov();
		*///?} else {
		float fov = ((GameRendererInvoker) mc.gameRenderer).wynnmobile$getFov(cam, partial, true);
		//?}
		tanHalf = (float) Math.tan(Math.toRadians(fov) / 2);
		w = mc.getWindow().getGuiScaledWidth();
		h = mc.getWindow().getGuiScaledHeight();
		aspect = (float) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
	}

	public static Vec3 cameraPos() { return pos; }

	/** Returns {screenX, screenY, depth}, or null when the point is behind the camera. */
	public static float[] project(Vec3 p) {
		float rx = (float) (p.x - pos.x), ry = (float) (p.y - pos.y), rz = (float) (p.z - pos.z);
		float z = rx * fwd.x + ry * fwd.y + rz * fwd.z;
		if (z <= 0.05f) return null;
		float x = (rx * right.x + ry * right.y + rz * right.z) / (z * tanHalf * aspect);
		float y = (rx * up.x + ry * up.y + rz * up.z) / (z * tanHalf);
		return new float[] {(x + 1) / 2 * w, (1 - y) / 2 * h, z};
	}

	/** Direction of the ray through a screen point. */
	public static Vec3 ray(float sx, float sy) {
		float nx = sx / w * 2 - 1, ny = 1 - sy / h * 2;
		float a = nx * tanHalf * aspect, b = ny * tanHalf;
		return new Vec3(fwd.x + right.x * a + up.x * b, fwd.y + right.y * a + up.y * b, fwd.z + right.z * a + up.z * b).normalize();
	}

	/** Direction from the screen centre toward a point, as a clockwise angle from up (radians). */
	public static float screenAngle(Vec3 p) {
		float rx = (float) (p.x - pos.x), ry = (float) (p.y - pos.y), rz = (float) (p.z - pos.z);
		float x = rx * right.x + ry * right.y + rz * right.z;
		float y = rx * up.x + ry * up.y + rz * up.z;
		float z = rx * fwd.x + ry * fwd.y + rz * fwd.z;
		if (z < 0 && Math.abs(x) < 0.01f) x = 0.01f;
		return (float) Math.atan2(x, z < 0 ? -Math.abs(y) - 1 : y);
	}
}
