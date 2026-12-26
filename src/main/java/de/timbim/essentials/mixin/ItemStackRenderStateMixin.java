package de.timbim.essentials.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import de.timbim.essentials.RenderContext;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skaliert das Hand-Item um seine eigene Mitte. */
@Mixin(ItemStackRenderState.class)
public class ItemStackRenderStateMixin {
	@Inject(method = "submit", at = @At("HEAD"))
	private void timbim$start(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
		float scale = RenderContext.handScale;
		poseStack.pushPose();
		poseStack.scale(scale, scale, scale);
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void timbim$end(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
		poseStack.popPose();
	}
}
