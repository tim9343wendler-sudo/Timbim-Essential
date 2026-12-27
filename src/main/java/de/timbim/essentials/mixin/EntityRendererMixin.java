package de.timbim.essentials.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.timbim.essentials.Config;
import de.timbim.essentials.Hud;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ping hinter dem Namen anderer Spieler. */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
	@Inject(method = "extractRenderState", at = @At("RETURN"), require = 0)
	private void timbim$ping(CallbackInfo ci, @Local(argsOnly = true) Entity entity,
			@Local(argsOnly = true) EntityRenderState state) {
		if (!Config.data.enemyPing || !(entity instanceof Player) || state.nameTag == null) return;
		String tag = Hud.pingTag(entity.getUUID());
		if (tag != null) state.nameTag = state.nameTag.copy().append(Component.literal(tag));
	}
}
