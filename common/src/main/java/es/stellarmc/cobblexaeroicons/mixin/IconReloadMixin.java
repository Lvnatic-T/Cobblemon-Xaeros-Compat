package es.stellarmc.cobblexaeroicons.mixin;

import es.stellarmc.cobblexaeroicons.IconMappings;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.hud.minimap.radar.icon.definition.RadarIconDefinition;
import xaero.hud.minimap.radar.icon.definition.RadarIconDefinitionReloader;

import java.util.Map;

@Mixin(value = RadarIconDefinitionReloader.class, remap = false)
public abstract class IconReloadMixin {
	@Inject(method = "reloadResources", at = @At("TAIL"))
	private void cxi$reload(Map<ResourceLocation, RadarIconDefinition> definitions, CallbackInfo ci) {
		IconMappings.reload(definitions);
	}
}
