package dev.wynnmobile;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wynnmobile.camera.ActionCamera;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.TouchHud;
import dev.wynnmobile.gui.GuiHelpers;
import dev.wynnmobile.target.Targeting;
import dev.wynnmobile.touch.ProxyClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//? if >=1.21.6 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//?}
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WynnMobile implements ClientModInitializer {
	public static final String MOD_ID = "wynnmobile";
	public static final Logger LOGGER = LoggerFactory.getLogger("WynnMobile");

	private static ProxyClient proxy;
	private static long nextConnectAttempt;
	private static Boolean runtimeOverride;
	private static KeyMapping toggleKey;

	@Override
	public void onInitializeClient() {
		WMConfig.load();
		// Development check: apply every mixin now, so a hook that does not fit this Minecraft version
		// fails at start-up instead of the first time its class is used.
		if (System.getProperty("wynnmobile.auditMixins") != null) {
			org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
			LOGGER.info("WynnMobile mixin audit finished");
		}
		LOGGER.info("WynnMobile loaded (android={}, launcher={}, touch active={})", Platform.isAndroid(), Platform.launcherName(), isActive());

		//? if >=1.21.9 {
		KeyMapping.Category category = KeyMapping.Category.MISC;
		//?} else {
		/*String category = "key.categories.misc";
		*///?}
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.wynnmobile.toggle", InputConstants.KEY_F8, category));

		//? if >=26.4 {
		/*HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "touch_controls"), graphics -> TouchHud.render(graphics));
		*///?} else if >=1.21.6 {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "touch_controls"), (graphics, delta) -> TouchHud.render(graphics));
		//?} else {
		/*net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((graphics, delta) -> TouchHud.render(graphics));
		*///?}
		ClientTickEvents.END_CLIENT_TICK.register(WynnMobile::tick);
		GuiHelpers.register();
		dev.wynnmobile.gui.MenuDrag.register();
	}

	/** Touch controls are on: forced on, or automatic and running on an Android launcher. */
	public static boolean isActive() {
		if (runtimeOverride != null) return runtimeOverride;
		WMConfig.Mode mode = WMConfig.get().touchMode;
		// On a phone, "off" would hide every button including the settings gear, with no keyboard
		// to press F8. The mod is only installed there to be used, so it is always on.
		if (Platform.isAndroid()) return true;
		return mode == WMConfig.Mode.ON || (mode == WMConfig.Mode.AUTO && Platform.isAndroid());
	}

	public static ProxyClient proxy() {
		return proxy;
	}

	private static void tick(Minecraft mc) {
		while (toggleKey.consumeClick()) {
			runtimeOverride = !isActive();
			if (!runtimeOverride) {
				TouchHud.clear();
				if (dev.wynnmobile.MC.screen() == null) mc.mouseHandler.grabMouse();
			}
		}

		boolean active = isActive();
		if (active) {
			long now = System.currentTimeMillis();
			if ((proxy == null || !proxy.isConnected()) && now >= nextConnectAttempt && Platform.isAndroid()) {
				nextConnectAttempt = now + 10_000;
				proxy = ProxyClient.connectFromEnvironment();
				if (proxy != null) LOGGER.info("Connected to the launcher's multi-touch channel");
			}
			// Keep the cursor free in-game so the launcher sends absolute touches, not camera turns.
			if (mc.mouseHandler.isMouseGrabbed()) mc.mouseHandler.releaseMouse();
		}

		TouchHud.tick();
		ActionCamera.tick();
		Targeting.tick();
		dev.wynnmobile.target.AimOutline.tick();
	}
}
