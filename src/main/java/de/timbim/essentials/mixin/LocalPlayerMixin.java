package de.timbim.essentials.mixin;

import de.timbim.essentials.Config;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zweite Sicherung für die Drop-Taste, direkt beim Wegwerfen. */
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
	@Inject(method = "drop", at = @At("HEAD"), cancellable = true, require = 0)
	private void timbim$protect(CallbackInfoReturnable<Boolean> cir) {
		if (Config.isProtected(((LocalPlayer) (Object) this).getMainHandItem())) {
			cir.setReturnValue(false);
		}
	}
}
