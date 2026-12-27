<h1 align="center">FarmersDelight Addon Template</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.21.5%2B-3fb950" alt="Minecraft 1.21.5+">
  <img src="https://img.shields.io/badge/CraftEngine-26.9.1-5865F2" alt="CraftEngine 26.9.1">
  <img src="https://img.shields.io/badge/Java-21-orange" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-blueviolet" alt="Folia supported">
  <img src="https://img.shields.io/badge/API-com.huidu.farmersdelight.api-blue" alt="Addon API">
</p>

<p align="center">
  <b>English</b> | <a href="README.zh.md">简体中文</a>
</p>

<p align="center"><i>A copy-and-rename starting point for FarmersDelight addons, with a fully commented example plugin.</i></p>

---

## About

A minimal, fully-commented starting point for building your own addon on top of the **FarmersDelight**
(CraftEngine) plugin. Copy this folder, rename the namespace, and replace the example content.

## How an addon fits together

```
CraftEngine  ── defines custom items / blocks / furniture / models / recipes from YAML
FarmersDelight ── server-side gameplay + a stable public API (com.huidu.farmersdelight.api.**)
Your addon   ── bundles CraftEngine YAML  +  Java glue that calls the FarmersDelight api
```

Three pieces, three responsibilities:

1. **CraftEngine YAML** (`src/main/resources/craftengine/<namespace>/`) — your items, blocks, food
   blocks, recipes, GUIs, images, translations. `CraftEngineResources` copies these into
   `plugins/CraftEngine/resources/<namespace>/` on first load (install-if-missing).
2. **FarmersDelight API** (`FarmersDelightApi`) — the things CraftEngine can't do alone: cooking-pot /
   cutting-board recipes, the in-game recipe book, Folia-safe scheduling, heat-source queries, crafting XP.
3. **Your Java** — gameplay glue. See [`FDAddonTemplate.java`](src/main/java/com/example/fdaddon/FDAddonTemplate.java).

## API boundary rule (read this)

FarmersDelight is **not obfuscated**: the plugin ships as a single open-source build, so the reason to stay
inside `com.huidu.farmersdelight.api.**` is the boundary itself, not renamed classes.

- Reference **only** `com.huidu.farmersdelight.api.**` from your addon. Never import FD internals
  (managers, GUIs, util): the api jar you compile against contains nothing else, so an internal import does
  not even compile, and the internals are free to change in any release — nothing tests them for addons.
- Audit with: `grep -rn "com.huidu.farmersdelight" src` → every hit must be `…api…`.
- CraftEngine and Paper classes are fine to use directly (separate projects with their own stability rules).

## Build setup

1. The FarmersDelight API is a normal dependency declared in `settings.gradle.kts`
   (`com.huidu.farmersdelight:farmersdelight-plugin:<version>`), with two channels:
   * **Local checkout (preferred).** Check out the FarmersDelight repository as a **sibling** directory
     (`../FarmersDelight`). The project is then a Gradle composite build: `settings.gradle.kts` includes
     it and uses the API from that checkout. Use a checkout that provides the features listed below.
   * **Standalone checkout.** Install Git and JDK 21 and run `./gradlew build` with network access. Gradle
     fetches [the public FD revision](https://github.com/IOVEYOUMC0/Farmersdelight-Plugin/commit/72ed1aab590787f795eb7ef55bb81eb9cb938c3e)
     pinned in `gradle/version.properties` and builds the API locally. No preinstalled Maven API artifact is required.

2. `./gradlew build` (or `shadowJar`) → **`build/libs/fdaddontemplate-<version>.jar`**.
3. Drop the jar in `plugins/` next to FarmersDelight + CraftEngine. This plugin uses `paper-plugin.yml`, whose
   `dependencies.server` entries (`CraftEngine` and `FarmersDelight`, both `load: BEFORE`, `required: true`,
   `join-classpath: true`) ensure load order and classpath access.

The standalone build checks compilation against the public pin. Running the addon requires an FD build
with API revision 4 or newer and the `compat-ce`, `item-delivery-receipts` and `owned-addon-registrations` features. The template
skips registration and disables itself when the runtime lacks these capabilities.

### Verify recipe discovery in game

Enable `recipes.discovery.enabled` in FarmersDelight, run `/fd reload`, then run
`/fdaddon-discover` as a player. The command unlocks `example_stew` in the example addon's recipe
book and opens that book.

To verify obtain-by-tag on a FarmersDelight build that supports `discover-on-tags`, leave
`recipes.discovery.unlock-on-obtain` enabled. The example pack's `fdaddon:cherry_tomato` declares
`c:crops/tomato`. Use a player who has yet to discover tomato sauce. Spawn two cherry tomatoes
with `/ce give <player> fdaddon:cherry_tomato 2`, drop them, and pick them up. The first pickup
unlocks tomato sauce in `/fd recipes`. Repeating the pickup emits no second unlock message.
Cook the two tomatoes over a heat source and use a bowl to serve the sauce.

On an existing server, add `discover-on-tags: ["c:crops/tomato"]` to the `tomato_sauce` entry
in `plugins/FarmersDelight/recipes/cooking_pot_recipes.yml`, then run `/fd reload`. Fresh
installs of the updated FarmersDelight include this field. Set a recipe's own
`discover-on-tags` list to choose its pickup tags. A tag used only under `ingredients` still
controls cooking without adding a pickup trigger.

**Building against CraftEngine 26.12.** The default compile target is 26.9.1. To run the build and the addon checks against the 26.12 release, use the sibling FarmersDelight checkout and run

```bash
./gradlew clean addonCheck -PceVersion=26.12
```

For an unpublished build, `-PceJar=/path/to/plugin.jar` selects the local CraftEngine jar.
Use `-PceLibraries=/path/to/plugins/CraftEngine/libs` for the matching external libraries.
A local jar may require additional proxy classes. The 26.12 check used Maven artifacts.

See the [current build and API checks](docs/verification-template-2026-12-18.md) and the
[archived earlier Paper and Folia startup checks](docs/archive/verification-template-2026-12-15.md).

## `FarmersDelightApi` reference

Get the singleton with `FarmersDelightApi.get()`. **Guard every call with `isAvailable()`.**

| Method | Purpose |
|---|---|
| `isAvailable()` / `isFolia()` | FD present+enabled / running on Folia |
| `apiVersion()` / `hasFeature(String)` | version + feature gating (see [Versioning](#versioning-and-feature-gating)) |
| `registerRecipeType(RecipeType)` / `unregisterRecipeType(id)` | add your recipes to FD's recipe book |
| `recipeTypes()` / `recipeType(id)` | query registered types |
| `registerCookingPotRecipe(id, ingredients, container, result, exp, cookTime, category)` | real cooking-pot recipe; survives `/fd reload` |
| `registerCuttingBoardRecipe(id, input, tool, results, sound)` | real cutting-board recipe |
| `unregisterCookingPotRecipe(id)` / `unregisterCuttingBoardRecipe(id)` | remove the above |
| `openRecipeBook(player)` / `openRecipeBook(player, filler)` | open FD's shared recipe book (filler adds a "Fill" button) |
| `openRecipeBook(player, typeId, filler)` | open an **independent** book for just your type (uses its own layout; never a shared menu) |
| `openRecipeEditor(player, typeId, recipeId)` | open the editor for an editable type |
| `isHeatSource(block)` / `isConductor(block)` | heat-source queries for your cooking blocks |
| `runAtLocation(loc, task)` / `runLaterAtLocation(loc, task, ticks)` / `runRepeating(task, delay, period)` | Folia-safe scheduling (repeating returns an `ApiTask`) |
| `awardCraftingExperience(player, loc, result, baseExp, source)` | Configured vanilla / CE Leveler XP + ProfessionCookingExperienceEvent |

### Versioning and feature gating

`isAvailable()` reports whether FarmersDelight is running. The template requires API revision 4 or later
and all three features `compat-ce`, `item-delivery-receipts` and `owned-addon-registrations`. New capabilities can ship at the same revision.
Check `hasFeature(id)` before using one, for example `owned-addon-registrations` for owner-scoped trades
and knife drops, or `font-components` for font offsets and icons.

When `addon-descriptions` is available, `TemplateApiProbe.describe(this)` registers the template's startup
requirements for `/fd version`. The probe uses reflection to keep the description registry optional at runtime. An addon compiled against an API that exports the registry can call it directly in `onEnable()`.

```java
if (FarmersDelightApi.get().hasFeature("addon-descriptions")) {
    com.huidu.farmersdelight.api.addon.FarmersDelightAddons.register(
            this, 4, java.util.Set.of("compat-ce", "item-delivery-receipts", "owned-addon-registrations"));
}
```

Declare only the capabilities your addon requires at startup. FarmersDelight removes the description
when the plugin instance is disabled. An older build without this feature can still run the template
if it meets the startup requirements.

Helper + event classes (also under `api.**`):

- `api.item.FarmersDelightItems` — `idOf` / `create` / `matchesId` / `matchesTag` / `displayNameOf` /
  `idsOf` / `tagIdsOf` / `isCustomItem` / `customIdOf` / `craftingRemainderOf` / `applyDisplay` / `buildIcon`.
  CraftEngine-aware; use instead of raw `Material` checks (the display helpers are covered under "More API surface").
- `api.recipe.*` — `RecipeType`, `ViewableRecipe`, `RecipeFiller`, `RecipeEditor`, `EditableRecipe`,
  `NumericField`, `JumpTarget`, `IngredientMatching`, `RecipeBookLayout` (give your type its own book
  layout — see `ExampleRecipeType`), and read-only `FarmersDelightRecipes` (query FD's own
  cooking-pot/cutting-board recipes).
  - **Independent recipe book**: override `RecipeType.listLayout()` / `detailLayout()` to return a
    `RecipeBookLayout` (title + grid + decoration items, built from your own gui.yml; titles may carry
    CraftEngine `<image:>`/`<shift:>` for custom-texture backgrounds). `ViewableRecipe.displaySlots()`
    maps custom roles (e.g. `fluid`, `tool`) to extra detail slots, and `jumpTargets()` makes such a slot
    clickable. Open with `openRecipeBook(player, typeId, filler)`. Return null from the layouts to fall
    back to FD's shared book.
  - **Editable type**: override `RecipeType.editor()` to return a `RecipeEditor` (item-slot labels +
    `NumericField`s) so admins edit recipes through FD's editor GUI — see `recipe/ExampleRecipeEditor`. A
    `RecipeFiller` (see `recipe/ExampleRecipeFiller`, matching with `IngredientMatching`) adds the "Fill" button.
  - **Fill feedback**: a `RecipeFiller` may override `fillDetailed(player, recipe, fillAll)` to return a
    `FillOutcome` (`FILLED` / `MISSING_INGREDIENTS` / `INVENTORY_FULL` / `NOTHING`) so the book mirrors the
    cooking pot's fill-button states; `fillAll` distinguishes a shift-click (whole recipe) from a single-click
    (one of each). The default adapts the boolean `fill(...)`, so a legacy filler still works — only without
    the richer states. Only `FILLED` should reopen the station GUI; the others stay on the book so the
    feedback stays visible.
- `api.buff.*` — `CustomBuff` + `CustomBuffRegistry` + `BuffBossbar`: a persistent addon buff that FD's
  milk-cure listener and its join/quit persistence lifecycle drive, with a per-player boss-bar readout on
  FD's channel. See `buff/ExampleCustomBuff` + `buff/ExampleBuffBossbar`.
  The example inherits the default `display()`. The pinned API includes `BuffDisplaySettings`.
  Check `hasFeature("buff-display-metadata")` if you need custom display metadata at runtime.
- **Packet item displays** — `FarmersDelightApi.createItemDisplay` / `updateItemDisplay` / `removeItemDisplay`:
  floating items shown to nearby players with no real entity. Keep the returned int handles, recreate on
  chunk load, and report them on `FarmersDelightCollectLiveDisplaysEvent` so `/fd cleanup` keeps them. See
  `display/ExampleItemDisplayManager`.
- `api.scheduler.ApiTask` — cancel handle for repeating tasks.
- `api.event.*` — `FarmersDelightReloadEvent`, `FarmersDelightProduceEvent`, `ProfessionCookingExperienceEvent`,
  the gameplay notifications `FarmersDelightCookStartEvent` (idle→cooking edge, counterpart to ProduceEvent),
  `FarmersDelightHarvestEvent` (mushroom-colony / rice Java harvests), `FarmersDelightBuffChangeEvent` (real
  custom-buff level transitions, not refreshes) and `FarmersDelightRecipeDiscoveryEvent` (per-player recipe
  lock/unlock transitions), plus the admin / lifecycle bridges `FarmersDelightCleanupEvent`,
  `FarmersDelightMigrateEvent`, `FarmersDelightWarmupEvent` and `FarmersDelightCollectLiveDisplaysEvent` — see
  `listener/ExampleFarmersDelightEventsListener` (and the display manager for collect-live-displays). None are
  cancellable: they are notifications, and vetoing belongs upstream (harvest vetoes belong to the protection
  layer FarmersDelight already consults).
- `api.util.*` — `PluginManagerGuard` (blocks a live PlugMan reload/unload of your plugin; register it in
  onEnable), `TooltipUtils.hideDurabilityLine` (hide the durability line when an item's damage encodes a
  meter — see `util/ExampleTooltipCustomizer`), and the cross-version shims `CompatAttributes` (resolves
  `MAX_HEALTH` / `ATTACK_SPEED` across the 1.21.2 attribute-registry rename — null-check the constant before
  `getAttribute`) and `CompatItemMeta` (`setItemModel` / `isSupported`, applying the `item_model` component on
  1.21.5+, which is the supported floor). Use these shared shims instead of keeping your own copy.
- `api.config.*` — `ConfigFileUpdater` + `ConfigUpdatePolicy` + `ConfigUpdateReport` + `ConfigKeyRename`:
  keep the `config.yml` an operator already has in step with the one your build ships (covered under
  "More API surface").

## More API surface (text, items, effects, config updates, advancements, recipe queries, discovery, blocks, knife drops)

All under `com.huidu.farmersdelight.api.**`. Guard with `FarmersDelightApi.get().isAvailable()` (advancements also have their own `FarmersDelightAdvancements.isAvailable()`). [`FDAddonTemplate.java`](src/main/java/com/example/fdaddon/FDAddonTemplate.java) has runnable examples: `foodEffects`, `advancements`, `recipeQueries`, `textAndMessages`, `recipeDiscovery`.

### Rich text & messages — `api.text.FarmersDelightText` / `FarmersDelightMessages`

`render` turns a template into a Component per viewer: `{key}` placeholders → `<l10n:key>` / `<lang:key>` translation tags (viewer locale) → CraftEngine `<image:ns:id>` / `<shift:N>` glyphs → MiniMessage + legacy `&` colors.

```java
Component c = FarmersDelightText.render("<green>Hi {name}!", player, Map.of("name", player.getName()));
List<Component> lore = FarmersDelightText.buildLore(List.of("<gray>Line"), player, Map.of()); // italic stripped
Component glyph = FarmersDelightText.glyph("ns:icon_id");        // a single CraftEngine image glyph
FarmersDelightMessages.send(player, "<gold>Saved");
FarmersDelightMessages.actionBar(player, "<gray>{n} left", Map.of("n", "3"));
FarmersDelightMessages.title(player, "<aqua>Title", "<gray>Subtitle", 10, 40, 10, Map.of());
```

Threading: messages and food effects touch the player — call them on the player's owning thread (main on Paper, the player's region thread on Folia), never from an async task.

### Item display & helpers — `api.item.FarmersDelightItems`

`isCustomItem` / `customIdOf` / `craftingRemainderOf`, plus item-display builders that share FD's renderer (l10n tags + glyphs + colors, italic stripped):

```java
FarmersDelightItems.applyDisplay(item, "<gold>Name", List.of("<gray>Lore"), player, Map.of());
ItemStack icon = FarmersDelightItems.buildIcon("ns:id", "<gold>Name", List.of("<gray>Lore"), player, Map.of());
```

### Food effects — `api.effect.FarmersDelightFoodEffects`

FarmersDelight's Comfort (slow regen while unsaturated) and Nourishment (suppress exhaustion):

```java
FarmersDelightFoodEffects.applyComfort(player, 600);             // seconds
FarmersDelightFoodEffects.registerComfortFood("ns:food", 600);  // eating ns:food grants it; survives /fd reload
boolean has = FarmersDelightFoodEffects.hasNourishment(player);
```

For more than a handful of foods, drive the mapping from your own `config.yml` instead of hard-coding ids
in Java — admins can tune it, your reload listener picks it up, and the pattern stays the same for any
addon. The template ships this helper:
[`util/ExampleFoodEffectRegistrar`](src/main/java/com/example/fdaddon/util/ExampleFoodEffectRegistrar.java)
(mirrors BrewinAndChewin's production `FoodEffectRegistrar`) — hold one per plugin, call
`apply(getConfig().getConfigurationSection("food-effects"))` on enable + reload, `clear()` on disable. It
parses each effect key as a **list** of `id`/`duration` entries (durations in **seconds**), matching the
shipped `config.yml`:

```yaml
food-effects:
  comfort:
    - id: "myaddon:warm_tea"
      duration: 60      # seconds
  nourishment:
    - id: "myaddon:hearty_stew"
      duration: 300     # seconds
```

### Keeping your `config.yml` up to date — `api.config.ConfigFileUpdater`

Bukkit's `saveDefaultConfig()` writes the bundled file **only when none exists**. It never adds a key to a
file that is already there, so every setting you add in a later version stays absent on a server that has
been running since before that version, and the feature behind it silently reads its hardcoded fallback
forever. Moving or dropping a setting is worse: the operator's tuned value is left sitting at a path
nothing reads.

`ConfigFileUpdater` fixes that. It renames paths that moved, deletes paths nothing reads any more, and
fills in settings a later version introduced — leaving every value the operator set exactly as it was. The
machinery is generic; *what* to rename, retire and protect is your data, supplied as a `ConfigUpdatePolicy`.

**Use `updateMainConfig(plugin, policy)`.** It performs the whole ordered sequence and writes the file back,
and the order is load-bearing:

1. **Renames first.** A rename is skipped when the new path is already set. Merging first would plant the
   bundled default at the new path, make every rename a no-op, and silently drop the value the operator had
   tuned under the old name.
2. **Retired keys next** — after a rename has carried a value to its current path, and before the merge, so
   a setting nothing reads is not written back in.
3. **The additive merge last.** Existing values are never overwritten; only genuinely absent keys are added,
   together with the comment that documents them.

Nothing is written when nothing changed, and a timestamped copy of the file is taken before the rewrite
(the same pass that adds settings also deletes values the operator wrote).

**Registry sections.** A registry section is one whose children are *content keyed by id* rather than fixed
settings — a food list, a drop table, a per-item override map. Deleting an entry there is the operator's way
of disabling that item, so the merge must never add entries back one at a time or it silently undoes their
decision. Declare them with `registrySection(...)` and the merge will only create such a section when the
operator's file has none of it at all, never touching individual entries afterwards. Everything not declared
is treated as a plain setting and merged key by key.

**The api never logs.** It returns a `ConfigUpdateReport` and you say what happened, in your own wording and
your own language files. A backup that could not be written is reported on `report.backupError()` rather than
thrown — the update still goes ahead, and it is up to you whether the operator hears that they lost the
safety net.

The template ships this as [`util/ExampleConfigBootstrap`](src/main/java/com/example/fdaddon/util/ExampleConfigBootstrap.java),
modelled on BrewinAndChewin's production `BrewinConfigBootstrap`; `FDAddonTemplate.onEnable()` calls
`configBootstrap.updateConfig()` right after `saveDefaultConfig()` and before reading any value. The shape:

```java
import com.huidu.farmersdelight.api.config.ConfigFileUpdater;
import com.huidu.farmersdelight.api.config.ConfigKeyRename;
import com.huidu.farmersdelight.api.config.ConfigUpdatePolicy;
import com.huidu.farmersdelight.api.config.ConfigUpdateReport;
import org.bukkit.plugin.java.JavaPlugin;

public final class MyAddonConfigBootstrap {

    private static final ConfigUpdatePolicy POLICY = ConfigUpdatePolicy.builder()
            // Old path -> new path, applied in the order added, so two entries can chain.
            .migrate("tipsy.max-points", "tipsy.max-duration-seconds")
            // Deleted from the operator's file because no code reads it any more.
            .retire("legacy.fade-warning-ticks")
            // Keyed by item id: a deleted entry means the operator turned that item off.
            .registrySection("food-effects.comfort", "food-effects.nourishment")
            .build();

    private final JavaPlugin plugin;

    public MyAddonConfigBootstrap(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Call from onEnable, after saveDefaultConfig() and before reading any config value. */
    public void updateConfig() {
        ConfigUpdateReport report;
        try {
            report = ConfigFileUpdater.updateMainConfig(plugin, POLICY);
        } catch (Exception e) {
            plugin.getLogger().warning("config.yml could not be updated: " + e.getMessage());
            return;
        }
        if (report.backupError() != null) {
            plugin.getLogger().warning("config.yml was not backed up: " + report.backupError());
        }
        for (ConfigKeyRename rename : report.migratedKeys()) {
            plugin.getLogger().info("Moved " + rename.oldPath() + " to " + rename.newPath() + ".");
        }
        if (!report.retiredKeys().isEmpty()) {
            plugin.getLogger().info("Removed unread settings: " + String.join(", ", report.retiredKeys()));
        }
        if (report.addedKeys() > 0) {
            plugin.getLogger().info("Added " + report.addedKeys() + " new settings to config.yml.");
        }
    }
}
```

The report also has `changed()`, true when anything at all happened. `addedKeys()` counts value keys only,
not the sections around them.

For a plugin with more than one file, the class holds no state: build one policy per file and drive the
steps yourself with `readBundledYaml` / `readYamlFile` → `applyTo(bundled, existing, policy)` → `backup` →
`tidy` → save. **Call `tidy(config)` immediately before any `save`** — Bukkit's YAML dumper folds values
longer than 80 characters across several physical lines, which turns item-id lists and message templates
into multi-line blocks that are painful to edit by hand. `tidy` pins the width, the 2-space indent and
comment parsing; `updateMainConfig` already does it for you.

`installBundledResource` / `writeStringAtomically` / `needsRestore` round the package out: install a bundled
file through a temp file and an atomic move (a crash leaves the old file intact, not half a file), and
detect a config that no longer parses or was saved in the wrong encoding so you can restore it from the jar.

### Advancements — `api.advancement.FarmersDelightAdvancements` (+ `AdvancementTree`)

Needs the **UltimateAdvancementAPI** plugin. Grant/check FarmersDelight's own tab, or register your own tab from plain data — FD builds the real UAA tab and rebuilds it across `/fd reload`:

```java
if (FarmersDelightAdvancements.isAvailable()) {
    FarmersDelightAdvancements.tree("myaddon")
        .root("root", icon, "Title", "Desc", "minecraft:textures/block/stone.png")
        .advancement("step1", "root", icon, "Step 1", "Do a thing.", "task", 1, 0)
        .register();                                            // unregister("myaddon") on disable
}
FarmersDelightAdvancements.award("myaddon", player, "step1");
FarmersDelightAdvancements.award(player, "master_chef");        // FD's own tab (no tabId)
```

Titles/descriptions are client lang keys (resolved from the resource pack) or literal text.

### Recipe queries — `api.recipe.FarmersDelightRecipes` → `RecipeInfo`

Read-only views of FD's own cooking-pot / cutting-board recipes (Bukkit types only):

```java
for (String id : FarmersDelightRecipes.cookingPotRecipeIds()) {
    RecipeInfo r = FarmersDelightRecipes.cookingPotRecipe(id);  // ingredients (id strings), results, cookTimeTicks, experience, category, container
}
// also: cuttingBoardRecipeIds(), cuttingBoardRecipe(id), matchesCookingPot(...), cookingPotResult(...)
```

### Recipe discovery — `api.recipe.FarmersDelightRecipeDiscovery` (off by default)

Per-player recipe lock/unlock in the recipe books (enable `recipe-discovery` in FD's config):

```java
if (FarmersDelightRecipeDiscovery.isEnabled()) {
    FarmersDelightRecipeDiscovery.unlock(player, "myaddon:type", "recipe_id");
    boolean known = FarmersDelightRecipeDiscovery.isUnlocked(player,
        FarmersDelightRecipeDiscovery.TYPE_COOKING_POT, "farmersdelight:beef_stew");
}
```

### Block station-query — `api.block.FarmersDelightBlocks` (+ `FarmersDelightStation`, `*Snapshot`)

Read-only identification of FarmersDelight's four workstations and what each currently holds. Every parameter
and return type is a Bukkit / java type (plus the snapshot records), so no CraftEngine dependency is needed.
See `readCookingPot` in `FDAddonTemplate.java`.

```java
if (FarmersDelightBlocks.isStation(block)) {
    FarmersDelightStation which = FarmersDelightBlocks.stationOf(block);  // COOKING_POT / CUTTING_BOARD / SKILLET / STOVE
    String blockId = FarmersDelightBlocks.blockIdOf(block);              // any CE custom block id, or null
    CookingPotSnapshot pot = FarmersDelightBlocks.cookingPot(block);     // null unless it is a cooking pot
    if (pot != null && pot.cooking()) {
        double p = pot.progressFraction();                               // 0..1
    }
}
// also: cuttingBoard(block) -> CuttingBoardSnapshot, skillet(block) -> SkilletSnapshot, stove(block) -> StoveSnapshot,
// stationIdOf(block).
```

Two hard rules from the API's own javadoc:

- **Never identify a station by `Material`.** CraftEngine reports a configurable disguise material (the same
  one for every custom block by default), so `getType() == Material.X` identifies nothing and changes silently
  when the server owner edits CraftEngine's disguise setting. Always go through `isStation` / `stationOf` /
  `stationIdOf`, which resolve the real custom block state (detection is by the attached CraftEngine behavior,
  so a re-skinned or addon-provided station is still recognised). `FarmersDelightStation.defaultBlockId()` is
  the stock id FD ships each station under — not what `stationIdOf` returns for a re-skinned block.
- **Call on the region thread that owns the block** (Folia / Luminol): every method reads world state, so call
  from a listener for an event at that block, or a task scheduled with `runAtLocation`. Calling from another
  region, the global region, or an async task hits Paper's thread check and throws. A snapshot is a copy taken
  at the instant of the call (the records are immutable and write nothing back) — treat it as a reading, not a
  live handle. `null` means "not that station, or no block entity loaded".

### Knife drops — `api.loot.FarmersDelightKnifeDrops`

Register extra mob drops harvested with a knife at runtime (the rule set behind FD's ham / leather / feather /
string drops), for an addon that ships its own butchering items or a quest plugin adding a conditional drop.
A rule fires when a player kills an adult entity of the matching type with a matching tool and a chance roll
passes; there is one rule per entity type. Rules registered here persist across `/fd reload` (the reload
re-applies them on top of `config.yml`), so unregister on your plugin's disable.

```java
FarmersDelightKnifeDrops.register("pig", "myaddon:raw_ham", "myaddon:cooked_ham", 0.35, 0.05);
// full form adds per-rule tool matchers (item ids + "#tag" ids); empty/null falls back to the global knife list:
FarmersDelightKnifeDrops.register("cow", "myaddon:tallow", null, 0.20, 0.0,
        List.of("myaddon:cleaver"), List.of("minecraft:swords"));
FarmersDelightKnifeDrops.unregister("pig");                 // only removes rules this facade added
boolean has = FarmersDelightKnifeDrops.hasRule("cow");      // from any source (config / built-in / facade)
```

## Reloading is driven by FarmersDelight

Your addon needs **no command of its own**. FarmersDelight fires `FarmersDelightReloadEvent` on any
`/fd reload <target>`; listen for it and reload your config (see the example). Static cooking-pot /
cutting-board recipes declared in your CraftEngine pack are re-read by FarmersDelight on every reload.
Recipes you register at runtime should be (re)registered on `FarmersDelightWarmupEvent`, which fires once
CraftEngine has built its items — `CraftEngineReloadEvent` fires before that, so every recipe naming a custom
item is silently dropped.

## CraftEngine YAML conventions (match FarmersDelight)

- Organize **by type**, like FD: `items.yml`, `food_block.yml`, `blocks.yml`, `gui.yml`, `translations.yml`, `langs.yml`.
- `langs.yml` declares `lang#blocks` / `block_name:<namespace>:<id>` names for the CE Client Mod and Jade; keep it in sync with the resource pack language JSON for every block.
- **Block style only** — no inline `{ }` flow maps. Leave `item-name`/`model` unquoted; quote only when
  YAML requires it (a `#`-leading tag, or a trailing space).
- **No comments in shipping configs** (this template comments for teaching). FD's own configs are clean.
- Native CE recipe types: `shaped`, `shapeless`, `smelting`, `smoking`, `blasting`, `campfire_cooking`,
  `stonecutting`.
- Cooking-pot / cutting-board recipes are **not** CE recipes, but they are still pack YAML: declare them under
  `configuration/farmersdelight/cooking_pot_recipes.yml` (root `cooking_recipes`) and
  `configuration/farmersdelight/cutting_board_recipes.yml` (root `cutting_recipes`) — see the two example files
  in this template. CraftEngine hands those sections to FarmersDelight, so they need no addon code, show up in
  the recipe book, and are edited as data instead of Java. Use `FarmersDelightApi.registerCookingPotRecipe` /
  `registerCuttingBoardRecipeWithChances` only for recipes that must be decided at runtime.
- Custom blocks get collision from their host state: a solid `auto-state` host (`note_block`, `mushroom`)
  gives full-cube collision; a transparent host (`non_tintable_leaves`) collides but renders cleanly for
  non-cube models; `tripwire` is non-colliding (flat food blocks). Block right-click/break logic can be
  pure CE `events` (see FD's `food_block.yml`).

See [`configuration/items.yml`](src/main/resources/craftengine/fdaddon/configuration/items.yml) for a
commented example (custom food + on-eat effect, a vanilla-item behavior override, a shaped recipe).

## Custom blocks with interaction + per-block saved content

A custom block that *does something* and *remembers state per position* is split across three places —
all of it CraftEngine's own API. FarmersDelight publishes `api.registry.ContentRegistration` for callers
that want its id rules and its re-apply pass, but registering a block behaviour with CraftEngine directly is
equally valid; FD's own bridging covers recipes / scheduling / heat / XP. Compile against CE 26.9.1 and
verify symbols on 26.8.2–26.11 (26.11-SNAPSHOT was checked on 2026-11-28 and is a drop-in: FarmersDelight
compiles and boots against it without API changes). Stable class names alone do not guarantee API
compatibility; optional newer APIs need version checks and a fallback. Paper 1.21.5 is the compilation baseline.

1. **Block definition** — [`configuration/blocks.yml`](src/main/resources/craftengine/fdaddon/configuration/blocks.yml):
   `blocks.fdaddon:example_block` with `behavior: - type: fdaddon:example_block`, a `block_item` so it can
   be placed, and a shaped recipe. Collision comes from the host state (`auto-state: note_block` → solid).
   No block-entity declaration is needed — CraftEngine detects it from the behavior (see below).
2. **Behavior** — [`ExampleBlockBehavior.java`](src/main/java/com/example/fdaddon/ExampleBlockBehavior.java):
   `extends BlockBehavior implements EntityBlock`, overrides `useOnBlock(...)` for right-click logic, exposes
   a static `FACTORY`. Registered in `onLoad()` with `BlockBehaviors.register(Key.of("fdaddon:example_block"),
   FACTORY)` — do this *before* CraftEngine parses `blocks.yml`, since the config references it by id. The
   behavior is a **singleton** shared by all placed blocks, so it holds no per-block state; on interaction it
   looks up the block entity at the clicked position and acts on that block's controller.
3. **Per-block content** — [`ExampleBlockEntityController.java`](src/main/java/com/example/fdaddon/ExampleBlockEntityController.java):
   because the behavior implements `EntityBlock`, CraftEngine creates one `BlockEntityController` per placed
   block and **persists it inside the chunk**. You serialize your state in `saveCustomData(CompoundTag)` and
   restore it in `loadCustomData(CompoundTag)` — that's the whole persistence story. **Do not store block
   state in a side yml**; there's no plugin-managed save/load lifecycle to write. This is exactly how FD's
   cooking pot / skillet / stove keep their inventories and progress.
   To mark a block changed so CraftEngine re-saves it, call `blockEntity.world.blockEntityChanged(pos)`.
   For per-tick logic, override `createBlockEntityTicker(...)` on the controller.
4. **Storing items? Drop them safely.** A drop call that did not throw is not proof of delivery: Paper returns
   an entity wrapper even when another plugin cancels `ItemSpawnEvent`. Use
   [`DropSafety.spawnVerified(...)`](src/main/java/com/example/fdaddon/util/DropSafety.java) and only clear the
   stored stack after it returns true. On a break path, keep the undelivered stacks and cancel the break; on a
   removal path that cannot be vetoed (explosion, another plugin replacing the block), persist the remaining
   stacks to a recovery file — FD's `StationDropRecovery` / `DropRecoveryArchive` are the reference
   implementations. For handing a stack to a player, use FD's `ItemDelivery.tryGiveOrDrop`. It restores the
   player's inventory if an overflow drop is refused, so restore the source stack when it returns false.
5. **Container example** — `fdaddon:example_container` in `blocks.yml`, with
   [`ExampleContainerBehavior`](src/main/java/com/example/fdaddon/ExampleContainerBehavior.java),
   [`ExampleContainerController`](src/main/java/com/example/fdaddon/ExampleContainerController.java) and
   [`ExampleContainerBreakListener`](src/main/java/com/example/fdaddon/listener/ExampleContainerBreakListener.java):
   two item slots persisted through `ItemStackUtils`, right-click with an item to store one and with an empty
   hand to take one back. The break listener checks both region owners and `CONTAINER_FLAG` before
   dropping items. A missing controller or a refused drop cancels the break. `onRemove()` (explosion, another plugin replacing the
   block) drops what it can and writes the rest to
   `plugins/FDAddonTemplate/container-drop-recovery/*.nbt`. The example calls `ItemDelivery.tryGiveOrDrop`
   directly when returning an item to a player. The controller reserves the original slot until delivery
   is confirmed. On refusal it restores the original stack and count, even next to an unreadable slot.
   Unreadable slots retain their data and original version, including empty or malformed tags. The reusable pieces are
   [`StoredContents`](src/main/java/com/example/fdaddon/util/StoredContents.java) (slots +
   confirmed drop), [`DropSafety`](src/main/java/com/example/fdaddon/util/DropSafety.java) (verified spawn) and
   [`DropRecoveryArchive`](src/main/java/com/example/fdaddon/util/DropRecoveryArchive.java) (compressed-NBT
   archive). `StoredContentsTest`, `DropRecoveryArchiveTest`, `ExampleContainerPersistenceTest` and `ExampleContainerWiringTest` cover the failure
   paths.

## Building a full station

The three parts above cover the block itself. A station with a container GUI, recipe book and editor composes the
api types instead of copying FarmersDelight's station classes; the wiring order (scheduler, `ContainerGuiKernel`,
`RecipeType`, editor, protection, tags, events) is documented in the wiki's
[Building an addon station](https://github.com/IOVEYOUMC0/FarmersdelightPluginWiKi/blob/main/api-docs/en/station-kit.md)
page. Reference implementations to read: Brewin' And Chewin's keg (`KegManager`, `KegRecipeType`), Crabber's
Delight's crab trap (`CrabTrapBlockEntityController`) and Barbeque's Delight's grill (`StationBlockEntity`).

## Debug tooling — plug into /fd debugtools

Register an extension with DebugToolRegistry in onEnable. FD must be built with -PdebugTools=true to expose these commands; /fd stats remains available in the normal build.

```text
/fd debugtools place <target> [count] [spacing] [layers]
/fd debugtools activate <target>
/fd debugtools test <target|all> [count] [ticks]
/fd debugtools recipe place <target|all> <recipeId> [count]
/fd debugtools recipe random <target|all> [count]
/fd debugtools recipe validate
/fd debugtools undo
/fd stats addon <name>
```

See [ExampleDebugExtension.java](src/main/java/com/example/fdaddon/debug/ExampleDebugExtension.java). Implement name(), declare supportsPlacement()/supportsActivation(), and provide only the callbacks the block needs:

- place(..., undo): capture the original state with undo.capture(loc) before modifying it. FD supplies one position per scheduled operation; keep the work on that position's owning region.
- activateAt(player, location): activate the supplied position in the player's latest debug batch. The overload with an item resolver is available for filling inputs. Do not scan every registered block; the old activate(player) callback is not used.
- recipeIds() and recipe(id, resolver): optional for processing stations. Resolve a complete valid setup before placement, preserve quantities and fluid requirements, and use the station's own rules for virtual fluid outputs. A functional block with no processing recipe can still support activation; leave recipeIds() empty.
- status(player): concise MiniMessage lines returned by /fd stats addon <name>.
- cleanupBeforeUndo(location): release tracking for that position. FD handles block restoration; do not manually erase unrelated blocks or saved data.

all selects only targets supporting the requested operation. activate all still operates on the player's latest batch; it does not activate production blocks across the world. Activation does not independently undo already consumed or collected items.

`test` places, fills and activates, then verifies the outcome: built-in stations are read back through their controllers, addon targets are counted by the `activateAt` return value. A fill or activation that did not take effect counts as failed (`activated N, M failed`) and is logged instead of being reported as a success.

## Credits

This template has no upstream mod: it is an original project by the FarmersDelight authors, written for
addons that build on the FarmersDelight plugin.

- FarmersDelight plugin: https://github.com/IOVEYOUMC0/Farmersdelight-Plugin
- Addon-facing API docs (`api-docs/`): https://github.com/IOVEYOUMC0/FarmersdelightPluginWiKi

The contract this template compiles against is `com.huidu.farmersdelight.api`; everything outside that
package is internal to the plugin and may change.

## Licence — read before you ship

This template ships the **GNU Affero General Public License v3.0** (`LICENSE`), the same licence as the
FarmersDelight plugin it builds against, and the FarmersDelight api artifact it compiles against (built from
the sibling checkout, or a pinned public revision of that same repository) is distributed
under that licence too.

AGPL-3.0 is strongly copyleft: an addon that links against the FarmersDelight API must itself be released
under AGPL-3.0, and if you run a modified version as a network service you must offer the corresponding
source to its users. If that does not suit your project, do not copy this template — get the addon
licensed differently from the FarmersDelight authors first.

The template's own example code is a starting point only: delete the demo content and replace it with
yours.
