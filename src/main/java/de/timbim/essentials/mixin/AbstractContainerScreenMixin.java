package de.timbim.essentials.mixin;

import de.timbim.essentials.Config;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drop-Schutz im Inventar: Q auf einem Slot und Rauswerfen neben das Fenster. */
@Mixin(AbstractContainerScreen.class)
public class AbstractContainerScreenMixin {
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void timbim$protect(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (input == ContainerInput.THROW && slot != null && Config.isProtected(slot.getItem())) {
			ci.cancel();
		} else if (input == ContainerInput.PICKUP && slotId == -999
				&& Config.isProtected(mc.player.containerMenu.getCarried())) {
			ci.cancel();
		}
	}
}
