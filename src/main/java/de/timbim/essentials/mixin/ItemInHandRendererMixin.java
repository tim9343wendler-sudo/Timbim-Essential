package de.timbim.essentials.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.timbim.essentials.Config;
import de.timbim.essentials.RenderContext;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Markiert, dass gerade ein Item in der eigenen Hand gezeichnet wird. */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void timbim$start(CallbackInfo ci, @Local(argsOnly = true) ItemStack stack) {
		RenderContext.handScale = stack.isEmpty() ? 1.0f : Config.handScale(stack);
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void timbim$end(CallbackInfo ci) {
		RenderContext.handScale = 1.0f;
	}
}
