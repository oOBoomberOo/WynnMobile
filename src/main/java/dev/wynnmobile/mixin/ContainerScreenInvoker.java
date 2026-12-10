package dev.wynnmobile.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenInvoker {
	//? if >=26.4 {
	/*// 26.4: slots are widgets in slot groups.
	@Accessor("slotGroups")
	java.util.List<net.minecraft.client.gui.components.inventory.SlotGroup> wynnmobile$slotGroups();

	@Invoker("slotClicked")
	void wynnmobile$slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ClickType type);
	*///?} else {
	@Invoker("slotClicked")
	void wynnmobile$slotClicked(Slot slot, int index, int button, ClickType type);
	//?}

	@Accessor("leftPos")
	int wynnmobile$leftPos();

	@Accessor("topPos")
	int wynnmobile$topPos();

	@Accessor("imageWidth")
	int wynnmobile$imageWidth();

	@Accessor("imageHeight")
	int wynnmobile$imageHeight();
}
