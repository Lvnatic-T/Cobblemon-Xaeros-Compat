package es.stellarmc.cobblexaeroicons.mixin;

import es.stellarmc.cobblexaeroicons.IconMappings;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.hud.minimap.radar.icon.definition.RadarIconDefinition;
import xaero.hud.minimap.radar.icon.definition.form.RadarIconForm;

@Mixin(value = RadarIconDefinition.class, remap = false)
public abstract class IconLookupMixin {
	@Shadow
	private ResourceLocation entityId;

	@Inject(method = "getVariantForm", at = @At("HEAD"), cancellable = true)
	private void cxi$lookup(String variantId, CallbackInfoReturnable<RadarIconForm> cir) {
		if (!IconMappings.POKEMON.equals(this.entityId)) {
			return;
		}
		RadarIconForm form = IconMappings.find((RadarIconDefinition) (Object) this, variantId);
		if (form != null) {
			cir.setReturnValue(form);
		}
	}
}
