package de.timbim.essentials.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import de.timbim.essentials.Config;
import de.timbim.essentials.DroppedScale;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Größe der Items, die auf dem Boden liegen. */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
	// volle Signaturen, damit nicht zusätzlich die Brückenmethoden getroffen werden
	private static final String EXTRACT = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;"
			+ "Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V";
	private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;"
			+ "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
			+ "Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

	@Inject(method = EXTRACT, at = @At("RETURN"), require = 0)
	private void timbim$remember(CallbackInfo ci, @Local(argsOnly = true) ItemEntity entity,
			@Local(argsOnly = true) ItemEntityRenderState state) {
		((DroppedScale) state).timbim$setScale(Config.droppedScale(entity.getItem()));
	}

	@Inject(method = SUBMIT, at = @At("HEAD"), require = 0)
	private void timbim$start(CallbackInfo ci, @Local(argsOnly = true) ItemEntityRenderState state,
			@Local(argsOnly = true) PoseStack poseStack) {
		float scale = ((DroppedScale) state).timbim$getScale();
		poseStack.pushPose();
		poseStack.scale(scale, scale, scale);
	}

	@Inject(method = SUBMIT, at = @At("RETURN"), require = 0)
	private void timbim$end(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
		poseStack.popPose();
	}
}
