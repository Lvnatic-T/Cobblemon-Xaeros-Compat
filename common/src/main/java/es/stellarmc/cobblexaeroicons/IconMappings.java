package es.stellarmc.cobblexaeroicons;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import es.stellarmc.cobblexaeroicons.mixin.IconDefinitionAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import xaero.hud.minimap.radar.icon.definition.RadarIconDefinition;
import xaero.hud.minimap.radar.icon.definition.form.RadarIconForm;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Loads, indexes, and resolves Xaero radar icon mappings for Cobblemon Pokemon.
 *
 * <p>Mapping keys support optional aspect ({@code #aspect1,aspect2}) and runtime state
 * ({@code @in_battle}, {@code @flying}, {@code @in_water}, {@code @underwater}, {@code @riding})
 * qualifiers in any order on texture paths, layer paths, species identifiers, or {@code default}.
 */
public final class IconMappings {
	/** Entity identifier used by Cobblemon for Pokemon entities. */
	public static final ResourceLocation POKEMON = ResourceLocation.fromNamespaceAndPath("cobblemon", "pokemon");

	/** Resource directory scanned under the {@code xaerominimap} namespace for custom Pokemon icon JSON files. */
	public static final String DIRECTORY = "entity/icon/cobblemon";

	private static final Gson GSON = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create();
	private static final String FALLBACK_DEFINITION = "{\"variants\":{\"default\":\"model\"}}";
	private static final String POKEMON_TEXTURE_PREFIX = "textures/pokemon/";
	private static final int MAX_CACHE_ENTRIES = 4096;

	/**
	 * Parsed icon mapping rule linking a target path and optional aspect/state conditions to a Xaero icon form.
	 */
	public static final class MappedRule {
		/** Original unparsed key as declared in JSON. */
		public final String rawKey;

		/** Base target (texture path, layer path, species id, or {@code default}) without qualifiers. */
		public final String target;

		/** Lowercase Cobblemon aspects that must all be active for this rule to apply. */
		public final Set<String> requiredAspects;

		/** Lowercase entity runtime states that must all be active for this rule to apply. */
		public final Set<String> requiredStates;

		/** Xaero radar icon form rendered when this rule matches. */
		public final RadarIconForm form;

		/** Human-readable origin of the rule (file path and resource pack id). */
		public final String source;

		/**
		 * Creates a parsed mapping rule.
		 *
		 * @param rawKey original JSON key
		 * @param target base target path or species identifier
		 * @param requiredAspects aspects required for this rule to match
		 * @param requiredStates runtime states required for this rule to match
		 * @param form Xaero icon form to render
		 * @param source description of the file and resource pack that defined the rule
		 */
		public MappedRule(
			String rawKey,
			String target,
			Set<String> requiredAspects,
			Set<String> requiredStates,
			RadarIconForm form,
			String source
		) {
			this.rawKey = rawKey;
			this.target = target;
			this.requiredAspects = requiredAspects;
			this.requiredStates = requiredStates;
			this.form = form;
			this.source = source;
		}

		/**
		 * Checks whether the given active aspects and states satisfy all requirements of this rule.
		 *
		 * @param activeAspects active Cobblemon aspects on the entity
		 * @param activeStates active runtime states on the entity
		 * @return {@code true} if every required aspect and state is present
		 */
		public boolean matches(Set<String> activeAspects, Set<String> activeStates) {
			if (!requiredAspects.isEmpty()) {
				if (activeAspects == null || !activeAspects.containsAll(requiredAspects)) {
					return false;
				}
			}
			if (!requiredStates.isEmpty()) {
				if (activeStates == null || !activeStates.containsAll(requiredStates)) {
					return false;
				}
			}
			return true;
		}
	}

	private static final Map<String, RadarIconForm> EXACT_ICON_FORMS = new HashMap<>();
	private static final Map<String, String> RULE_SOURCES = new HashMap<>();
	private static final Map<String, List<MappedRule>> RULES_BY_TARGET = new HashMap<>();
	private static final Map<String, MatchedResult> RESOLUTION_CACHE = new HashMap<>();
	private static final MatchedResult UNMATCHED_RESULT = new MatchedResult(null, null);

	private static boolean hasAnyStateRules;
	private static boolean hasAnyAspectRules;
	private static RadarIconDefinition pokemonDefinition;

	private IconMappings() {
	}

	/**
	 * Reloads all Pokemon icon mappings after Xaero reloads its radar icon definitions.
	 *
	 * <p>If no native definition exists for {@link #POKEMON}, a minimal fallback definition is created
	 * and registered so custom mappings can still be resolved.
	 *
	 * @param definitions map of entity icon definitions maintained by Xaero's minimap
	 */
	public static void reload(Map<ResourceLocation, RadarIconDefinition> definitions) {
		RadarIconDefinition pokemonIconDefinition = definitions.get(POKEMON);
		if (pokemonIconDefinition == null) {
			pokemonIconDefinition = GSON.fromJson(FALLBACK_DEFINITION, RadarIconDefinition.class);
			pokemonIconDefinition.construct(POKEMON);
			definitions.put(POKEMON, pokemonIconDefinition);
		}
		pokemonDefinition = pokemonIconDefinition;
		loadFiles(pokemonIconDefinition);
	}

	/**
	 * Clears cached mappings, indexes native forms already present in {@code pokemon.json}, and loads
	 * all custom mapping JSON files from active resource packs under {@link #DIRECTORY}.
	 *
	 * @param pokemonIconDefinition Xaero icon definition for Cobblemon Pokemon
	 */
	private static void loadFiles(RadarIconDefinition pokemonIconDefinition) {
		EXACT_ICON_FORMS.clear();
		RULE_SOURCES.clear();
		RULES_BY_TARGET.clear();
		RESOLUTION_CACHE.clear();
		PokemonTextures.clearCache();
		hasAnyStateRules = false;
		hasAnyAspectRules = false;

		HashMap<String, RadarIconForm> nativeForms = ((IconDefinitionAccess) pokemonIconDefinition).cxi$forms();
		if (nativeForms != null) {
			for (Map.Entry<String, RadarIconForm> entry : nativeForms.entrySet()) {
				registerRule(entry.getKey(), entry.getValue(), "pokemon.json");
			}
		}

		ResourceManager resourceManager = Minecraft.getInstance().getResourceManager();
		Map<ResourceLocation, List<Resource>> resourceStacks = new LinkedHashMap<>(resourceManager.listResourceStacks(
			DIRECTORY,
			resourceId -> resourceId.getNamespace().equals("xaerominimap") && resourceId.getPath().endsWith(".json")
		));
		int loadedFileCount = 0;
		for (Map.Entry<ResourceLocation, List<Resource>> stackEntry : resourceStacks.entrySet()) {
			for (Resource resource : stackEntry.getValue()) {
				loadedFileCount++;
				try (BufferedReader reader = resource.openAsReader()) {
					JsonElement parsedElement = JsonParser.parseReader(reader);
					if (!parsedElement.isJsonObject()) {
						CobbleXaeroIcons.LOGGER.warn("Ignoring {} from {}: not a JSON object", stackEntry.getKey(), resource.sourcePackId());
						continue;
					}
					JsonObject rootObject = parsedElement.getAsJsonObject();
					JsonElement variantsElement = rootObject.get("variants");
					JsonObject variantsObject = variantsElement != null && variantsElement.isJsonObject()
						? variantsElement.getAsJsonObject()
						: rootObject;
					readEntries(pokemonIconDefinition, variantsObject, stackEntry.getKey() + " (" + resource.sourcePackId() + ")");
				} catch (Exception exception) {
					CobbleXaeroIcons.LOGGER.error("Failed to read {} from {}", stackEntry.getKey(), resource.sourcePackId(), exception);
				}
			}
		}
		CobbleXaeroIcons.LOGGER.info("Loaded {} Pokemon icon mapping(s) from {} file(s)", EXACT_ICON_FORMS.size(), loadedFileCount);
	}

	/**
	 * Parses each valid mapping entry from a JSON object and registers its corresponding icon rule.
	 * Keys starting with {@code "_"} are ignored so resource packs can include metadata fields.
	 *
	 * @param pokemonIconDefinition definition used to construct Xaero icon forms
	 * @param variantsObject JSON object mapping variant keys to Xaero icon specifications
	 * @param source description of the resource file and pack
	 */
	private static void readEntries(RadarIconDefinition pokemonIconDefinition, JsonObject variantsObject, String source) {
		for (Map.Entry<String, JsonElement> entry : variantsObject.entrySet()) {
			String mappingKey = entry.getKey();
			if (mappingKey.startsWith("_") || !entry.getValue().isJsonPrimitive()) {
				continue;
			}
			String iconValue = entry.getValue().getAsString();
			RadarIconForm iconForm = ((IconDefinitionAccess) pokemonIconDefinition).cxi$readForm(iconValue);
			if (iconForm == null) {
				CobbleXaeroIcons.LOGGER.warn("Skipping invalid icon '{}' for '{}' in {}", iconValue, mappingKey, source);
				continue;
			}
			registerRule(mappingKey, iconForm, source);
		}
	}

	/**
	 * Registers or overrides a mapping rule and indexes it by its base target.
	 *
	 * @param mappingKey raw key from JSON
	 * @param iconForm constructed Xaero icon form
	 * @param source origin file and pack description
	 */
	private static void registerRule(String mappingKey, RadarIconForm iconForm, String source) {
		EXACT_ICON_FORMS.put(mappingKey, iconForm);
		RULE_SOURCES.put(mappingKey, source);

		ParsedKey parsedKey = parseKey(mappingKey);
		if (!parsedKey.states.isEmpty()) {
			hasAnyStateRules = true;
		}
		if (!parsedKey.aspects.isEmpty()) {
			hasAnyAspectRules = true;
		}
		MappedRule rule = new MappedRule(mappingKey, parsedKey.target, parsedKey.aspects, parsedKey.states, iconForm, source);
		List<MappedRule> targetRules = RULES_BY_TARGET.computeIfAbsent(parsedKey.target, ignored -> new ArrayList<>());
		targetRules.removeIf(existingRule -> existingRule.rawKey.equals(mappingKey));
		targetRules.add(rule);
	}

	/**
	 * Finds the best matching custom icon form for the given serialized variant id.
	 *
	 * @param pokemonIconDefinition Xaero definition requesting the lookup
	 * @param variantId serialized {@link PokemonIconKey} string
	 * @return matching icon form, or {@code null} if no custom rule matched
	 */
	public static RadarIconForm find(RadarIconDefinition pokemonIconDefinition, String variantId) {
		if (variantId == null) {
			return null;
		}
		MatchedResult match = resolve(variantId);
		return match != null ? match.form : null;
	}

	/**
	 * Finds the best matching icon form for the given variant id, falling back to Xaero's {@code "default"} form.
	 *
	 * @param variantId serialized {@link PokemonIconKey} string
	 * @return resolved icon form, or {@code null} if mappings have not been loaded yet
	 */
	public static RadarIconForm findOrDefault(String variantId) {
		RadarIconDefinition currentDefinition = pokemonDefinition;
		if (currentDefinition == null) {
			return null;
		}
		RadarIconForm matchedForm = find(currentDefinition, variantId);
		return matchedForm != null ? matchedForm : currentDefinition.getVariantForm("default");
	}

	/**
	 * Returns the raw mapping key that matched the given variant id, or {@code "default"} if none matched.
	 *
	 * @param variantId serialized {@link PokemonIconKey} string
	 * @return matched mapping key, {@code "default"}, or {@code null} if {@code variantId} is {@code null}
	 */
	public static String matchedKey(String variantId) {
		if (variantId == null) {
			return null;
		}
		MatchedResult match = resolve(variantId);
		return match != null ? match.key : "default";
	}

	/**
	 * Returns the source file and resource pack that provided the given mapping key.
	 *
	 * @param mappingKey raw mapping key
	 * @return source description, defaulting to {@code "pokemon.json"}
	 */
	public static String sourceOf(String mappingKey) {
		return RULE_SOURCES.getOrDefault(mappingKey, "pokemon.json");
	}

	private static final class MatchedResult {
		final String key;
		final RadarIconForm form;

		MatchedResult(String key, RadarIconForm form) {
			this.key = key;
			this.form = form;
		}
	}

	private record ParsedKey(String target, Set<String> aspects, Set<String> states) {
	}

	/**
	 * Splits a raw mapping key or variant id into its base target, optional {@code #aspects},
	 * and optional {@code @states}, supporting both {@code #aspects@states} and {@code @states#aspects} orders.
	 *
	 * @param rawKey raw key or serialized variant id
	 * @return parsed components
	 */
	private static ParsedKey parseKey(String rawKey) {
		int aspectSeparatorIndex = rawKey.indexOf(PokemonIconKey.ASPECT_SEPARATOR);
		int stateSeparatorIndex = rawKey.indexOf(PokemonIconKey.STATE_SEPARATOR);

		if (aspectSeparatorIndex < 0 && stateSeparatorIndex < 0) {
			return new ParsedKey(rawKey.trim(), Collections.emptySet(), Collections.emptySet());
		}
		if (aspectSeparatorIndex >= 0 && stateSeparatorIndex < 0) {
			return new ParsedKey(
				rawKey.substring(0, aspectSeparatorIndex).trim(),
				parseCommaSeparatedValues(rawKey.substring(aspectSeparatorIndex + 1)),
				Collections.emptySet()
			);
		}
		if (aspectSeparatorIndex < 0) {
			return new ParsedKey(
				rawKey.substring(0, stateSeparatorIndex).trim(),
				Collections.emptySet(),
				parseCommaSeparatedValues(rawKey.substring(stateSeparatorIndex + 1))
			);
		}
		if (aspectSeparatorIndex < stateSeparatorIndex) {
			return new ParsedKey(
				rawKey.substring(0, aspectSeparatorIndex).trim(),
				parseCommaSeparatedValues(rawKey.substring(aspectSeparatorIndex + 1, stateSeparatorIndex)),
				parseCommaSeparatedValues(rawKey.substring(stateSeparatorIndex + 1))
			);
		}
		return new ParsedKey(
			rawKey.substring(0, stateSeparatorIndex).trim(),
			parseCommaSeparatedValues(rawKey.substring(aspectSeparatorIndex + 1)),
			parseCommaSeparatedValues(rawKey.substring(stateSeparatorIndex + 1, aspectSeparatorIndex))
		);
	}

	/**
	 * Parses a comma-separated tag list into lowercase trimmed values.
	 *
	 * @param commaSeparatedValues raw substring following {@code #} or {@code @}
	 * @return set of normalized non-empty tag values
	 */
	private static Set<String> parseCommaSeparatedValues(String commaSeparatedValues) {
		String trimmedValues = commaSeparatedValues.trim();
		if (trimmedValues.isEmpty()) {
			return Collections.emptySet();
		}
		if (trimmedValues.indexOf(',') < 0) {
			return Set.of(trimmedValues.toLowerCase(Locale.ROOT));
		}
		Set<String> parsedValues = new HashSet<>();
		for (String entry : trimmedValues.split(",")) {
			String normalizedEntry = entry.trim().toLowerCase(Locale.ROOT);
			if (!normalizedEntry.isEmpty()) {
				parsedValues.add(normalizedEntry);
			}
		}
		return parsedValues.isEmpty() ? Collections.emptySet() : parsedValues;
	}

	/**
	 * Resolves a variant id using the bounded resolution cache to avoid repeated parsing and rule evaluation.
	 *
	 * @param variantId serialized {@link PokemonIconKey} string
	 * @return matched key and icon form, or {@code null} if no rule matched
	 */
	private static MatchedResult resolve(String variantId) {
		MatchedResult cachedMatch = RESOLUTION_CACHE.get(variantId);
		if (cachedMatch != null) {
			return cachedMatch == UNMATCHED_RESULT ? null : cachedMatch;
		}

		MatchedResult computedMatch = computeMatch(variantId);
		if (RESOLUTION_CACHE.size() >= MAX_CACHE_ENTRIES) {
			RESOLUTION_CACHE.clear();
		}
		RESOLUTION_CACHE.put(variantId, computedMatch != null ? computedMatch : UNMATCHED_RESULT);
		return computedMatch;
	}

	/**
	 * Evaluates a variant id against loaded rules in priority order:
	 * <ol>
	 *   <li>Exact match in {@link #EXACT_ICON_FORMS}.</li>
	 *   <li>State-qualified rules ({@code @state}), preferring more specific targets and higher state/aspect counts.</li>
	 *   <li>Aspect-only rules ({@code #aspect}), preferring more specific targets and higher aspect counts.</li>
	 *   <li>Unconditional target rules without aspect or state requirements.</li>
	 * </ol>
	 *
	 * @param variantId serialized {@link PokemonIconKey} string
	 * @return highest-priority matching rule, or {@code null} if none matched
	 */
	private static MatchedResult computeMatch(String variantId) {
		RadarIconForm exactForm = EXACT_ICON_FORMS.get(variantId);
		if (exactForm != null) {
			return new MatchedResult(variantId, exactForm);
		}

		ParsedKey parsedKey = parseKey(variantId);
		List<String> candidateTargets = buildCandidateTargets(parsedKey.target);

		if (hasAnyStateRules && !parsedKey.states.isEmpty()) {
			MatchedResult stateMatch = findBestConditionalMatch(candidateTargets, parsedKey.aspects, parsedKey.states, true);
			if (stateMatch != null) {
				return stateMatch;
			}
		}

		if (hasAnyAspectRules && !parsedKey.aspects.isEmpty()) {
			MatchedResult aspectMatch = findBestConditionalMatch(candidateTargets, parsedKey.aspects, parsedKey.states, false);
			if (aspectMatch != null) {
				return aspectMatch;
			}
		}

		for (String candidateTarget : candidateTargets) {
			RadarIconForm directForm = EXACT_ICON_FORMS.get(candidateTarget);
			if (directForm != null) {
				return new MatchedResult(candidateTarget, directForm);
			}

			List<MappedRule> targetRules = RULES_BY_TARGET.get(candidateTarget);
			if (targetRules != null) {
				for (MappedRule rule : targetRules) {
					if (rule.requiredAspects.isEmpty() && rule.requiredStates.isEmpty()) {
						return new MatchedResult(rule.rawKey, rule.form);
					}
				}
			}
		}

		return null;
	}

	/**
	 * Searches candidate targets in specificity order, plus {@code "default"} as a global fallback,
	 * for the best matching conditional rule.
	 *
	 * @param candidateTargets ordered target candidates from most specific to least specific
	 * @param activeAspects active Cobblemon aspects on the entity
	 * @param activeStates active runtime states on the entity
	 * @param requireStates {@code true} to match only state-qualified rules; {@code false} for aspect-only rules
	 * @return best matching conditional rule, or {@code null} if none matched
	 */
	private static MatchedResult findBestConditionalMatch(
		List<String> candidateTargets,
		Set<String> activeAspects,
		Set<String> activeStates,
		boolean requireStates
	) {
		boolean checkedDefault = false;
		for (String candidateTarget : candidateTargets) {
			if ("default".equals(candidateTarget)) {
				checkedDefault = true;
			}
			MatchedResult targetMatch = findBestRuleForTarget(candidateTarget, activeAspects, activeStates, requireStates);
			if (targetMatch != null) {
				return targetMatch;
			}
		}
		if (!checkedDefault) {
			return findBestRuleForTarget("default", activeAspects, activeStates, requireStates);
		}
		return null;
	}

	/**
	 * Selects the most specific matching rule registered for a single target, ranking first by
	 * number of required states, then by state specificity weight, and finally by number of required aspects.
	 *
	 * @param target target key to inspect
	 * @param activeAspects active Cobblemon aspects on the entity
	 * @param activeStates active runtime states on the entity
	 * @param requireStates {@code true} to evaluate only rules with required states; {@code false} for aspect-only rules
	 * @return highest-scoring matching rule for the target, or {@code null} if none matched
	 */
	private static MatchedResult findBestRuleForTarget(
		String target,
		Set<String> activeAspects,
		Set<String> activeStates,
		boolean requireStates
	) {
		List<MappedRule> targetRules = RULES_BY_TARGET.get(target);
		if (targetRules == null || targetRules.isEmpty()) {
			return null;
		}

		MappedRule bestRule = null;
		int highestStateCount = -1;
		int highestStatePriority = -1;
		int highestAspectCount = -1;
		for (MappedRule rule : targetRules) {
			boolean hasRequiredStates = !rule.requiredStates.isEmpty();
			if (requireStates != hasRequiredStates) {
				continue;
			}
			if (!requireStates && rule.requiredAspects.isEmpty()) {
				continue;
			}
			if (!rule.matches(activeAspects, activeStates)) {
				continue;
			}

			int matchedStateCount = rule.requiredStates.size();
			int matchedStatePriority = statePriorityWeight(rule.requiredStates);
			int matchedAspectCount = rule.requiredAspects.size();
			boolean isMoreSpecific = matchedStateCount > highestStateCount
				|| (matchedStateCount == highestStateCount && matchedStatePriority > highestStatePriority)
				|| (matchedStateCount == highestStateCount
					&& matchedStatePriority == highestStatePriority
					&& matchedAspectCount > highestAspectCount);
			if (isMoreSpecific) {
				highestStateCount = matchedStateCount;
				highestStatePriority = matchedStatePriority;
				highestAspectCount = matchedAspectCount;
				bestRule = rule;
			}
		}
		return bestRule != null ? new MatchedResult(bestRule.rawKey, bestRule.form) : null;
	}

	/**
	 * Computes a tie-breaking priority weight for a rule's required states so more specific
	 * runtime states (such as {@code in_battle} or {@code flying}) win over generic states
	 * (such as {@code riding}) when both rules require the same number of states.
	 *
	 * @param requiredStates state tags required by a rule
	 * @return combined priority weight
	 */
	private static int statePriorityWeight(Set<String> requiredStates) {
		int weight = 0;
		for (String state : requiredStates) {
			weight += switch (state) {
				case PokemonTextures.STATE_IN_BATTLE -> 5;
				case PokemonTextures.STATE_UNDERWATER -> 4;
				case PokemonTextures.STATE_FLYING, PokemonTextures.STATE_IN_WATER -> 3;
				case PokemonTextures.STATE_RIDING -> 2;
				default -> 2;
			};
		}
		return weight;
	}

	/**
	 * Builds the ordered list of fallback target keys for a texture key:
	 * full texture with layers, individual layer textures in reverse order, base texture alone,
	 * and the species identifier inferred from the base texture path.
	 *
	 * @param textureKey texture portion of a variant id (without {@code #} or {@code @} sections)
	 * @return ordered list of candidate target keys
	 */
	private static List<String> buildCandidateTargets(String textureKey) {
		List<String> targets = new ArrayList<>();
		targets.add(textureKey);

		boolean hasLayerSeparator = textureKey.indexOf(PokemonIconKey.SEPARATOR) >= 0;
		if (hasLayerSeparator) {
			String[] textureSegments = textureKey.split("%");
			for (int index = textureSegments.length - 1; index >= 1; index--) {
				targets.add(textureSegments[index]);
			}
			targets.add(textureSegments[0]);

			String speciesId = extractSpecies(textureSegments[0]);
			if (speciesId != null) {
				targets.add(speciesId);
			}
		} else {
			String speciesId = extractSpecies(textureKey);
			if (speciesId != null) {
				targets.add(speciesId);
			}
		}

		return targets;
	}

	/**
	 * Infers a species identifier (for example {@code "cobblemon:slowpoke"}) from a standard Cobblemon
	 * texture path such as {@code "cobblemon:textures/pokemon/0079_slowpoke/slowpoke.png"}.
	 *
	 * @param texturePath full texture resource path
	 * @return inferred {@code namespace:species} identifier, or {@code null} if the path does not match the expected layout
	 */
	private static String extractSpecies(String texturePath) {
		if (texturePath == null) {
			return null;
		}
		int namespaceSeparatorIndex = texturePath.indexOf(':');
		String namespace = namespaceSeparatorIndex >= 0 ? texturePath.substring(0, namespaceSeparatorIndex) : "cobblemon";
		String path = namespaceSeparatorIndex >= 0 ? texturePath.substring(namespaceSeparatorIndex + 1) : texturePath;

		int pokemonFolderIndex = path.indexOf(POKEMON_TEXTURE_PREFIX);
		if (pokemonFolderIndex >= 0) {
			String relativePath = path.substring(pokemonFolderIndex + POKEMON_TEXTURE_PREFIX.length());
			int folderEndIndex = relativePath.indexOf('/');
			if (folderEndIndex > 0) {
				String speciesFolder = relativePath.substring(0, folderEndIndex);
				int pokedexSeparatorIndex = speciesFolder.indexOf('_');
				String speciesName = (pokedexSeparatorIndex >= 0
					&& pokedexSeparatorIndex < speciesFolder.length() - 1
					&& Character.isDigit(speciesFolder.charAt(0)))
					? speciesFolder.substring(pokedexSeparatorIndex + 1)
					: speciesFolder;
				return namespace + ":" + speciesName.toLowerCase(Locale.ROOT);
			}
		}
		return null;
	}
}
