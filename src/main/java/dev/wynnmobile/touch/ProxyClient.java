package dev.wynnmobile.touch;

import dev.wynnmobile.Platform;
import dev.wynnmobile.WynnMobile;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Client for the TouchController launcher proxy protocol that Amethyst and Zalith Launcher speak.
 * Frames are a 1-byte length followed by a payload: a big-endian int32 type, then fields.
 */
public final class ProxyClient {
	public static final int ADD_POINTER = 1, REMOVE_POINTER = 2, CLEAR_POINTER = 3, VIBRATE = 4,
		CAPABILITY = 5, LARGE_MESSAGE = 6, KEYBOARD_SHOW = 8, INITIALIZE = 10;

	/** Why multi-touch is not available, for the on-screen warning; null when fine. */
	public static volatile String lastProblem = "Connecting to " + Platform.launcherName() + "'s multi-touch channel...";

	private final Queue<TouchEvent> events = new ConcurrentLinkedQueue<>();
	private final Set<String> capabilities = Collections.synchronizedSet(new HashSet<>());
	private final Transport transport;
	private volatile boolean connected;

	/** Abstracted so the protocol can be tested without the native library. */
	public interface Transport {
		int read(byte[] buf, int off, int len);
		int write(byte[] buf, int off, int len);
		void close();
	}

	public ProxyClient(Transport transport) {
		this.transport = transport;
	}

	/** Connects to the launcher's socket named by TOUCH_CONTROLLER_PROXY_SOCKET. Returns null if unavailable. */
	public static ProxyClient connectFromEnvironment() {
		String name = System.getenv("TOUCH_CONTROLLER_PROXY_SOCKET");
		if (name == null || name.isEmpty()) {
			lastProblem = channelOffMessage();
			return null;
		}
		if (!NativeSocket.load()) {
			lastProblem = "The multi-touch helper could not load on this device (" + Platform.nativeArch() + "). Please report this.";
			return null;
		}
		int fd = NativeSocket.connect0(name.getBytes(StandardCharsets.UTF_8));
		if (fd < 0) {
			lastProblem = "Could not connect to " + Platform.launcherName() + "'s multi-touch channel (error " + (-fd) + "). Is the TouchController mod also installed? Remove it.";
			WynnMobile.LOGGER.warn("Could not connect to the launcher touch socket '{}' (errno {})", name, -fd);
			return null;
		}
		lastProblem = null;
		ProxyClient client = new ProxyClient(new Transport() {
			public int read(byte[] b, int o, int l) { return NativeSocket.read0(fd, b, o, l); }
			public int write(byte[] b, int o, int l) { return NativeSocket.write0(fd, b, o, l); }
			public void close() { NativeSocket.close0(fd); }
		});
		client.start();
		return client;
	}

	/**
	 * Each launcher decides differently whether to open the channel, and only at game start.
	 * Amethyst: a mods/*.jar whose file name contains "touchcontroller", or its Force enable switch.
	 * Zalith: an enabled mod whose Fabric mod ID is "touchcontroller" (it reads only the outer
	 * fabric.mod.json), which the all-versions jar has and the per-version jars do not.
	 */
	static String channelOffMessage() {
		if (Platform.isZalith()) {
			return "Zalith Launcher's multi-touch channel is off. Zalith only opens it for the all-versions jar "
				+ "(wynnmobile-touchcontroller-<version>.jar, without +mc in its name). Use that jar instead "
				+ "of a per-version one, check it is enabled in Zalith's mod list, then restart the game.";
		}
		if (Platform.isAmethyst()) {
			return "Amethyst's multi-touch channel is off. Rename the mod jar so its name contains "
				+ "'touchcontroller', or turn on Settings > Controls > Force enable TouchController, then restart the game.";
		}
		return "The launcher's multi-touch channel is off. In Amethyst, turn on Settings > Controls > Force enable "
			+ "TouchController. In Zalith Launcher, use the all-versions WynnMobile jar. Then restart the game.";
	}

	public void start() {
		connected = true;
		send(ByteBuffer.allocate(4).putInt(INITIALIZE).array());
		Thread t = new Thread(this::readLoop, "WynnMobile touch reader");
		t.setDaemon(true);
		t.start();
	}

	public boolean isConnected() { return connected; }

	public boolean hasCapability(String name) { return capabilities.contains(name); }

	public Queue<TouchEvent> events() { return events; }

	public void vibrate() {
		send(ByteBuffer.allocate(8).putInt(VIBRATE).putInt(0).array());
	}

	public void showKeyboard(boolean show) {
		if (!hasCapability("keyboard_show")) return;
		send(ByteBuffer.allocate(5).putInt(KEYBOARD_SHOW).put((byte) (show ? 1 : 0)).array());
	}

	private synchronized void send(byte[] payload) {
		if (!connected || payload.length > 255) return;
		byte[] frame = new byte[payload.length + 1];
		frame[0] = (byte) payload.length;
		System.arraycopy(payload, 0, frame, 1, payload.length);
		int off = 0;
		while (off < frame.length) {
			int n = transport.write(frame, off, frame.length - off);
			if (n == -4) continue; // EINTR
			if (n <= 0) { disconnect(); return; }
			off += n;
		}
	}

	private void readLoop() {
		byte[] buf = new byte[4096];
		int have = 0;
		while (connected) {
			int n = transport.read(buf, have, Math.min(1024, buf.length - have));
			if (n == -4) continue;
			if (n <= 0) break;
			have += n;
			int pos = 0;
			while (have - pos >= 1) {
				int len = buf[pos] & 0xFF;
				if (have - pos < 1 + len) break;
				if (len > 0) handle(ByteBuffer.wrap(buf, pos + 1, len).slice());
				pos += 1 + len;
			}
			System.arraycopy(buf, pos, buf, 0, have - pos);
			have -= pos;
		}
		disconnect();
	}

	void handle(ByteBuffer p) {
		if (p.remaining() < 4) return;
		int type = p.getInt();
		switch (type) {
			case ADD_POINTER -> {
				if (p.remaining() >= 12) events.add(new TouchEvent(TouchEvent.Type.DOWN_OR_MOVE, p.getInt(), p.getFloat(), p.getFloat()));
			}
			case REMOVE_POINTER -> {
				if (p.remaining() >= 4) events.add(new TouchEvent(TouchEvent.Type.UP, p.getInt(), 0, 0));
			}
			case CLEAR_POINTER -> events.add(new TouchEvent(TouchEvent.Type.CLEAR, 0, 0, 0));
			case CAPABILITY -> {
				if (p.remaining() < 1) return;
				int len = p.get() & 0xFF;
				if (p.remaining() < len + 1) return;
				byte[] name = new byte[len];
				p.get(name);
				boolean enabled = p.get() != 0;
				String s = new String(name, StandardCharsets.UTF_8);
				if (enabled) capabilities.add(s); else capabilities.remove(s);
			}
			default -> { /* ignore messages we do not use */ }
		}
	}

	public void disconnect() {
		if (!connected) return;
		lastProblem = "Lost the connection to " + Platform.launcherName() + "'s multi-touch channel. Reconnecting...";
		connected = false;
		transport.close();
		events.add(new TouchEvent(TouchEvent.Type.CLEAR, 0, 0, 0));
	}
}
