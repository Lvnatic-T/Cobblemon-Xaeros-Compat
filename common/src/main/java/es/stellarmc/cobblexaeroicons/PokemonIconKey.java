package es.stellarmc.cobblexaeroicons;

import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Immutable cache key identifying a Pokemon's visual variant and runtime state for Xaero radar icons.
 *
 * <p>Keys serialize into the canonical format
 * {@code <baseTexture>[%<layerTexture>...][#<aspect>...][@<state>...]}.
 */
public final class PokemonIconKey {
	/** Separator used between the base texture and each additional model layer texture. */
	public static final char SEPARATOR = '%';

	/** Separator introducing the comma-delimited list of active Cobblemon aspects. */
	public static final char ASPECT_SEPARATOR = '#';

	/** Separator introducing the comma-delimited list of active entity runtime states. */
	public static final char STATE_SEPARATOR = '@';

	private final ResourceLocation speciesId;
	private final ResourceLocation baseTexture;
	private final List<ResourceLocation> layerTextures;
	private final Set<String> aspects;
	private final Set<String> states;
	private final String textureKey;
	private final String serializedKey;
	private final int cachedHash;

	/**
	 * Creates an icon key from only a base texture and its active layer textures.
	 *
	 * @param baseTexture base entity texture location, or {@code null} to fall back to {@code "default"}
	 * @param layerTextures active model layer textures applied on top of the base texture
	 */
	public PokemonIconKey(ResourceLocation baseTexture, List<ResourceLocation> layerTextures) {
		this(null, baseTexture, layerTextures, Collections.emptySet(), Collections.emptySet());
	}

	/**
	 * Creates an icon key with species, textures, and Cobblemon aspects, without runtime states.
	 *
	 * @param speciesId resource identifier of the Pokemon species, if available
	 * @param baseTexture base entity texture location, or {@code null} to fall back to {@code "default"}
	 * @param layerTextures active model layer textures applied on top of the base texture
	 * @param aspects active Cobblemon aspects on the Pokemon
	 */
	public PokemonIconKey(
		ResourceLocation speciesId,
		ResourceLocation baseTexture,
		List<ResourceLocation> layerTextures,
		Set<String> aspects
	) {
		this(speciesId, baseTexture, layerTextures, aspects, Collections.emptySet());
	}

	/**
	 * Creates a complete icon key including species, textures, aspects, and entity runtime states.
	 *
	 * @param speciesId resource identifier of the Pokemon species, if available
	 * @param baseTexture base entity texture location, or {@code null} to fall back to {@code "default"}
	 * @param layerTextures active model layer textures applied on top of the base texture
	 * @param aspects active Cobblemon aspects on the Pokemon
	 * @param states active runtime states of the entity (such as {@code in_battle}, {@code flying}, or {@code riding})
	 */
	public PokemonIconKey(
		ResourceLocation speciesId,
		ResourceLocation baseTexture,
		List<ResourceLocation> layerTextures,
		Set<String> aspects,
		Set<String> states
	) {
		this.speciesId = speciesId;
		this.baseTexture = baseTexture;
		this.layerTextures = List.copyOf(layerTextures);
		this.aspects = normalizeValues(aspects);
		this.states = normalizeValues(states);

		StringBuilder keyBuilder = new StringBuilder(baseTexture == null ? "default" : baseTexture.toString());
		for (ResourceLocation layerTexture : this.layerTextures) {
			keyBuilder.append(SEPARATOR).append(layerTexture);
		}
		this.textureKey = keyBuilder.toString();

		appendTagSection(keyBuilder, ASPECT_SEPARATOR, this.aspects);
		appendTagSection(keyBuilder, STATE_SEPARATOR, this.states);

		this.serializedKey = keyBuilder.toString();
		this.cachedHash = this.serializedKey.hashCode();
	}

	/**
	 * Trims, lowercases, deduplicates, and sorts a set of tag values into an immutable set.
	 *
	 * @param values raw aspect or state values
	 * @return normalized immutable set of non-blank lowercase values
	 */
	private static Set<String> normalizeValues(Set<String> values) {
		if (values == null || values.isEmpty()) {
			return Collections.emptySet();
		}
		if (values.size() == 1) {
			String singleValue = values.iterator().next();
			if (singleValue == null || singleValue.isBlank()) {
				return Collections.emptySet();
			}
			String normalized = singleValue.trim().toLowerCase(Locale.ROOT);
			return normalized.equals(singleValue) ? Set.copyOf(values) : Set.of(normalized);
		}
		Set<String> normalizedValues = new TreeSet<>();
		for (String value : values) {
			if (value != null && !value.isBlank()) {
				normalizedValues.add(value.trim().toLowerCase(Locale.ROOT));
			}
		}
		return normalizedValues.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(normalizedValues);
	}

	/**
	 * Appends a separator and comma-joined tag values to the serialized key builder if non-empty.
	 *
	 * @param keyBuilder target string builder
	 * @param separator section delimiter character
	 * @param values normalized values to append
	 */
	private static void appendTagSection(StringBuilder keyBuilder, char separator, Set<String> values) {
		if (values.isEmpty()) {
			return;
		}
		keyBuilder.append(separator);
		boolean isFirst = true;
		for (String value : values) {
			if (!isFirst) {
				keyBuilder.append(',');
			}
			keyBuilder.append(value);
			isFirst = false;
		}
	}

	/**
	 * Returns the Pokemon species identifier associated with this key, if known.
	 *
	 * @return species resource location or {@code null}
	 */
	public ResourceLocation getSpecies() {
		return speciesId;
	}

	/**
	 * Returns the base entity texture location.
	 *
	 * @return base texture resource location or {@code null}
	 */
	public ResourceLocation getBase() {
		return baseTexture;
	}

	/**
	 * Returns the immutable list of active model layer textures.
	 *
	 * @return layer texture locations
	 */
	public List<ResourceLocation> getLayers() {
		return layerTextures;
	}

	/**
	 * Returns the normalized immutable set of active Cobblemon aspects.
	 *
	 * @return active aspects in lowercase
	 */
	public Set<String> getAspects() {
		return aspects;
	}

	/**
	 * Checks whether this key contains the given Cobblemon aspect, ignoring case and surrounding whitespace.
	 *
	 * @param aspect aspect name to test
	 * @return {@code true} if the aspect is present
	 */
	public boolean hasAspect(String aspect) {
		return aspect != null && aspects.contains(aspect.trim().toLowerCase(Locale.ROOT));
	}

	/**
	 * Returns the normalized immutable set of active entity runtime states.
	 *
	 * @return active runtime states in lowercase
	 */
	public Set<String> getStates() {
		return states;
	}

	/**
	 * Checks whether this key contains the given runtime state, ignoring case and surrounding whitespace.
	 *
	 * @param state state name to test
	 * @return {@code true} if the state is present
	 */
	public boolean hasState(String state) {
		return state != null && states.contains(state.trim().toLowerCase(Locale.ROOT));
	}

	/**
	 * Returns only the texture portion of the key (base texture plus layers), excluding aspects and states.
	 *
	 * @return serialized texture key
	 */
	public String getTextureKey() {
		return textureKey;
	}

	/**
	 * Returns the full canonical string representation of this key.
	 *
	 * @return serialized key string
	 */
	@Override
	public String toString() {
		return serializedKey;
	}

	/**
	 * Returns the precomputed hash code of the serialized key.
	 *
	 * @return key hash code
	 */
	@Override
	public int hashCode() {
		return cachedHash;
	}

	/**
	 * Compares two icon keys by their canonical serialized representation.
	 *
	 * @param otherObject object to compare with
	 * @return {@code true} if both objects represent the same icon key
	 */
	@Override
	public boolean equals(Object otherObject) {
		if (this == otherObject) {
			return true;
		}
		if (!(otherObject instanceof PokemonIconKey otherKey)) {
			return false;
		}
		return serializedKey.equals(otherKey.serializedKey);
	}
}
