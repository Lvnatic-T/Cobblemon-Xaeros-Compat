package es.stellarmc.cobblexaeroicons.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import es.stellarmc.cobblexaeroicons.PokemonTextures;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.hud.minimap.radar.icon.cache.id.variant.RadarIconVariantHandler;
import xaero.hud.minimap.radar.icon.definition.RadarIconDefinition;

@Mixin(value = RadarIconVariantHandler.class, remap = false)
public abstract class IconVariantMixin {
	@Inject(method = "getEntityVariant", at = @At("HEAD"), cancellable = true)
	private <T extends Entity> void cxi$variant(RadarIconDefinition definition, T entity,
			EntityRenderer<? super T> renderer, CallbackInfoReturnable<Object> cir) {
		if (entity instanceof PokemonEntity pokemon) {
			cir.setReturnValue(PokemonTextures.keyOf(pokemon, renderer));
		}
	}
}
