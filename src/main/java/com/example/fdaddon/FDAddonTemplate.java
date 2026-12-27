package com.example.fdaddon;

import com.example.fdaddon.advancement.ExampleAdvancementListener;
import com.example.fdaddon.advancement.ExampleAdvancements;
import com.example.fdaddon.buff.ExampleBuffBossbar;
import com.example.fdaddon.buff.ExampleCustomBuff;
import com.example.fdaddon.debug.ExampleDebugExtension;
import com.example.fdaddon.display.ExampleItemDisplayManager;
import com.example.fdaddon.listener.ExampleContainerBreakListener;
import com.example.fdaddon.listener.ExampleFarmersDelightEventsListener;
import com.example.fdaddon.listener.ExampleProtectionListener;
import com.example.fdaddon.listener.ExampleReloadListener;
import com.huidu.farmersdelight.api.util.RequiredPluginWatchdog;
import com.example.fdaddon.recipe.ExampleRecipeFiller;
import com.example.fdaddon.rule.ExampleRecipeCondition;
import com.example.fdaddon.rule.ExampleStationRule;
import com.example.fdaddon.util.AddonLang;
import com.example.fdaddon.util.ExampleConfigBootstrap;
import com.example.fdaddon.util.ExampleFoodEffectRegistrar;
import com.example.fdaddon.util.ExampleTooltipCustomizer;
import com.huidu.farmersdelight.api.FarmersDelightApi;
import com.huidu.farmersdelight.api.block.CookingPotSnapshot;
import com.huidu.farmersdelight.api.block.FarmersDelightBlocks;
import com.huidu.farmersdelight.api.buff.CustomBuffRegistry;
import com.huidu.farmersdelight.api.util.PluginManagerGuard;
import com.huidu.farmersdelight.api.util.ProtectionCompat;
import com.huidu.farmersdelight.api.advancement.FarmersDelightAdvancements;
import com.huidu.farmersdelight.api.item.FarmersDelightItems;
import com.huidu.farmersdelight.api.recipe.FarmersDelightRecipeDiscovery;
import com.huidu.farmersdelight.api.recipe.FarmersDelightRecipes;
import com.huidu.farmersdelight.api.recipe.RecipeInfo;
import com.huidu.farmersdelight.api.compat.ce.ContentRegistration;
import com.huidu.farmersdelight.api.resource.CraftEngineResources;
import com.huidu.farmersdelight.api.rule.RecipeConditions;
import com.huidu.farmersdelight.api.rule.StationRules;
import com.huidu.farmersdelight.api.scheduler.ApiTask;
import com.huidu.farmersdelight.api.text.FarmersDelightMessages;
import com.huidu.farmersdelight.api.text.FarmersDelightText;
import com.huidu.farmersdelight.api.world.WorldBlockKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;

/**
 * Example addon for the FarmersDelight (CraftEngine) plugin.
 *
 * Architecture, in three sentences:
 *   - CraftEngine defines your custom items/blocks/recipes from YAML (resources under
 *       craftengine/<namespace>/); this addon bundles them and releases
 *       them into CraftEngine's resource folder on first load.
 *   - FarmersDelight exposes its supported surface as a facade, FarmersDelightApi, for the things CE
 *       can't do alone — registering cooking-pot / cutting-board recipes, showing recipes in FD's recipe
 *       book, Folia-safe scheduling, heat-source queries, and crafting XP.
 *   - You write the gameplay glue in Java against api.** ONLY (see README — never touch FD internals:
 *       the api jar does not contain them, and they change between releases).
 *
 * This class wires together the addon's modules. Look at the dedicated classes for examples of the
 * common patterns:
 *   - ExampleAdvancements + ExampleAdvancementListener — advancement tab with a
 *       simple child and a multiTask challenge, awarded on FD's ProduceEvent + vanilla consume events.
 *   - ExampleReloadListener — bridges FarmersDelightReloadEvent and
 *       FarmersDelightWarmupEvent to reloadAddon / the recipe hooks.
 *   - ExampleFoodEffectRegistrar — config-driven Comfort / Nourishment registration.
 *   - ExampleBlockBehavior + ExampleBlockEntityController — a custom block with per-block
 *       state persisted via a CE block entity.
 *   - ExampleContainerBehavior + ExampleContainerController — a custom container: item storage, verified
 *       drops, a break listener that vetoes a refused drop and a recovery archive for unavoidable removals.
 *   - ExampleRecipeType — a custom recipe type with its own book layout.
 *
 * Delete or rename what you don't need.
 */
public final class FDAddonTemplate extends JavaPlugin {

    // Recipe ids you register should be namespaced to your addon so they never clash with other addons.
    public static final String NS = "fdaddon";

    // WorldGuard StateFlags registered via ProtectionCompat.registerCustomFlag. Admins gate placing, breaking
    // and interacting with your custom block per region; a null flag would query only the master flag.
    public static final String EXAMPLE_FLAG = NS + "-example";
    // The container example gets its own flag so an operator can protect the two blocks differently.
    public static final String CONTAINER_FLAG = NS + "-example-container";

    private ApiTask heartbeat;
    private ExampleConfigBootstrap configBootstrap;
    private ExampleDebugExtension debugExtension;
    private final ExampleFoodEffectRegistrar foodEffects = new ExampleFoodEffectRegistrar();
    private final ExampleCustomBuff exampleBuff = new ExampleCustomBuff();
    private ExampleItemDisplayManager displays;
    private ExampleBuffBossbar buffBossbar;
    private ApiTask buffBossbarTask;

    @Override
    public void onLoad() {
        // This is the first FD-dependent statement in the addon. A copied template may run beside an FD build
        // older than api revision 4 / compat-ce; probe first so the direct api.compat.ce references below never
        // throw NoClassDefFoundError before onEnable has a chance to disable cleanly.
        if (!TemplateApiProbe.supportsRequiredApi()) {
            getLogger().warning("FarmersDelight api revision >= 4 with compat-ce, item-delivery-receipts, and "
                    + "owned-addon-registrations is required; "
                    + "this addon will be disabled in onEnable.");
            return;
        }
        configBootstrap = new ExampleConfigBootstrap(this);
        // Register the custom block behavior with CraftEngine BEFORE it parses blocks.yml, which references
        // the behavior by id: CraftEngine resolves that id while it reads the file, so a registration made
        // later never reaches that parse. ContentRegistration registers into the same registry, rejects an
        // id outside your own namespace and an id that is already taken instead of replacing it, and its
        // isRegistered check keeps a second registration pass in the same JVM from being rejected as a
        // duplicate (a repeat without the guard would fail the load).
        Key exampleBlock = Key.of(NS + ":example_block");
        if (!ContentRegistration.isRegistered(exampleBlock)) {
            ContentRegistration.registerBlockBehavior(this, exampleBlock, ExampleBlockBehavior.FACTORY);
        }
        // Second example: a container block with item storage and a loss-proof drop path. The behavior id is
        // referenced from blocks.yml exactly like the counter block above.
        Key exampleContainer = Key.of(NS + ":example_container");
        if (!ContentRegistration.isRegistered(exampleContainer)) {
            ContentRegistration.registerBlockBehavior(this, exampleContainer, ExampleContainerBehavior.FACTORY);
        }
        // Copy this addon's bundled CraftEngine resources into plugins/CraftEngine/resources/<namespace>/
        // (install-if-missing). Do this in onLoad so the files exist before CraftEngine scans them.
        if (getConfig().getBoolean("craftengine-resources.auto-completion", true)) {
            CraftEngineResources.release(this, NS);
        }

        // Register a WorldGuard StateFlag so admins can gate your custom block per region. FD's
        // ProtectionCompat maps it across FD's flags plus every AntiGriefLib-backed land plugin, so the
        // same gate protects territory even without WorldGuard. Must run in onLoad, before WG locks its
        // registry. Guard on FD being loaded, since the facade lives inside the FarmersDelight plugin.
        if (getServer().getPluginManager().getPlugin("FarmersDelight") != null) {
            ProtectionCompat.registerCustomFlag(EXAMPLE_FLAG);
            ProtectionCompat.registerCustomFlag(CONTAINER_FLAG);
        }
    }

    /** JVM-lifetime guard against /reload + hot disable (property persists across classloader recreation). */
    private static final String RELOAD_GUARD_PROPERTY = "fdaddon.enabled.in.this.jvm";

    @Override
    public void onEnable() {
        if (configBootstrap == null) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (System.getProperty(RELOAD_GUARD_PROPERTY) != null) {
            getLogger().severe("==================================================================");
            getLogger().severe(" PLEASE DO NOT /reload OR HOT-DISABLE this addon.");
            getLogger().severe(" CraftEngine behaviors are registered in onLoad and stay bound");
            getLogger().severe(" to the old classloader, so a re-enable runs half-wired.");
            getLogger().severe(" To apply config changes: /stop then start the server again.");
            getLogger().severe("==================================================================");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        System.setProperty(RELOAD_GUARD_PROPERTY, "1");

        // onLoad skipped all FD-dependent registration when the runtime API was too old. Disable cleanly here
        // before AddonLanguage/config bootstrap touch any api class that an old FD does not have.
        if (!TemplateApiProbe.supportsRequiredApi()) {
            getLogger().severe("FarmersDelight api revision >= 4 with compat-ce, item-delivery-receipts, and "
                    + "owned-addon-registrations is required; disabling this addon.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();
        // Resolve console-message language from the bundled lang files before any addon log line is emitted.
        AddonLang.init(this);
        // Bring an operator's existing config.yml up to date (renames / retires / additive merge) before any
        // value is read. Runs even if FarmersDelight turns out to be unavailable — it only touches your file.
        configBootstrap.updateConfig();

        // ALWAYS guard api use with isAvailable(): it's true only when FarmersDelight is present + enabled.
        // Disable, do not merely return. onLoad already handed this addon's block and furniture behaviors
        // to CraftEngine, so the blocks still work for players -- but with no listeners registered their
        // GUIs open with nothing cancelling clicks or writing edits back, which is an item duplication
        // bug. A half-enabled addon is worse than a disabled one.
        if (!FarmersDelightApi.get().isAvailable()) {
            getLogger().warning(AddonLang.get("fdaddon.farmersdelight_unavailable"));
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        // Count this addon's CraftEngine blocks in FarmersDelight's block-state usage report.
        if (FarmersDelightApi.get().hasFeature("addon-descriptions")) {
            TemplateApiProbe.describe(this);
        }
        FarmersDelightApi.get().registerAddonBlockNamespace(NS);

        // Optional: register a composable FD recipe condition. Conditions are global in phase one;
        // scope by RecipeContext.recipeType()/recipeId() when only your recipes should be gated.
        RecipeConditions.register(ExampleRecipeCondition.INSTANCE);
        StationRules.register(ExampleStationRule.INSTANCE);

        // Version + feature gating. isAvailable() answers "is FD running"; apiVersion() / hasFeature() answer
        // "does this FD build expose the surface I compiled against". Prefer these over the plugin's version
        // string: the api version tracks the addon-facing surface, the plugin version tracks content. On a
        // build older than the one that introduced them the call throws NoSuchMethodError — catch it and treat
        // it as revision 0, pre-versioning. hasFeature(id) is the direct probe for one capability.
        int apiVersion;
        try {
            apiVersion = FarmersDelightApi.get().apiVersion();
        } catch (NoSuchMethodError pre) {
            apiVersion = 0;
        }
        boolean hasStationQuery = apiVersion >= 1 && FarmersDelightApi.get().hasFeature("station-query");

        // 1) Register your addon's recipe TYPE so its recipes can be shown in a recipe book. ExampleRecipeType
        //    also provides its OWN book layout (list/detail) — see showRecipes() to open it independently.
        FarmersDelightApi.get().registerRecipeType(new ExampleRecipeType());
        registerCommand("fdaddon-discover", AddonLang.get("fdaddon.discover.description"), (source, args) -> {
            if (!(source.getSender() instanceof Player player)) {
                source.getSender().sendMessage(PlainTextComponentSerializer.plainText()
                        .serialize(AddonLang.component("fdaddon.discover.player_only")));
            } else if (args.length != 0) {
                player.sendMessage(AddonLang.component("fdaddon.discover.usage")
                        .hoverEvent(Component.text(AddonLang.get("fdaddon.discover.description")))
                        .clickEvent(ClickEvent.suggestCommand("/fdaddon-discover")));
            } else {
                recipeDiscovery(player);
            }
        });

        // 2) Cooking-pot / cutting-board recipes need no code here: they live in this addon's CraftEngine
        //    pack under configuration/farmersdelight/, which CraftEngine hands to FarmersDelight once its
        //    items are built. Runtime-decided recipes are registered from a FarmersDelightWarmupEvent
        //    handler instead — see ExampleReloadListener, which also handles /fd reload.
        getServer().getPluginManager().registerEvents(new ExampleReloadListener(this), this);

        // 3) Folia-safe scheduling example: a repeating task. runRepeating returns an ApiTask handle.
        heartbeat = FarmersDelightApi.get().runRepeating(this::onHeartbeat, 20L, 20L * 60L);

        // 4) Custom food effects: read item-id → duration mappings from config.yml's `food-effects` section
        //    and register them with FD. Reload-safe — applies again on /fd reload.
        foodEffects.apply(getConfig().getConfigurationSection("food-effects"));
        getLogger().info(AddonLang.get("fdaddon.food_effects_loaded",
                "count", foodEffects.registeredCount()));

        // 5) Advancement tab (needs UltimateAdvancementAPI): builds a tree with a root, a simple child,
        //    and a multiTask challenge. The listener awards them on FD's ProduceEvent + vanilla consume.
        //    WARNING: this tab's icons are vanilla items, so registering at onEnable is safe. If your
        //    icons are CraftEngine custom items, register the tab from a FarmersDelightWarmupEvent
        //    handler instead: CE items do not exist at onEnable, so every icon built then silently
        //    falls back to its Material and stays wrong for the whole session.
        ExampleAdvancements.register(getLogger());
        getServer().getPluginManager().registerEvents(new ExampleAdvancementListener(), this);

        // 6) /fd debugtools integration: lets admins mass-place / mass-activate / status / undo this
        //    addon's blocks through FD's existing debug command. Safe to register even on a non-debug
        //    FD build (the registry is dormant and the methods are never called).
        var extension = new ExampleDebugExtension();
        if (TemplateApiProbe.registerDebugExtension(extension)) {
            debugExtension = extension;
        }

        // 7) Custom buff + boss bar: register a persistent addon buff so FD's milk-cure listener and its
        //    join/quit persistence lifecycle drive it, then push its readout to FD's boss-bar channel each
        //    tick. FD owns the master boss-bar toggle/layout in its config; the addon only pushes state.
        CustomBuffRegistry.register(exampleBuff);
        buffBossbar = new ExampleBuffBossbar(this, exampleBuff);
        buffBossbarTask = FarmersDelightApi.get().runRepeating(buffBossbar::tick, 20L, 10L);

        // 8) Packet item displays: floating items rendered to nearby players with no real entity. The manager
        //    keeps them in a DisplayGroup, which declares the handles live for the /fd cleanup orphan
        //    sweep, so there is no listener to register here.
        displays = new ExampleItemDisplayManager(this);

        // 9) FarmersDelight lifecycle event bridges: cleanup / migrate / warmup / cooking-experience.
        getServer().getPluginManager().registerEvents(
                new ExampleFarmersDelightEventsListener(getLogger()), this);

        // 9b) Region protection for place and break. ExampleBlockBehavior gates interaction, but CraftEngine
        //     fake blocks never fire the vanilla break event and placement is reported through its own event,
        //     so the addon flag only covers all three paths when both events are gated here too. See
        //     ExampleProtectionListener for the two events.
        getServer().getPluginManager().registerEvents(new ExampleProtectionListener(), this);
        // 9c) Break path for the container example: a refused spawn cancels the break so the block keeps the
        //     undelivered stacks. Removal that cannot be cancelled is handled by the controller's onRemove().
        getServer().getPluginManager().registerEvents(new ExampleContainerBreakListener(), this);

        // 10) Guard against a live plugin-manager reload/unload (PlugMan and friends), which leaves
        //     CraftEngine-bound lambdas throwing after the classloader goes away. FD's guard cancels the
        //     destructive command and tells the sender to /stop instead. Pass your plugin name.
        getServer().getPluginManager().registerEvents(new PluginManagerGuard(getName()), this);

        // 11) Cascade a runtime disable of a required plugin: if FarmersDelight or CraftEngine goes down
        //     while the server keeps running, every task and listener here would start throwing
        //     NoClassDefFoundError. Disable this addon cleanly instead, one level below FD's own watchdog.
        getServer().getPluginManager().registerEvents(new RequiredPluginWatchdog(this), this);

        // One boot line: the addon version and the FD api revision a support request needs. Per-feature detail
        // belongs in that feature's own debug output, not in the startup log.
        getLogger().info(AddonLang.get("fdaddon.enabled",
                "version", getPluginMeta().getVersion(),
                "api_version", apiVersion,
                "station_query", hasStationQuery));
    }

    @Override
    public void onDisable() {
        if (configBootstrap == null) return;
        if (heartbeat != null) {
            heartbeat.cancel();
        }
        if (buffBossbarTask != null) {
            buffBossbarTask.cancel();
        }
        if (TemplateApiProbe.supportsRequiredApi() && FarmersDelightApi.get().isAvailable()) {
            // Clean up what you registered. ContentRegistration/Language/namespace are held by FD's class
            // loader; without these calls a disabled addon keeps its plugin/class loader reachable and a later
            // FD reload can replay stale content factories.
            ContentRegistration.unregisterAll(this);
            FarmersDelightApi.get().unregisterAddonBlockNamespace(NS);
            AddonLang.uninstall();
            FarmersDelightApi.get().unregisterRecipeType(NS + ":example");
            CustomBuffRegistry.unregister(exampleBuff);
            for (Player p : getServer().getOnlinePlayers()) {
                if (buffBossbar != null) buffBossbar.hide(p);
            }
            if (displays != null) displays.hideAll();
            foodEffects.clear();
            ExampleAdvancements.unregister();
            RecipeConditions.unregister(ExampleRecipeCondition.ID);
            StationRules.unregister(ExampleStationRule.ID);
        }
        TemplateApiProbe.unregisterDebugExtension(debugExtension);
        debugExtension = null;
    }

    /**
     * Reload everything driven by this addon's config. Called by ExampleReloadListener on
     * /fd reload all. The reason argument is for logging only — split it out if you want
     * fine-grained reloads (effects-only vs. everything).
     */
    public void reloadAddon(String reason) {
        reloadConfig();
        AddonLang.reload();
        foodEffects.apply(getConfig().getConfigurationSection("food-effects"));
        getLogger().info(AddonLang.get("fdaddon.food_effects_loaded",
                "count", foodEffects.registeredCount()));
        getLogger().info(AddonLang.get("fdaddon.reloaded", "reason", reason));
    }

    // ── Recipe registration via the FD API ──────────────────────────────────────────────────────
    // Static cooking-pot and cutting-board recipes do NOT belong here. Declare them in this addon's
    // CraftEngine pack instead, under
    //   craftengine/<namespace>/configuration/farmersdelight/cooking_pot_recipes.yml
    //   craftengine/<namespace>/configuration/farmersdelight/cutting_board_recipes.yml
    // with the `cooking_recipes` / `cutting_recipes` root keys — see those two files for a worked example.
    // CraftEngine hands those sections to FarmersDelight, which registers them once its items are built, so
    // the recipes need no code, appear in the recipe book, and are updated by editing YAML rather than Java.
    //
    // Register through the api only for recipes that must be decided at runtime (data another plugin feeds
    // in, per-player or time-based content): FarmersDelightApi.registerCookingPotRecipe /
    // registerCuttingBoardRecipeWithChances, or api.recipe.AddonRecipeFiles for a whole operator-editable
    // file. Both take effect once CraftEngine items exist, so call them from FarmersDelightWarmupEvent —
    // CraftEngineReloadEvent fires too early and every recipe naming a custom item is silently dropped.

    // ── Other api capabilities ───────────────────────────────────────────────────────────────────
    private void onHeartbeat() {
        // Example: nothing to do here — see the methods below for what the api offers.
    }

    /** Open the recipe book for a player (e.g. from your own block/GUI). */
    public void showRecipes(Player player) {
        // Independent book: opens straight to YOUR type using the layouts ExampleRecipeType provides — never
        // a shared category menu with other addons. The RecipeFiller adds a "Fill" button; construct a fresh
        // one per open, bound to the station the book was opened from, so Fill/back target that station.
        FarmersDelightApi.get().openRecipeBook(player, ExampleRecipeType.TYPE_ID, new ExampleRecipeFiller());
        // Alternatives:
        //   openRecipeBook(player)                 -> FD's shared book, read-only (all registered types).
        //   openRecipeBook(player, filler)         -> shared book with a Fill button.
    }

    /** Heat-source queries (e.g. for your own cooking block): is this block a configured heat source? */
    public boolean isHeated(Block below) {
        FarmersDelightApi api = FarmersDelightApi.get();
        return api.isHeatSource(below) || api.isConductor(below);
    }

    /** Folia-safe scheduling: run on the region that owns a location (immediate on Paper). */
    public void doAtBlock(Location loc, Runnable task) {
        FarmersDelightApi.get().runAtLocation(loc, task);
        // Also available: runLaterAtLocation(loc, task, delayTicks) and runRepeating(task, delay, period).
    }

    /** Awards configured vanilla or CE leveler experience and fires the experience event. */
    public void rewardCraft(Player player, Location at, ItemStack result) {
        FarmersDelightApi.get().awardCraftingExperience(player, at, result, 1.0, NS + ":example_stew");
    }

    /** Item helpers — CraftEngine-aware id resolution + matching (use these instead of raw Material checks). */
    public void itemHelpers(ItemStack stack) {
        String id = FarmersDelightItems.idOf(stack);                 // "ns:id" (custom) or "minecraft:<material>"
        boolean isCarrot = FarmersDelightItems.matchesId(stack, "minecraft:carrot");
        boolean isLog = FarmersDelightItems.matchesTag(stack, "minecraft:logs");
        boolean custom = FarmersDelightItems.isCustomItem(stack);    // true for a CraftEngine custom item
        String customId = FarmersDelightItems.customIdOf(stack);     // custom id, or null for vanilla
        ItemStack remainder = FarmersDelightItems.craftingRemainderOf(stack); // e.g. bucket from a milk bucket
        getLogger().fine(id + " carrot=" + isCarrot + " log=" + isLog + " custom=" + custom
                + " customId=" + customId + " remainder=" + remainder);
    }

    /** Read-only recipe queries: list FD's cooking-pot / cutting-board recipes and inspect one as a RecipeInfo. */
    public void recipeQueries() {
        for (String id : FarmersDelightRecipes.cookingPotRecipeIds()) {
            RecipeInfo info = FarmersDelightRecipes.cookingPotRecipe(id);
            if (info != null) {
                getLogger().fine(id + " ingredients=" + info.ingredients() + " results=" + info.results()
                        + " time=" + info.cookTimeTicks() + " xp=" + info.experience());
            }
        }
    }

    /**
     * Read-only block station-query: identify a FarmersDelight station and read what it currently holds.
     * NEVER identify a station by Material (CraftEngine reports a disguise material that identifies nothing);
     * go through FarmersDelightBlocks. Call on the region thread that owns the block (inside a listener for an
     * event at that block, or a task scheduled with runAtLocation) — every method reads world state and will
     * throw on Folia if called from the wrong region. A snapshot is a copy taken at the instant of the call,
     * not a live handle.
     */
    public void readCookingPot(Block block) {
        if (!FarmersDelightBlocks.isStation(block)) {
            return; // not one of the four FarmersDelight stations
        }
        // stationOf(block) tells you WHICH station (COOKING_POT / CUTTING_BOARD / SKILLET / STOVE); the
        // snapshot getters (cookingPot / cuttingBoard / skillet / stove) return null for the wrong station.
        CookingPotSnapshot pot = FarmersDelightBlocks.cookingPot(block);
        if (pot == null) {
            return; // not a cooking pot, or its chunk / block entity is not loaded
        }
        getLogger().fine("Cooking pot at " + pot.location() + " cooking=" + pot.cooking()
                + " recipe=" + pot.recipeId() + " progress=" + pot.progressFraction()
                + " heated=" + pot.heated() + " ingredients=" + pot.ingredients().size());
    }

    /** Rich text + player messages: render templates with {key} placeholders, <l10n:key>/<lang:key> tags
     * (per-viewer locale), CraftEngine <image:ns:id>/<shift:N> glyphs, and MiniMessage + legacy colors. */
    public void textAndMessages(Player player) {
        FarmersDelightMessages.send(player, "<green>Hello {name}!", Map.of("name", player.getName()));
        FarmersDelightMessages.actionBar(player, "<gold>Saved");
        FarmersDelightMessages.title(player, "<aqua>Title", "<gray>Subtitle", 10, 40, 10, Map.of());
        Component rendered = FarmersDelightText.render("<yellow>x{n}", player, Map.of("n", "3"));
        // Build a GUI icon with a rendered name + lore (shares FD's rendering: l10n tags, glyphs, colors):
        ItemStack icon = FarmersDelightItems.buildIcon("minecraft:apple", "<gold>Shiny Apple",
                List.of("<gray>Line one", "<gray>Line two"), player, Map.of());
        getLogger().fine("rendered=" + rendered + " icon=" + icon);
    }

    /** Recipe discovery (lock/unlock; off by default): unlock a recipe for a player or check its state. */
    public void recipeDiscovery(Player player) {
        if (!FarmersDelightRecipeDiscovery.isEnabled()) {
            player.sendMessage(AddonLang.component("fdaddon.discover.disabled"));
            return;
        }
        FarmersDelightRecipeDiscovery.unlock(player, ExampleRecipeType.TYPE_ID, ExampleRecipeType.STEW_ID);
        if (FarmersDelightRecipeDiscovery.isUnlocked(player, ExampleRecipeType.TYPE_ID, ExampleRecipeType.STEW_ID)) {
            showRecipes(player);
        } else {
            player.sendMessage(AddonLang.component("fdaddon.discover.pending"));
        }
    }

    /** Advancements: grant / check on your addon tab. The ExampleAdvancements helper wraps the
     * tab-id boilerplate; the listener handles automatic awarding on player actions. */
    public void advancements(Player player) {
        ExampleAdvancements.award(player, ExampleAdvancements.FIRST_STEW);
        boolean done = ExampleAdvancements.has(player, ExampleAdvancements.FIRST_STEW);
        // For FD's own tab (not your addon's): FarmersDelightAdvancements.award(player, "master_chef").
        FarmersDelightAdvancements.award(player, "master_chef");
        getLogger().fine("first_stew=" + done);
    }

    /** Apply the example custom buff (level 1, 60s). FD's boss-bar feed renders it while it is active; FD's
     * milk-bottle cure can clear it, and it survives a rejoin via the buff's saveState/restoreState. */
    public void giveExampleBuff(Player player) {
        // Direct call, or generically by id: CustomBuffRegistry.apply(player, ExampleCustomBuff.ID, 1, 60).
        exampleBuff.apply(player, 1, 60);
    }

    /** Show a floating item at a location via FD's packet display API (no real entity is spawned). */
    public void showFloatingItem(Location where, ItemStack item) {
        if (where.getWorld() == null) {
            return;
        }
        if (displays == null) {
            return;
        }
        String anchor = WorldBlockKey.of(where.getWorld(),
                where.getBlockX(), where.getBlockY(), where.getBlockZ());
        displays.show(anchor, where, item);
        // Calling show again with the same anchor moves or re-items it; displays.hide(anchor) removes it.
    }

    /** Encode a fill level into a CraftEngine item's damage bar and hide the numeric durability line. */
    public ItemStack asFluidMeter(ItemStack craftEngineItem, int capacityMb, int amountMb) {
        return ExampleTooltipCustomizer.encodeAsMeter(craftEngineItem, capacityMb, amountMb);
    }
}
