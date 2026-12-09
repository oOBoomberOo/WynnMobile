package dev.wynnmobile.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
	@Accessor("clickCount")
	int wynnmobile$getClickCount();

	@Accessor("clickCount")
	void wynnmobile$setClickCount(int count);
}
