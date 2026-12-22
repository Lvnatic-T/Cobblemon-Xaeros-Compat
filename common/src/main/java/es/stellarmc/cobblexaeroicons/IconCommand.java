package es.stellarmc.cobblexaeroicons;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import xaero.hud.minimap.radar.icon.definition.form.RadarIconForm;
import xaero.hud.minimap.radar.icon.definition.form.sprite.RadarIconSpriteForm;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class IconCommand {
	private IconCommand() {
	}

	public static <S> void register(CommandDispatcher<S> dispatcher, BiConsumer<S, Component> feedback) {
		dispatcher.register(LiteralArgumentBuilder.<S>literal(CobbleXaeroIcons.MOD_ID)
			.then(LiteralArgumentBuilder.<S>literal("variants")
				.executes(ctx -> variants(message -> feedback.accept(ctx.getSource(), message), 32))
				.then(RequiredArgumentBuilder.<S, Integer>argument("radius", IntegerArgumentType.integer(1, 256))
					.executes(ctx -> variants(message -> feedback.accept(ctx.getSource(), message),
						IntegerArgumentType.getInteger(ctx, "radius"))))));
	}

	public static List<String> nearby(int radius) {
		List<String> lines = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			return lines;
		}
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (!(entity instanceof PokemonEntity pokemon) || pokemon.distanceTo(mc.player) > radius) {
				continue;
			}
			EntityRenderer<?> renderer = mc.getEntityRenderDispatcher().getRenderer(pokemon);
			String id = PokemonTextures.keyOf(pokemon, renderer).toString();
			RadarIconForm form = IconMappings.findOrDefault(id);
			String key = IconMappings.matchedKey(id);
			lines.add(pokemon.getPokemon().getSpecies().getName() + " -> " + id
				+ " => " + describe(form) + " [key: " + key + " @ " + IconMappings.sourceOf(key) + "]");
		}
		return lines;
	}

	private static int variants(Consumer<Component> feedback, int radius) {
		List<String> lines = nearby(radius);
		if (lines.isEmpty()) {
			feedback.accept(Component.literal("No Pokemon within " + radius + " blocks").withStyle(ChatFormatting.YELLOW));
			return 0;
		}
		for (String line : lines) {
			feedback.accept(Component.literal(line));
			CobbleXaeroIcons.LOGGER.info(line);
		}
		return lines.size();
	}

	public static String describe(RadarIconForm form) {
		if (form == null) {
			return "none";
		}
		String type = form.getType().getId();
		if (form instanceof RadarIconSpriteForm sprite) {
			return type + ":" + sprite.getSpriteLocation();
		}
		return type;
	}
}
