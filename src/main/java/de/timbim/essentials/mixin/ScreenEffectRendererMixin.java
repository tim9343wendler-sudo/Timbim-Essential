package de.timbim.essentials.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import de.timbim.essentials.Config;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feuer auf dem Bildschirm kleiner machen oder ausblenden. */
@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectRendererMixin {
	@Inject(method = "submitFire", at = @At("HEAD"), cancellable = true, require = 0)
	private static void timbim$start(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
		if (Config.data.screenFire == 2) {
			ci.cancel();
			return;
		}
		poseStack.pushPose();
		if (Config.data.screenFire == 1) poseStack.translate(0.0f, -0.3f, 0.0f);
	}

	@Inject(method = "submitFire", at = @At("RETURN"), require = 0)
	private static void timbim$end(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
		if (Config.data.screenFire != 2) poseStack.popPose();
	}
}
