<h1 align="center">FarmersDelight Addon Template</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.21.5%2B-3fb950" alt="Minecraft 1.21.5+">
  <img src="https://img.shields.io/badge/CraftEngine-26.9.1-5865F2" alt="CraftEngine 26.9.1">
  <img src="https://img.shields.io/badge/Java-21-orange" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-blueviolet" alt="Folia supported">
  <img src="https://img.shields.io/badge/API-com.huidu.farmersdelight.api-blue" alt="附属 API">
</p>

<p align="center">
  <a href="README.md">English</a> | <b>简体中文</b>
</p>

<p align="center"><i>面向 FarmersDelight 附属的复制即用模板，附带一个注释完整的示例插件。</i></p>

---

## 关于

一个精简且注释完整的起始模板，用于在 **FarmersDelight**（CraftEngine）插件之上构建你自己的扩展（addon）。复制此文件夹，重命名命名空间，然后替换示例内容即可。

## 扩展的整体结构

```
CraftEngine  ── defines custom items / blocks / furniture / models / recipes from YAML
FarmersDelight ── server-side gameplay + a stable public API (com.huidu.farmersdelight.api.**)
Your addon   ── bundles CraftEngine YAML  +  Java glue that calls the FarmersDelight api
```

三个部分，三种职责：

1. **CraftEngine YAML**（`src/main/resources/craftengine/<namespace>/`）—— 你的物品、方块、食物方块、配方、GUI、图片、翻译。`CraftEngineResources` 会在首次加载时将它们复制到 `plugins/CraftEngine/resources/<namespace>/`（缺失则安装）。
2. **FarmersDelight API**（`FarmersDelightApi`）—— CraftEngine 单独无法完成的部分：炖锅 / 切菜板配方、游戏内配方书、Folia 安全调度、热源查询、合成经验。
3. **你的 Java 代码** —— 玩法粘合层。参见 [`FDAddonTemplate.java`](src/main/java/com/example/fdaddon/FDAddonTemplate.java)。

## API 边界规则（务必阅读）

FarmersDelight 现在**不做混淆**（整个插件就是一份开源构建），所以必须待在
`com.huidu.farmersdelight.api.**` 里的理由不再是"类名会被改"，而是**这条边界本身**：

- 在你的扩展中**只**引用 `com.huidu.farmersdelight.api.**`。绝不要 import FD 的内部类（管理器、GUI、工具类）：你编译用的 api jar 里根本没有这些类，内部 import 连编译都过不去；而内部实现任何版本都可能变，也没有任何测试为附属保证它。
- 用以下命令审查：`grep -rn "com.huidu.farmersdelight" src` → 每一处命中都必须是 `…api…`。
- CraftEngine 和 Paper 的类可以直接使用（它们是独立项目，有自己的稳定性规则）。

## 构建配置

1. FarmersDelight API 现在是普通依赖，在 `settings.gradle.kts` 中声明为 `com.huidu.farmersdelight:farmersdelight-plugin:<version>`，有两条通道：
   * **本地检出（首选）**。把 FarmersDelight 仓库检出为**同级目录**（`../FarmersDelight`）。Gradle 复合构建会使用这个检出的 API，请确认源码提供下文所列能力。
   * **独立检出**。安装 Git 与 JDK 21，联网运行 `./gradlew build`。Gradle 会拉取 `gradle/version.properties` 中固定的 [FD 公开提交](https://github.com/IOVEYOUMC0/Farmersdelight-Plugin/commit/fb4301dbd62b843b4a8a2e0df8e5cd8ecc9de384) 并在本地构建 API，无需预装 Maven API 制品。

2. `./gradlew build`（或 `shadowJar`）→ **`build/libs/fdaddontemplate-<version>.jar`**。
3. 将该 jar 放入 `plugins/` 目录，与 FarmersDelight + CraftEngine 并列。本插件使用 `paper-plugin.yml`，其中的 `dependencies.server` 条目（`CraftEngine` 与 `FarmersDelight`，均为 `load: BEFORE`、`required: true`、`join-classpath: true`）负责加载顺序与类路径访问。

运行模板需要 FD 的 API 修订号至少为 4，且同时提供 `compat-ce` 和 `item-delivery-receipts`。
缺少所需能力时，模板会跳过注册并停用自身。

### 进服验证配方发现

在 FarmersDelight 配置中开启 `recipes.discovery.enabled`，执行 `/fd reload`，再以玩家身份运行
`/fdaddon-discover`。命令会解锁附属配方书中的 `example_stew` 并打开该书。

验证标签触发时，使用支持 `discover-on-tags` 的 FarmersDelight，并开启
`recipes.discovery.unlock-on-obtain`。附属包中的 `fdaddon:cherry_tomato` 声明了
`c:crops/tomato`。用尚未解锁番茄酱的玩家测试，通过 `/ce give <玩家> fdaddon:cherry_tomato 2`
拿到两个樱桃番茄，丢到地上再拾取。首次拾取会解锁番茄酱，可在 `/fd recipes` 查看。重复拾取
只保留原有解锁记录。把两个樱桃番茄放进有热源的厨锅，用碗取出番茄酱。

已有服务器需要在 `plugins/FarmersDelight/recipes/cooking_pot_recipes.yml` 的 `tomato_sauce` 条目下
加入 `discover-on-tags: ["c:crops/tomato"]`，再执行 `/fd reload`。更新版主插件首次安装时已包含该字段。
其他配方可通过自己的 `discover-on-tags` 列表选择触发发现的标签。只写在 `ingredients` 下的标签继续用于加工匹配。

**用本地 CE 快照编译。** 26.10 / 26.11 等快照没有发布到 Maven，可以改为直接指向本地 CraftEngine 插件 jar：

```bash
./gradlew build -PceJar=/path/to/craft-engine-paper-plugin-26.11-SNAPSHOT.jar
# 如果该构建把重定位后的库放在插件目录外，再加上：
#   -PceLibraries=/path/to/plugins/CraftEngine/libs
```

该插件 jar 已包含 bukkit 与 core 类，因此会替代两个 Maven 依赖；普通构建仍可用 `-PceVersion` 选择 Maven 版本。在 FarmersDelight 工作区内构建时，该属性也会传给同级 FD 复合构建，因此还需要同时给 `-PceLibraries`（见上）。

### 附属自检（addonCheck）

安装 Python 和 PyYAML 后，可运行模板自检。任务使用与 API 依赖相同的 FarmersDelight 源码检出：

```bash
./gradlew addonCheck
```

`addonCheck` 先执行正常 `build`，再检查：

- Java 源码中的 FarmersDelight 引用是否都留在 `com.huidu.farmersdelight.api.**`
- `paper-plugin.yml` 是否声明 `FarmersDelight` 的 `required: true` 与 `join-classpath: true`
- 是否使用 `apiVersion()` / `hasFeature()` 做能力门控

需要真实启动验证时，用 smoke（源测试服只读，不会启动/修改它）：

```bash
python ../FarmersDelight/tools/addon_testkit.py . --skip-build --smoke \
  --server-dir ../test1 \
  --fd-jar "../FarmersDelight/build/libs/farmersdelight-$(sed -n 's/^version=//p' ../FarmersDelight/gradle/version.properties).jar" \
  --server-jar ../test1/shiroha.jar \
  --java "$JAVA_HOME/bin/java"
```

smoke 会在附属的 `build/addon-testkit-smoke/` 复制服务端/依赖并启动一个随机端口的隔离实例，
断言附属 `Enabling`、`Done (`，然后发送 `stop`；完整日志在同目录 `console.log`。

## `FarmersDelightApi` 参考

通过 `FarmersDelightApi.get()` 获取单例。**每次调用前都要用 `isAvailable()` 加以保护。**

| 方法 | 用途 |
|---|---|
| `isAvailable()` / `isFolia()` | FD 是否存在且已启用 / 是否运行在 Folia 上 |
| `apiVersion()` / `hasFeature(String)` | 版本 + 功能门控（见下文“版本与功能门控”一节） |
| `registerRecipeType(RecipeType)` / `unregisterRecipeType(id)` | 将你的配方加入 FD 的配方书 |
| `recipeTypes()` / `recipeType(id)` | 查询已注册的类型 |
| `registerCookingPotRecipe(id, ingredients, container, result, exp, cookTime, category)` | 真实的炖锅配方；可在 `/fd reload` 后保留 |
| `registerCuttingBoardRecipe(id, input, tool, results, sound)` | 真实的切菜板配方 |
| `unregisterCookingPotRecipe(id)` / `unregisterCuttingBoardRecipe(id)` | 移除上述配方 |
| `openRecipeBook(player)` / `openRecipeBook(player, filler)` | 打开 FD 的共享配方书（filler 会添加一个 “Fill” 按钮） |
| `openRecipeBook(player, typeId, filler)` | 只为你的类型打开**独立**配方书（用它自己的布局；不与其他附属挤在同一菜单） |
| `openRecipeEditor(player, typeId, recipeId)` | 为可编辑类型打开编辑器 |
| `isHeatSource(block)` / `isConductor(block)` | 为你的烹饪方块进行热源查询 |
| `runAtLocation(loc, task)` / `runLaterAtLocation(loc, task, ticks)` / `runRepeating(task, delay, period)` | Folia 安全的调度（重复任务返回一个 `ApiTask`） |
| `awardCraftingExperience(player, loc, result, baseExp, source)` | 按配置给予原版 / CE Leveler 经验 + ProfessionCookingExperienceEvent |

参见[本次构建与 API 验证](docs/verification-template-2026-12-18.md)及[此前的 Paper 和 Folia 启动记录](docs/verification-template-2026-12-15.md)。

### 版本与功能门控

`isAvailable()` 回答“FarmersDelight 是否在运行”。`apiVersion()` / `hasFeature(String)` 回答“当前 FD 构建是否
暴露了我编译时所依赖的那部分接口” —— 请以这两者门控，而不是以插件的版本号（api 版本跟踪面向附属的接口，
插件版本跟踪内容）。`apiVersion()` 是单调递增的修订号，每次增量发布 +1、从不回退；接口从不删除，因此针对
修订号 N 编译的附属能持续链接到之后的每个修订。`hasFeature(id)` 是对单个能力的直接探测（`"station-query"`、
`"harvest-event"`、`"cook-start-event"`、`"buff-change-event"`、`"cooking-experience-location"`、
`"knife-drop-rules"`、`"compat-util"`、`"recipes"`、`"item-displays"`、`"scheduler"`、`"buffs"`、
`"debug-tools"`）；未知或 null 的 id 返回 `false`。

在早于引入这两个方法的构建上，调用会抛 `NoSuchMethodError` —— 捕获它并当作修订 0。`FDAddonTemplate.onEnable()`
里就是这个模式：

```java
int apiVersion;
try {
    apiVersion = FarmersDelightApi.get().apiVersion();
} catch (NoSuchMethodError pre) {
    apiVersion = 0; // 尚无版本机制的旧 FD 构建
}
boolean hasStationQuery = apiVersion >= 1 && FarmersDelightApi.get().hasFeature("station-query");
```

辅助类 + 事件类（同样位于 `api.**` 之下）：

- `api.item.FarmersDelightItems` —— `idOf` / `create` / `matchesId` / `matchesTag` / `displayNameOf` / `idsOf` / `tagIdsOf` / `isCustomItem` / `customIdOf` / `craftingRemainderOf` / `applyDisplay` / `buildIcon`。可感知 CraftEngine；请用它替代原始的 `Material` 检查（其中的显示辅助方法见“更多 API”一节）。
- `api.recipe.*` —— `RecipeType`、`ViewableRecipe`、`RecipeFiller`、`RecipeEditor`、`EditableRecipe`、`NumericField`、`JumpTarget`、`IngredientMatching`、`RecipeBookLayout`（给你的类型一套独立配方书布局，见 `ExampleRecipeType`），以及只读的 `FarmersDelightRecipes`（查询 FD 自身的炖锅 / 切菜板配方）。
  - **独立配方书**：重写 `RecipeType.listLayout()` / `detailLayout()` 返回 `RecipeBookLayout`（标题 + 格子 + 装饰物品，建议从你自己的 gui.yml 读取；标题可含 CraftEngine `<image:>`/`<shift:>` 实现自定义贴图背景）。`ViewableRecipe.displaySlots()` 把自定义角色（如 `fluid`、`tool`）映射到额外的详情槽位，`jumpTargets()` 让这样的槽位可点击跳转。用 `openRecipeBook(player, typeId, filler)` 打开。布局返回 null 则回退到 FD 共享配方书。
  - **可编辑类型**：重写 `RecipeType.editor()` 返回 `RecipeEditor`（物品槽标签 + `NumericField`），管理员即可通过 FD 的编辑器 GUI 编辑配方——见 `recipe/ExampleRecipeEditor`。`RecipeFiller`（见 `recipe/ExampleRecipeFiller`，用 `IngredientMatching` 匹配）提供“填充”按钮。
  - **填充反馈**：`RecipeFiller` 可重写 `fillDetailed(player, recipe, fillAll)` 返回一个 `FillOutcome`（`FILLED` / `MISSING_INGREDIENTS` / `INVENTORY_FULL` / `NOTHING`），使配方书镜像炖锅填充按钮的各种状态；`fillAll` 区分 shift 点击（整份配方）与单击（每种各一个）。默认实现会适配布尔版 `fill(...)`，因此老式 filler 仍可用——只是没有更丰富的状态。只有 `FILLED` 应重新打开工作站 GUI，其余留在配方书上让反馈可见。
- `api.buff.*` —— `CustomBuff` + `CustomBuffRegistry` + `BuffBossbar`：一个持久化的扩展 buff，由 FD 的牛奶清除监听器与进/退服持久化生命周期驱动，并在 FD 的频道上显示每玩家的 boss 血条。见 `buff/ExampleCustomBuff` + `buff/ExampleBuffBossbar`。
  示例沿用默认的 `display()`。模板固定的 API 包含 `BuffDisplaySettings`。如需自定义显示元数据，请在运行时检查 `hasFeature("buff-display-metadata")`。
- **发包物品显示** —— `FarmersDelightApi.createItemDisplay` / `updateItemDisplay` / `removeItemDisplay`：向附近玩家展示的悬浮物品，不生成真实实体。保存返回的 int 句柄，区块加载时重建，并在 `FarmersDelightCollectLiveDisplaysEvent` 上上报它们，使 `/fd cleanup` 不会清除。见 `display/ExampleItemDisplayManager`。
- `api.scheduler.ApiTask` —— 重复任务的取消句柄。
- `api.event.*` —— `FarmersDelightReloadEvent`、`FarmersDelightProduceEvent`、`ProfessionCookingExperienceEvent`，玩法通知 `FarmersDelightCookStartEvent`（空闲→烹饪的边沿，ProduceEvent 的对端）、`FarmersDelightHarvestEvent`（蘑菇簇 / 稻米的 Java 采收）、`FarmersDelightBuffChangeEvent`（自定义 buff 的真实等级跃迁，非刷新）、`FarmersDelightRecipeDiscoveryEvent`（逐玩家的配方锁定 / 解锁跃迁），以及管理 / 生命周期桥接 `FarmersDelightCleanupEvent`、`FarmersDelightMigrateEvent`、`FarmersDelightWarmupEvent`、`FarmersDelightCollectLiveDisplaysEvent`——见 `listener/ExampleFarmersDelightEventsListener`（collect-live-displays 在显示管理器里处理）。均不可取消：它们是通知，否决属于上游（采收的否决属于 FarmersDelight 已经咨询过的领地保护层）。
- `api.util.*` —— `PluginManagerGuard`（阻止 PlugMan 之类在运行时重载 / 卸载你的插件；在 onEnable 注册）、`TooltipUtils.hideDurabilityLine`（当物品的耐久值被用作某种计量条时隐藏耐久行——见 `util/ExampleTooltipCustomizer`），以及跨版本兼容垫片 `CompatAttributes`（跨 1.21.2 属性注册表重命名解析 `MAX_HEALTH` / `ATTACK_SPEED`——传给 `getAttribute` 前先判空）与 `CompatItemMeta`（`setItemModel` / `isSupported`，在 1.21.5+ 上施加 `item_model` 组件；1.21.5 就是支持下限）。请用这些共享垫片，而不是自己另留一份。
- `api.config.*` —— `ConfigFileUpdater` + `ConfigUpdatePolicy` + `ConfigUpdateReport` + `ConfigKeyRename`：让服主手上已有的 `config.yml` 跟上你当前构建所发布的那一份（详见“更多 API”一节）。

## 更多 API（文本、物品、食物效果、配置更新、成就、配方查询、配方解锁、方块、刀掉落）

均位于 `com.huidu.farmersdelight.api.**`。调用前用 `FarmersDelightApi.get().isAvailable()` 保护（成就另有 `FarmersDelightAdvancements.isAvailable()`）。[`FDAddonTemplate.java`](src/main/java/com/example/fdaddon/FDAddonTemplate.java) 内有可运行示例：`foodEffects`、`advancements`、`recipeQueries`、`textAndMessages`、`recipeDiscovery`。

### 富文本与消息 —— `api.text.FarmersDelightText` / `FarmersDelightMessages`

`render` 按观察者把模板渲染成 Component：`{key}` 占位符 → `<l10n:key>` / `<lang:key>` 翻译标签（按观察者语言）→ CraftEngine `<image:ns:id>` / `<shift:N>` 字形 → MiniMessage + 传统 `&` 颜色。

```java
Component c = FarmersDelightText.render("<green>Hi {name}!", player, Map.of("name", player.getName()));
List<Component> lore = FarmersDelightText.buildLore(List.of("<gray>Line"), player, Map.of()); // 去除斜体
Component glyph = FarmersDelightText.glyph("ns:icon_id");        // 单个 CraftEngine 图片字形
FarmersDelightMessages.send(player, "<gold>Saved");
FarmersDelightMessages.actionBar(player, "<gray>{n} left", Map.of("n", "3"));
FarmersDelightMessages.title(player, "<aqua>Title", "<gray>Subtitle", 10, 40, 10, Map.of());
```

线程：消息和食物效果会操作玩家 —— 必须在玩家所属线程调用（Paper 主线程、Folia 玩家所在区域线程），不要在异步任务里调用。

### 物品显示与辅助 —— `api.item.FarmersDelightItems`

`isCustomItem` / `customIdOf` / `craftingRemainderOf`，以及共享 FD 渲染器（l10n 标签 + 字形 + 颜色，去斜体）的物品显示构建器：

```java
FarmersDelightItems.applyDisplay(item, "<gold>Name", List.of("<gray>Lore"), player, Map.of());
ItemStack icon = FarmersDelightItems.buildIcon("ns:id", "<gold>Name", List.of("<gray>Lore"), player, Map.of());
```

### 食物效果 —— `api.effect.FarmersDelightFoodEffects`

FarmersDelight 的舒适（未饱食时缓慢回血）与滋养（抑制消耗度）：

```java
FarmersDelightFoodEffects.applyComfort(player, 600);             // 秒
FarmersDelightFoodEffects.registerComfortFood("ns:food", 600);  // 吃 ns:food 即获得；可在 /fd reload 后保留
boolean has = FarmersDelightFoodEffects.hasNourishment(player);
```

如果要映射多于几个食物，**别**在 Java 里硬编码 id 列表，把映射放到自己的 `config.yml` 里——管理员可调，
你的 reload 监听器自然能拾起，模式对任意附属都通用。模板自带这个辅助类：
[`util/ExampleFoodEffectRegistrar`](src/main/java/com/example/fdaddon/util/ExampleFoodEffectRegistrar.java)
（对应 BrewinAndChewin 生产环境的 `FoodEffectRegistrar`）——插件持一个实例，在 onEnable + reload 调
`apply(getConfig().getConfigurationSection("food-effects"))`，onDisable 调 `clear()`。它把每个效果键解析成
一个 `id`/`duration` **列表**（时长单位为**秒**），与随模板发布的 `config.yml` 一致：

```yaml
food-effects:
  comfort:
    - id: "myaddon:warm_tea"
      duration: 60      # 秒
  nourishment:
    - id: "myaddon:hearty_stew"
      duration: 300     # 秒
```

### 让你的 `config.yml` 保持最新 —— `api.config.ConfigFileUpdater`

Bukkit 的 `saveDefaultConfig()` **只在文件不存在时**才写出内置那份，它永远不会往已有文件里补键。
于是你在后续版本新增的每一个设置，在一台从更早版本就一直在跑的服务器上永远缺席，其背后的功能
只会静默地读硬编码兜底值。挪动或废弃设置更糟：服主调好的值被留在一个没人读的路径上。

`ConfigFileUpdater` 解决的正是这件事：重命名挪走的路径、删掉已经没人读的路径、补上新版本引入的设置，
同时把服主设过的每一个值原样保留。机制本身是通用的，**改什么、退什么、护什么**是你自己的数据，
以 `ConfigUpdatePolicy` 传进去。

**请用 `updateMainConfig(plugin, policy)`。** 它会按唯一正确的顺序跑完整套流程并写回文件，而这个顺序是有承重作用的：

1. **先重命名。** 新路径已有值时该条重命名会被跳过。若先做合并，内置默认值会先把新路径占上，
   于是每条重命名都变成空操作，服主调在旧名下的值被静默丢弃。
2. **再删退役键。** 在重命名已把值搬到当前路径之后、在合并写入之前，这样没人读的设置不会又被带回来。
3. **最后做增量合并。** 已有值绝不覆盖，只补真正缺失的键，并连同解释该键的注释一起补上。

没有任何变化时不写文件；重写之前会先留一份带时间戳的副本（因为补设置的同一趟也会删掉服主写过的值）。

**注册表小节（registry section）**：指子键是**按 id 索引的内容**而非固定设置的小节——食物列表、掉落表、
逐物品覆盖映射等。服主删掉其中一条就是要禁用那个物品，因此合并绝不能逐条把它加回来，否则等于
静默推翻服主的决定。用 `registrySection(...)` 声明它们，合并就只会在服主文件里完全没有该小节时整段创建，
此后不再碰其中的任何单条。没声明的一律按普通设置逐键合并。

**这套 API 从不打日志。** 它返回一个 `ConfigUpdateReport`，由你用自己的措辞、自己的语言文件去讲发生了什么。
备份失败会挂在 `report.backupError()` 上**报告**而不是抛出——更新照常进行，要不要让服主知道
“这次没有安全网”由你决定。

模板已将其作为 [`util/ExampleConfigBootstrap`](src/main/java/com/example/fdaddon/util/ExampleConfigBootstrap.java)
发布，以 BrewinAndChewin 生产环境的 `BrewinConfigBootstrap` 为范本；`FDAddonTemplate.onEnable()` 会在
`saveDefaultConfig()` 之后、读取任何值之前调用 `configBootstrap.updateConfig()`。其形态：

```java
import com.huidu.farmersdelight.api.config.ConfigFileUpdater;
import com.huidu.farmersdelight.api.config.ConfigKeyRename;
import com.huidu.farmersdelight.api.config.ConfigUpdatePolicy;
import com.huidu.farmersdelight.api.config.ConfigUpdateReport;
import org.bukkit.plugin.java.JavaPlugin;

public final class MyAddonConfigBootstrap {

    private static final ConfigUpdatePolicy POLICY = ConfigUpdatePolicy.builder()
            // 旧路径 -> 新路径，按添加顺序应用，因此两条可以接力。
            .migrate("tipsy.max-points", "tipsy.max-duration-seconds")
            // 已经没有代码读它了，从服主文件里删掉。
            .retire("legacy.fade-warning-ticks")
            // 按物品 id 索引：删掉一条就是服主关掉了那个物品。
            .registrySection("food-effects.comfort", "food-effects.nourishment")
            .build();

    private final JavaPlugin plugin;

    public MyAddonConfigBootstrap(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** 在 onEnable 里调用：saveDefaultConfig() 之后、读取任何配置值之前。 */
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

report 还有 `changed()`，只要发生了任何改动就是 true；`addedKeys()` 只数值键，不数它们外面的小节。

插件有多个配置文件时：这个类不持任何状态，为每个文件建一份 policy，自己串起各步骤——
`readBundledYaml` / `readYamlFile` → `applyTo(bundled, existing, policy)` → `backup` → `tidy` → save。
**任何 `save` 之前都要先调 `tidy(config)`**：Bukkit 的 YAML 输出器会把超过 80 字符的值折成多行，
物品 id 列表和消息模板会因此变成难以手改的多行块。`tidy` 会钉住行宽、2 空格缩进和注释解析；
`updateMainConfig` 已经替你调过了。

`installBundledResource` / `writeStringAtomically` / `needsRestore` 补齐了剩下的部分：
通过临时文件 + 原子移动安装内置文件（崩溃时留下的是完好的旧文件，而不是半个文件），
以及识别出已经解析不了、或被以错误编码保存过的配置，好让你从 jar 里恢复它。

### 成就 —— `api.advancement.FarmersDelightAdvancements`（+ `AdvancementTree`）

需要 **UltimateAdvancementAPI** 插件。可授予 / 查询 FarmersDelight 自身的成就页，或用纯数据注册你自己的成就页 —— FD 会构建真正的 UAA 页并在 `/fd reload` 后重建：

```java
if (FarmersDelightAdvancements.isAvailable()) {
    FarmersDelightAdvancements.tree("myaddon")
        .root("root", icon, "Title", "Desc", "minecraft:textures/block/stone.png")
        .advancement("step1", "root", icon, "Step 1", "Do a thing.", "task", 1, 0)
        .register();                                            // 禁用时调用 unregister("myaddon")
}
FarmersDelightAdvancements.award("myaddon", player, "step1");
FarmersDelightAdvancements.award(player, "master_chef");        // FD 自身的成就页（不带 tabId）
```

标题 / 描述是客户端语言键（从资源包解析）或字面文本。

### 配方查询 —— `api.recipe.FarmersDelightRecipes` → `RecipeInfo`

只读地查看 FD 自身的炖锅 / 切菜板配方（只含 Bukkit 类型）：

```java
for (String id : FarmersDelightRecipes.cookingPotRecipeIds()) {
    RecipeInfo r = FarmersDelightRecipes.cookingPotRecipe(id);  // 原料(id 字符串)、产物、cookTimeTicks、experience、category、container
}
// 还有：cuttingBoardRecipeIds()、cuttingBoardRecipe(id)、matchesCookingPot(...)、cookingPotResult(...)
```

### 配方解锁 —— `api.recipe.FarmersDelightRecipeDiscovery`（默认关闭）

配方书里按玩家的配方锁定 / 解锁（在 FD 配置里开启 `recipe-discovery`）：

```java
if (FarmersDelightRecipeDiscovery.isEnabled()) {
    FarmersDelightRecipeDiscovery.unlock(player, "myaddon:type", "recipe_id");
    boolean known = FarmersDelightRecipeDiscovery.isUnlocked(player,
        FarmersDelightRecipeDiscovery.TYPE_COOKING_POT, "farmersdelight:beef_stew");
}
```

### 方块工作站查询 —— `api.block.FarmersDelightBlocks`（+ `FarmersDelightStation`、`*Snapshot`）

只读地识别 FarmersDelight 的四个工作站并读取它们当前所持内容。所有参数与返回类型都是 Bukkit / java 类型
（外加几个快照 record），因此**无需** CraftEngine 依赖。见 `FDAddonTemplate.java` 里的 `readCookingPot`。

```java
if (FarmersDelightBlocks.isStation(block)) {
    FarmersDelightStation which = FarmersDelightBlocks.stationOf(block);  // COOKING_POT / CUTTING_BOARD / SKILLET / STOVE
    String blockId = FarmersDelightBlocks.blockIdOf(block);              // 任意 CE 自定义方块 id，或 null
    CookingPotSnapshot pot = FarmersDelightBlocks.cookingPot(block);     // 除非它是炖锅，否则为 null
    if (pot != null && pot.cooking()) {
        double p = pot.progressFraction();                               // 0..1
    }
}
// 还有：cuttingBoard(block) -> CuttingBoardSnapshot、skillet(block) -> SkilletSnapshot、stove(block) -> StoveSnapshot、
// stationIdOf(block)。
```

来自 API 自身 javadoc 的两条硬规则：

- **绝不要用 `Material` 识别工作站。** CraftEngine 会报告一个可配置的伪装材质（默认对所有自定义方块都是同一个），
  因此 `getType() == Material.X` 什么都识别不出，且当服主改动 CraftEngine 的伪装设置时会静默变化。始终走
  `isStation` / `stationOf` / `stationIdOf`，它们解析真实的自定义方块状态（识别依据是附加的 CraftEngine
  behavior，因此换皮或附属提供的工作站仍能识别）。`FarmersDelightStation.defaultBlockId()` 是 FD 发布每个工作站
  时所用的原版 id —— 对换皮方块而言并不是 `stationIdOf` 返回的那个。
- **在拥有该方块的区域线程上调用**（Folia / Luminol）：每个方法都读世界状态，所以要在该方块处事件的监听器里、
  或用 `runAtLocation` 调度的任务里调用。从别的区域、全局区域或异步任务调用会撞上 Paper 的线程检查并抛异常。
  快照是调用瞬间拍下的一份拷贝（record 不可变、不回写）—— 把它当作一次读数，而非活动句柄。`null` 表示
  “不是该工作站，或方块实体未加载”。

### 刀掉落 —— `api.loot.FarmersDelightKnifeDrops`

在运行时注册“用刀采收”的额外生物掉落（FD 火腿 / 皮革 / 羽毛 / 线掉落背后的那套规则），适合自带屠宰物品的
附属，或添加条件掉落的任务插件。规则在“玩家用匹配工具击杀匹配类型的成年实体且概率判定通过”时触发；每个实体
类型只有一条规则。这里注册的规则可在 `/fd reload` 后保留（重载会在 `config.yml` 之上重新施加它们），因此请在
插件禁用时反注册。

```java
FarmersDelightKnifeDrops.register("pig", "myaddon:raw_ham", "myaddon:cooked_ham", 0.35, 0.05);
// 完整形式可加逐规则的工具匹配器（物品 id + "#tag" id）；空/null 则回退到全局刀具列表：
FarmersDelightKnifeDrops.register("cow", "myaddon:tallow", null, 0.20, 0.0,
        List.of("myaddon:cleaver"), List.of("minecraft:swords"));
FarmersDelightKnifeDrops.unregister("pig");                 // 只移除本 facade 注册的规则
boolean has = FarmersDelightKnifeDrops.hasRule("cow");      // 来自任意来源（config / 内建 / facade）
```

## 重载由 FarmersDelight 驱动

你的扩展**不需要自己的命令**。FarmersDelight 会在任何 `/fd reload <target>` 时触发 `FarmersDelightReloadEvent`；监听它并重载你的配置即可（参见示例）。声明在 CraftEngine 包里的静态炖锅 / 切菜板配方由 FarmersDelight 在每次重载时重新读取。运行期注册的配方应在 `FarmersDelightWarmupEvent` 上（重新）注册：该事件在 CraftEngine 构建完物品后触发，而 `CraftEngineReloadEvent` 早于它，任何引用自定义物品的配方都会被静默丢弃。

## CraftEngine YAML 约定（与 FarmersDelight 保持一致）

- 像 FD 一样**按类型组织**：`items.yml`、`food_block.yml`、`blocks.yml`、`gui.yml`、`translations.yml`。
- **只使用块状（block）风格** —— 不要使用内联的 `{ }` 流式映射。`item-name` / `model` 保持不加引号；仅在 YAML 必需时才加引号（以 `#` 开头的标签，或带有尾随空格时）。
- **发布的配置中不要有注释**（本模板的注释仅用于教学）。FD 自身的配置是干净的。
- CE 原生配方类型：`shaped`、`shapeless`、`smelting`、`smoking`、`blasting`、`campfire_cooking`、`stonecutting`。炖锅 / 切菜板配方**不是** CE 配方，但同样是包内 YAML：写进 `configuration/farmersdelight/cooking_pot_recipes.yml`（根键 `cooking_recipes`）与 `configuration/farmersdelight/cutting_board_recipes.yml`（根键 `cutting_recipes`），参见模板里的两个示例文件。CraftEngine 会把这些段落交给 FarmersDelight，因此无需附属代码、会出现在配方书中，并且以数据而非 Java 的方式维护。只有必须运行期决定的配方才使用 `FarmersDelightApi.registerCookingPotRecipe` / `registerCuttingBoardRecipeWithChances`。
- 自定义方块从其宿主状态（host state）获得碰撞箱：实心的 `auto-state` 宿主（`note_block`、`mushroom`）提供完整立方体碰撞；透明宿主（`non_tintable_leaves`）会产生碰撞，但能为非立方体模型干净地渲染；`tripwire` 无碰撞（适用于扁平的食物方块）。方块的右键 / 破坏逻辑可以是纯 CE 的 `events`（参见 FD 的 `food_block.yml`）。

参见 [`configuration/items.yml`](src/main/resources/craftengine/fdaddon/configuration/items.yml) 中带注释的示例（自定义食物 + 食用时效果、对原版物品行为的覆盖、一个有序合成配方）。

## 带交互 + 逐方块保存内容的自定义方块

有交互与逐位置状态的自定义方块由以下三部分组成。可直接使用 CE API，也可通过 FD 的 api.registry.ContentRegistration 注册并参与重载重应用。编译基线为 Paper 1.21.5 / CE 26.9.1，运行核对 CE 26.8.2～26.11（26.11-SNAPSHOT 已于 2026-11-28 核对：FarmersDelight 不改代码即可编译并启动）；类名相同不代表方法兼容，新版可选 API 需要能力检测和回退。

1. **方块定义** —— [`configuration/blocks.yml`](src/main/resources/craftengine/fdaddon/configuration/blocks.yml)：`blocks.fdaddon:example_block`，带有 `behavior: - type: fdaddon:example_block`、一个使其可被放置的 `block_item`，以及一个有序合成配方。碰撞来自宿主状态（`auto-state: note_block` → 实心）。无需声明 block-entity —— CraftEngine 会从 behavior 中检测到它（见下文）。
2. **行为（Behavior）** —— [`ExampleBlockBehavior.java`](src/main/java/com/example/fdaddon/ExampleBlockBehavior.java)：`extends BlockBehavior implements EntityBlock`，重写 `useOnBlock(...)` 实现右键逻辑，并暴露一个静态的 `FACTORY`。在 `onLoad()` 中通过 `BlockBehaviors.register(Key.of("fdaddon:example_block"), FACTORY)` 注册 —— 必须在 CraftEngine 解析 `blocks.yml` *之前*完成，因为配置会通过 id 引用它。该行为是被所有已放置方块共享的**单例**，因此它本身不持有逐方块状态；在交互时它会查找被点击位置处的 block entity，并作用于该方块的控制器。
3. **逐方块内容** —— [`ExampleBlockEntityController.java`](src/main/java/com/example/fdaddon/ExampleBlockEntityController.java)：因为该行为实现了 `EntityBlock`，CraftEngine 会为每个已放置方块创建一个 `BlockEntityController` 并**将其持久化在区块内**。你在 `saveCustomData(CompoundTag)` 中序列化你的状态，并在 `loadCustomData(CompoundTag)` 中恢复它 —— 这就是持久化的全部内容。**不要将方块状态存储在额外的 yml 中**；没有由插件管理的保存 / 加载生命周期可供写入。这正是 FD 的炖锅 / 煎锅 / 灶台保存其物品栏和进度的方式。要将某个方块标记为已更改以便 CraftEngine 重新保存它，请调用 `blockEntity.world.blockEntityChanged(pos)`。对于逐 tick 的逻辑，请在控制器上重写 `createBlockEntityTicker(...)`。

4. **存储物品需要确认交付。** 即使别的插件取消了 `ItemSpawnEvent`，Paper 也可能返回一个无效实体。使用 [`DropSafety.spawnVerified(...)`](src/main/java/com/example/fdaddon/util/DropSafety.java)，只有它返回 true 后才能清空存储。破坏时要把未交付内容留在方块里并取消破坏。无法取消的移除路径（爆炸、别的插件替换方块）要把剩余内容写入恢复文件，可参考 FD 的 `StationDropRecovery` 和 `DropRecoveryArchive`。交给玩家时用 `ItemDelivery.tryGiveOrDrop`。溢出掉落被拒时 FD 会还原玩家背包，调用方须在收到 `false` 后恢复来源物品。

5. **容器示例** —— `blocks.yml` 里的 `fdaddon:example_container`，配套
   [`ExampleContainerBehavior`](src/main/java/com/example/fdaddon/ExampleContainerBehavior.java)、
   [`ExampleContainerController`](src/main/java/com/example/fdaddon/ExampleContainerController.java) 与
   [`ExampleContainerBreakListener`](src/main/java/com/example/fdaddon/listener/ExampleContainerBreakListener.java)：
   两个物品槽通过 `ItemStackUtils` 持久化；手持物品右键存入一个，空手右键取回一个。它演示了完整的掉落契约：
   破坏监听器让控制器先掉落，生成被拒时取消破坏；`onRemove()`（爆炸、其它插件替换方块）先尽量掉落，剩余内容写入
   `plugins/FDAddonTemplate/container-drop-recovery/*.nbt`。取物时直接调用 `ItemDelivery.tryGiveOrDrop`。若交付被拒，示例会放回物品、标记存储变更并跳过取物成功提示。可复用以下组件。
   [`StoredContents`](src/main/java/com/example/fdaddon/util/StoredContents.java)（槽位 + 确认掉落）、
   [`DropSafety`](src/main/java/com/example/fdaddon/util/DropSafety.java)（校验生成）、
   [`DropRecoveryArchive`](src/main/java/com/example/fdaddon/util/DropRecoveryArchive.java)（压缩 NBT 归档）。
   `StoredContentsTest` / `DropRecoveryArchiveTest` / `ExampleContainerWiringTest` 覆盖这些失败路径。

## 调试工具 —— 接入 /fd debugtools

在 onEnable 中通过 DebugToolRegistry 注册扩展。FD 需使用 -PdebugTools=true 构建才提供调试命令；普通构建仍提供 /fd stats。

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

参见 [ExampleDebugExtension.java](src/main/java/com/example/fdaddon/debug/ExampleDebugExtension.java)。实现 name()，声明 supportsPlacement()/supportsActivation()，再提供方块需要的回调：

- place(..., undo)：修改前调用 undo.capture(loc)。FD 按调度位置逐个调用；只在该位置所属区域内操作。
- activateAt(player, location)：仅激活玩家最近调试批次中的指定位置；带物品 resolver 的重载可用于填料。不要遍历全世界；旧 activate(player) 回调已不使用。
- recipeIds() 与 recipe(id, resolver)：加工站可选实现。放置前解析完整原料，保留数量、液量等约束；虚拟液体输出复用加工器自身判定。没有加工配方的功能方块仍可支持激活，recipeIds() 保持空列表即可。
- status(player)：供 /fd stats addon <name> 展示的简短 MiniMessage 文本。
- cleanupBeforeUndo(location)：释放该位置的追踪；FD 负责恢复方块，不手动删除无关方块或存档。

all 仅选当前操作支持的目标；activate all 也只操作玩家最近的调试批次，不遍历生产方块。激活不能独立撤回已消耗或领取的物品。

`test` 会放置、填充并激活，再校验结果：内置工作站读回实际状态，附属目标按 `activateAt` 的返回值计数。未生效的填充/激活计入失败（`已激活 N 个，M 个失败`）并写控制台，不会当作成功。

## 致谢

本模板没有上游模组：它是 FarmersDelight 作者为基于本插件的附属编写的原创模板工程。

- FarmersDelight 插件：https://github.com/IOVEYOUMC0/Farmersdelight-Plugin
- 面向附属的 API 文档（`api-docs/`）：https://github.com/IOVEYOUMC0/FarmersdelightPluginWiKi

本模板编译所依赖的契约是 `com.huidu.farmersdelight.api`；该包之外的一切都属于插件内部实现，可能随时变化。
