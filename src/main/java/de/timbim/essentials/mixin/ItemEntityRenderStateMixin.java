package de.timbim.essentials.mixin;

import de.timbim.essentials.DroppedScale;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements DroppedScale {
	@Unique
	private float timbim$scale = 1.0f;

	@Override
	public float timbim$getScale() {
		return timbim$scale;
	}

	@Override
	public void timbim$setScale(float scale) {
		timbim$scale = scale;
	}
}
