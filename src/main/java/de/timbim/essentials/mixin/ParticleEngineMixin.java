package de.timbim.essentials.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.timbim.essentials.Config;
import de.timbim.essentials.Skins;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Blendet Partikel aus. Das Partikel wird erzeugt, aber nicht angezeigt, weil manche
 * Stellen im Spiel (z. B. Feuerwerk) das erzeugte Objekt noch brauchen.
 */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
	@Unique
	private Particle timbim$blocked;

	@Inject(method = "makeParticle", at = @At("RETURN"), require = 0)
	private void timbim$check(CallbackInfoReturnable<Particle> cir, @Local(argsOnly = true) ParticleOptions options) {
		ParticleType<?> type = options.getType();
		boolean explosion = !Config.data.explosions && (type == ParticleTypes.EXPLOSION
				|| type == ParticleTypes.EXPLOSION_EMITTER || type == ParticleTypes.POOF
				|| type == ParticleTypes.SMOKE || type == ParticleTypes.LARGE_SMOKE);
		boolean fireSmoke = type == ParticleTypes.LARGE_SMOKE && Skins.isActive(Skins.LOW_FIRE);
		if (explosion || fireSmoke) timbim$blocked = cir.getReturnValue();
	}

	@Inject(method = "add", at = @At("HEAD"), cancellable = true, require = 0)
	private void timbim$hide(Particle particle, CallbackInfo ci) {
		if (!Config.data.particles || (particle != null && particle == timbim$blocked)) {
			ci.cancel();
		}
	}
}
