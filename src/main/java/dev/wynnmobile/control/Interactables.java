package dev.wynnmobile.control;

import dev.wynnmobile.WynnMobile;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Which blocks do something on right-click: those whose class has its own empty-hand use
 * (BlockBehaviour.useWithoutItem: doors, fence gates, trapdoors, levers, buttons, chests...).
 * The method is found by its parameter types, so it works with any mappings.
 */
public final class Interactables {
	private static final Map<Class<?>, Boolean> cache = new ConcurrentHashMap<>();
	private static Method useWithoutItem;
	private static boolean looked;

	private Interactables() {}

	public static boolean reactsToUse(Block block) {
		Method base = base();
		if (base == null) return false;
		return cache.computeIfAbsent(block.getClass(), c -> overrides(c, base));
	}

	private static boolean overrides(Class<?> c, Method base) {
		for (Class<?> k = c; k != null && k != BlockBehaviour.class; k = k.getSuperclass()) {
			try {
				k.getDeclaredMethod(base.getName(), base.getParameterTypes());
				return true;
			} catch (NoSuchMethodException ignored) {
				// keep looking up
			}
		}
		return false;
	}

	private static Method base() {
		if (looked) return useWithoutItem;
		looked = true;
		for (Method m : BlockBehaviour.class.getDeclaredMethods()) {
			Class<?>[] p = m.getParameterTypes();
			if (Modifier.isStatic(m.getModifiers()) || p.length != 5 || !InteractionResult.class.isAssignableFrom(m.getReturnType())) continue;
			if (p[0] == BlockState.class && p[1] == Level.class && p[2] == BlockPos.class && p[3] == Player.class && p[4] == BlockHitResult.class) {
				useWithoutItem = m;
				break;
			}
		}
		if (useWithoutItem == null) WynnMobile.LOGGER.warn("Block use method not found; Use shows only for containers");
		return useWithoutItem;
	}
}
