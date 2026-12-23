# Cobblemon: Xaero's Compatibility
Xaero's Compat is a library mod that lets Resource Packs define custom Xaero's Minimap and World Map icons for Pokémon from Cobblemon based on their textures, model layers, aspects and live battle state.

---   

**The mod does nothing on its own it just serves as a library for Cobblemon Icon packs to make more variations without having to modify resolvers.**

---

## 1. File Locations
Place your custom mapping JSON files inside a resource pack at:

```
assets/xaerominimap/entity/icon/cobblemon/<any_name>.json
```

All `.json` files in that directory are loaded automatically when resource packs load or reload (`F3 + T`).     
Higher-priority resource packs override rules with the same key from lower-priority packs.

## 2. JSON Format
You can either wrap your entries in a `"variants"` object (same style as Xaero's `pokemon.json`) or declare them directly at the root of the JSON object. Any key starting with `_` is ignored and can be used for notes or comments.

```json
{
  "_comment": "Custom icons for Pikachu",
  "variants": {
    "cobblemon:pikachu": "outlined_sprite:cobblemon/pikachu.png",
    "cobblemon:pikachu#shiny": "outlined_sprite:cobblemon/pikachu_shiny.png",
    "cobblemon:pikachu@in_battle": "outlined_sprite:cobblemon/pikachu_battle.png"
  }
}
```

Icon values use standard Xaero radar icon syntax (for example `model`, `sprite:<path>`, or `outlined_sprite:<path>`).

## 3. Key Syntax
A mapping key has a **target** and optional **qualifiers**:

```text
<target>[#<aspect1>,<aspect2>...][@<state1>,<state2>...]
```

Both `#` and `@` are completely optional and can be written in either order (`#shiny@in_battle` or `@in_battle#shiny`). Matching is case-insensitive.

--- 

### Targets

| Target type            | Example                                                                                                | Matches                                          |
|------------------------|--------------------------------------------------------------------------------------------------------|--------------------------------------------------|
| Full texture + layers  | `cobblemon:textures/pokemon/0025_pikachu/pikachu.png%cobblemon:textures/pokemon/0025_pikachu/hat.png`  | Exact base texture with those exact layers       |
| Individual layer       | `cobblemon:textures/pokemon/0025_pikachu/hat.png`                                                      | Any Pokémon currently wearing that layer         |
| Base texture           | `cobblemon:textures/pokemon/0025_pikachu/pikachu.png`                                                  | Any Pokémon using that base texture              |
| Species ID             | `cobblemon:pikachu`                                                                                    | Any form/texture of that species                 |
| Global default         | `default`                                                                                              | Any Pokémon (useful with `#aspect` or `@state`)  |

> Cosmetic spot layers (such as Spinda's `spots` layers) are skipped automatically so they do not flood the icon cache.

--- 

### Optional Aspects (`#`)
Require one or more active Cobblemon aspects (comma-separated):

- `cobblemon:pikachu#shiny` — matches only shiny Pikachus.
- `cobblemon:pikachu#female,shiny` — matches only female shiny Pikachus.

--- 

### Optional States (`@`)

Require one or more entity runtime states (comma-separated). When you omit `@...`, the rule acts as the base/default icon (used outside battle, on land, and whenever no more specific `@state` rule matches).

| State | Description |
| --- | --- |
| `in_battle` | The Pokemon is currently participating in a battle |
| `flying` | The Pokemon is flying, hovering, or gliding |
| `in_water` | The Pokemon is in water (on the surface, not fully submerged) |
| `underwater` | The Pokemon is fully submerged underwater |
| `riding` | The Pokemon is currently being ridden |

You can combine states with commas (for example `@flying,riding`, `@in_water,riding`, or `@underwater,riding`). If you do **not** define a `riding` variant, a ridden Pokémon automatically uses the rule for its current movement/battle state (for example `@flying`, `@in_water`, or `@underwater`).

Examples:

- `cobblemon:textures/pokemon/1008_miraidon/miraidon.png` — base icon used outside battle.
- `cobblemon:textures/pokemon/1008_miraidon/miraidon.png@in_battle` — shown only while battling.
- `cobblemon:textures/pokemon/1008_miraidon/miraidon_shiny.png@in_battle` — shown when shiny Miraidon is battling (note: shiny Pokémon usually have their own `_shiny.png` texture; alternatively use the species target `cobblemon:miraidon#shiny@in_battle`).
- `cobblemon:charizard@flying` — shown when Charizard is flying (whether ridden or not, unless `@flying,riding` is also defined).
- `cobblemon:charizard@flying,riding` — shown only when Charizard is flying while being ridden.
- `cobblemon:lapras@in_water` — shown when Lapras is on the water surface.
- `cobblemon:lapras@in_water,riding` — shown when Lapras is on the water surface while being ridden.
- `cobblemon:lapras@underwater` — shown when Lapras is submerged underwater.
- `cobblemon:lapras@underwater,riding` — shown when Lapras is submerged underwater while being ridden.
- `default@in_battle` — global battle icon for any Pokémon without a more specific `@in_battle` rule.

## 4. Resolution Priority

When multiple rules match the same Pokémon, CobbleXaeroIcons resolves them in this order:

1. **Exact key match** (identical to the full serialized key).
2. **State-qualified rules (`@state`)**, checking targets from most specific to least specific (`full texture + layers` -> `layers` -> `base texture` -> `species` -> `default`). Within the same target:
   - Rules requiring **more states** always win (for example `@flying,riding` beats `@flying`).
   - On a tie in state count, more specific states win (`in_battle` > `underwater` > `flying` / `in_water` > `riding`).
   - On a further tie, rules requiring **more aspects** win.
3. **Aspect-only rules (`#aspect`)**, checking targets in the same specificity order. Within the same target, rules matching more aspects win.
4. **Unconditional rules** (no `#` and no `@`), checking `full texture + layers` -> `layers` -> `base texture` -> `species`.
5. **Xaero `default` fallback** from `pokemon.json`.

## 5. Debugging In-Game
Run the client command:

```
/cobblexaeroicons variants [radius]
```

- `radius` is optional (default `32`, range `1` to `256` blocks).
- Prints every nearby Pokémon's exact generated key (including `%layers`, `#aspects`, and active `@states` such as `@in_battle`, `@flying`, `@in_water`, `@underwater`, or `@riding`), the resolved icon form, the matched rule key, and the source file/resource pack.
- The same output is written to `latest.log` so you can copy-paste keys directly into your JSON files.
