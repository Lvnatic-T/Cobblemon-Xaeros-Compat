package es.stellarmc.cobblexaeroicons.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import xaero.hud.minimap.radar.icon.definition.RadarIconDefinition;
import xaero.hud.minimap.radar.icon.definition.form.RadarIconForm;

import java.util.HashMap;

@Mixin(value = RadarIconDefinition.class, remap = false)
public interface IconDefinitionAccess {
	@Accessor("variantForms")
	HashMap<String, RadarIconForm> cxi$forms();

	@Invoker("constructForm")
	RadarIconForm cxi$readForm(String value);
}
