package de.timbim.essentials.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.timbim.essentials.Config;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Größe der Items in der Hotbar, um die Mitte des Slots skaliert. */
@Mixin(Hud.class)
public class HudMixin {
	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void timbim$scaleStart(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics,
			@Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true, ordinal = 0) int x,
			@Local(argsOnly = true, ordinal = 1) int y) {
		float scale = stack.isEmpty() ? 1.0f : Config.hotbarScale(stack);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + 8, y + 8);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-x - 8, -y - 8);
	}

	@Inject(method = "extractSlot", at = @At("RETURN"))
	private void timbim$scaleEnd(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		graphics.pose().popMatrix();
	}
}
