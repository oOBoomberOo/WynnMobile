package dev.wynnmobile.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenInvoker {
	//? if >=26.4 {
	/*// 26.4: slots are widgets; the hovered one follows the pointer.
	@Invoker("getHoveredSlot")
	net.minecraft.client.gui.components.inventory.SlotWidget wynnmobile$getHoveredSlotWidget();
	*///?} else {
	@Invoker("getHoveredSlot")
	Slot wynnmobile$getHoveredSlot(double x, double y);

	@Invoker("slotClicked")
	void wynnmobile$slotClicked(Slot slot, int index, int button, ClickType type);
	//?}
}
