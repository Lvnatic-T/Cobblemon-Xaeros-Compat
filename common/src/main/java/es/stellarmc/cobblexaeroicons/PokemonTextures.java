package es.stellarmc.cobblexaeroicons;

import com.cobblemon.mod.common.client.render.AnimatedModelTextureSupplier;
import com.cobblemon.mod.common.client.render.ModelLayer;
import com.cobblemon.mod.common.client.render.ModelTextureSupplier;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.WeakHashMap;

/**
 * Extracts textures, model layers, aspects, and runtime entity states from client-side {@link PokemonEntity}
 * instances to build cached {@link PokemonIconKey} objects for radar icon lookups.
 */
public final class PokemonTextures {
	/** State tag emitted when a Pokemon entity is actively participating in a battle. */
	public static final String STATE_IN_BATTLE = "in_battle";

	/** State tag emitted when a Pokemon entity is flying, hovering, or gliding. */
	public static final String STATE_FLYING = "flying";

	/** State tag emitted when a Pokemon entity is in water without being fully submerged. */
	public static final String STATE_IN_WATER = "in_water";

	/** State tag emitted when a Pokemon entity is submerged underwater. */
	public static final String STATE_UNDERWATER = "underwater";

	/** State tag emitted when a Pokemon entity is currently being ridden by a living rider. */
	public static final String STATE_RIDING = "riding";

	private static final int FLAG_IN_BATTLE = 1;
	private static final int FLAG_FLYING = 1 << 1;
	private static final int FLAG_IN_WATER = 1 << 2;
	private static final int FLAG_UNDERWATER = 1 << 3;
	private static final int FLAG_RIDING = 1 << 4;
	private static final int STATE_FLAG_COMBINATIONS = 1 << 5;

	@SuppressWarnings("unchecked")
	private static final Set<String>[] STATE_SETS_BY_FLAGS = new Set[STATE_FLAG_COMBINATIONS];
	private static final Map<PokemonEntity, EntityKeyCacheEntry> ENTITY_KEY_CACHE = new WeakHashMap<>();

	private static boolean layerErrorLogged;
	private static boolean baseErrorLogged;

	private record EntityKeyCacheEntry(int entityTickCount, int stateFlags, PokemonIconKey iconKey) {
	}

	private PokemonTextures() {
	}

	/**
	 * Clears the per-entity icon key cache. Should be called whenever resource packs are reloaded.
	 */
	public static void clearCache() {
		ENTITY_KEY_CACHE.clear();
	}

	/**
	 * Builds or retrieves a cached {@link PokemonIconKey} for the given Pokemon entity.
	 *
	 * <p>Results are cached per entity within the same game tick and runtime state bitmask to avoid
	 * redundant model layer queries and allocations across multiple render frames.
	 *
	 * @param pokemonEntity client-side Pokemon entity to inspect
	 * @param entityRenderer renderer responsible for resolving the entity's base texture
	 * @return icon key describing the entity's current textures, aspects, and runtime states
	 */
	@SuppressWarnings("unchecked")
	public static PokemonIconKey keyOf(PokemonEntity pokemonEntity, EntityRenderer<?> entityRenderer) {
		int stateFlags = computeStateFlags(pokemonEntity);
		int currentTick = pokemonEntity.tickCount;
		EntityKeyCacheEntry cachedEntry = ENTITY_KEY_CACHE.get(pokemonEntity);
		if (cachedEntry != null && cachedEntry.entityTickCount == currentTick && cachedEntry.stateFlags == stateFlags) {
			return cachedEntry.iconKey;
		}

		ResourceLocation baseTexture = null;
		try {
			baseTexture = ((EntityRenderer<Entity>) entityRenderer).getTextureLocation(pokemonEntity);
		} catch (Throwable exception) {
			if (!baseErrorLogged) {
				baseErrorLogged = true;
				CobbleXaeroIcons.LOGGER.error("Could not read the base texture of a Pokemon", exception);
			}
		}

		ResourceLocation speciesId = null;
		Set<String> aspects;
		Pokemon pokemon = pokemonEntity.getPokemon();
		if (pokemon != null) {
			if (pokemon.getSpecies() != null) {
				speciesId = pokemon.getSpecies().getResourceIdentifier();
			}
			aspects = pokemon.getAspects();
		} else {
			aspects = pokemonEntity.getAspects();
		}

		PokemonIconKey iconKey = new PokemonIconKey(
			speciesId,
			baseTexture,
			layersOf(pokemonEntity),
			aspects,
			stateSetForFlags(stateFlags)
		);
		ENTITY_KEY_CACHE.put(pokemonEntity, new EntityKeyCacheEntry(currentTick, stateFlags, iconKey));
		return iconKey;
	}

	/**
	 * Returns the active runtime state tags for the given Pokemon entity.
	 *
	 * @param pokemonEntity entity to inspect, or {@code null}
	 * @return immutable set of active runtime state tags, or an empty set if the entity is {@code null}
	 */
	public static Set<String> statesOf(PokemonEntity pokemonEntity) {
		if (pokemonEntity == null) {
			return Collections.emptySet();
		}
		return stateSetForFlags(computeStateFlags(pokemonEntity));
	}

	/**
	 * Packs the entity's battle, movement environment, and riding status into a compact bitmask.
	 *
	 * @param pokemonEntity entity to inspect
	 * @return bitmask combining active runtime state flags
	 */
	private static int computeStateFlags(PokemonEntity pokemonEntity) {
		int flags = 0;
		if (pokemonEntity.isBattling()) {
			flags |= FLAG_IN_BATTLE;
		}
		if (pokemonEntity.isUnderWater()) {
			flags |= FLAG_UNDERWATER;
		} else if (pokemonEntity.isInWater()) {
			flags |= FLAG_IN_WATER;
		} else if (isFlying(pokemonEntity)) {
			flags |= FLAG_FLYING;
		}
		if (pokemonEntity.hasRider()) {
			flags |= FLAG_RIDING;
		}
		return flags;
	}

	/**
	 * Determines whether a Pokemon entity is airborne via its Cobblemon flying behaviour flag
	 * or an aerial pose ({@link PoseType#FLY}, {@link PoseType#HOVER}, or {@link PoseType#GLIDE}).
	 *
	 * @param pokemonEntity entity to inspect
	 * @return {@code true} if the Pokemon is flying
	 */
	private static boolean isFlying(PokemonEntity pokemonEntity) {
		if (pokemonEntity.isFlying()) {
			return true;
		}
		PoseType currentPose = pokemonEntity.getCurrentPoseType();
		return currentPose == PoseType.FLY || currentPose == PoseType.HOVER || currentPose == PoseType.GLIDE;
	}

	/**
	 * Returns a cached immutable set of state tag names corresponding to the given state flag bitmask.
	 *
	 * @param stateFlags bitmask produced by {@link #computeStateFlags(PokemonEntity)}
	 * @return immutable set of active runtime state tags
	 */
	private static Set<String> stateSetForFlags(int stateFlags) {
		if (stateFlags == 0) {
			return Collections.emptySet();
		}
		Set<String> cachedStates = STATE_SETS_BY_FLAGS[stateFlags];
		if (cachedStates != null) {
			return cachedStates;
		}
		Set<String> activeStates = new TreeSet<>();
		if ((stateFlags & FLAG_IN_BATTLE) != 0) {
			activeStates.add(STATE_IN_BATTLE);
		}
		if ((stateFlags & FLAG_FLYING) != 0) {
			activeStates.add(STATE_FLYING);
		}
		if ((stateFlags & FLAG_IN_WATER) != 0) {
			activeStates.add(STATE_IN_WATER);
		}
		if ((stateFlags & FLAG_UNDERWATER) != 0) {
			activeStates.add(STATE_UNDERWATER);
		}
		if ((stateFlags & FLAG_RIDING) != 0) {
			activeStates.add(STATE_RIDING);
		}
		Set<String> immutableStates = Collections.unmodifiableSet(activeStates);
		STATE_SETS_BY_FLAGS[stateFlags] = immutableStates;
		return immutableStates;
	}

	/**
	 * Resolves the enabled model layer textures for a Pokemon entity.
	 *
	 * <p>Cosmetic spot layers (such as Spinda's {@code facespots} or textures under {@code /spots/})
	 * are intentionally skipped to prevent combinatorial icon cache explosion on the radar.
	 *
	 * @param pokemonEntity entity whose model layers should be queried
	 * @return list of active layer texture locations, or an empty list if none apply
	 */
	public static List<ResourceLocation> layersOf(PokemonEntity pokemonEntity) {
		List<ResourceLocation> layerTextures = null;
		try {
			if (!(pokemonEntity.getDelegate() instanceof PosableState posableState)) {
				return Collections.emptyList();
			}
			Pokemon pokemon = pokemonEntity.getPokemon();
			if (pokemon == null || pokemon.getSpecies() == null) {
				return Collections.emptyList();
			}
			ResourceLocation speciesId = pokemon.getSpecies().getResourceIdentifier();
			for (ModelLayer layer : VaryingModelRepository.INSTANCE.getLayers(speciesId, posableState)) {
				if (layer == null || !layer.getEnabled()) {
					continue;
				}
				if (containsIgnoreCase(layer.getName(), "spots")) {
					continue;
				}

				ModelTextureSupplier textureSupplier = layer.getTexture();
				if (textureSupplier == null) {
					continue;
				}
				ResourceLocation layerTexture;
				if (textureSupplier instanceof AnimatedModelTextureSupplier animatedSupplier
					&& !animatedSupplier.getFrames().isEmpty()) {
					layerTexture = animatedSupplier.getFrames().get(0);
				} else {
					layerTexture = textureSupplier.invoke(posableState);
				}
				if (layerTexture != null) {
					if (layerTexture.getPath().contains("/spots/")) {
						continue;
					}
					if (layerTextures == null) {
						layerTextures = new ArrayList<>(2);
					}
					layerTextures.add(layerTexture);
				}
			}
		} catch (Throwable exception) {
			if (!layerErrorLogged) {
				layerErrorLogged = true;
				CobbleXaeroIcons.LOGGER.error("Could not read the texture layers of a Pokemon", exception);
			}
		}
		return layerTextures == null ? Collections.emptyList() : layerTextures;
	}

	/**
	 * Performs an allocation-free case-insensitive substring check.
	 *
	 * @param source string to search within
	 * @param searchTerm substring to search for
	 * @return {@code true} if {@code source} contains {@code searchTerm} ignoring case
	 */
	private static boolean containsIgnoreCase(String source, String searchTerm) {
		if (source == null || searchTerm.isEmpty()) {
			return false;
		}
		int lastStartIndex = source.length() - searchTerm.length();
		for (int index = 0; index <= lastStartIndex; index++) {
			if (source.regionMatches(true, index, searchTerm, 0, searchTerm.length())) {
				return true;
			}
		}
		return false;
	}
}
