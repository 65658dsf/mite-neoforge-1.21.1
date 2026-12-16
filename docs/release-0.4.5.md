# MITE: Modern 0.4.5

December 15, 2026. Developed by NingMeng123.

## Changes since 0.4.4

> **Upgrading with ITE?** Back up `config/mite-common.toml` and `config/modern_ite-common.toml` before starting the game or server. On first load with ITE, `[monster_spawning]` and `[GameMechanics.MobSpawning]` reset to defaults, including custom rates and weights. Reapply your changes after the first launch. Each file records the migration separately and keeps subsequent edits. Standalone MITE retains R196 spawning and leaves these settings intact.

### Survival and harvesting

- Sprinting, chopping logs and tilling soil in Survival or Adventure now require at least one hunger point. Sprinting stops when hunger reaches zero, even with nutrition remaining. The tilling rule covers vanilla hoes, MITE hoes and mattocks.
- Harvesting healthy, mature wheat by hand or with a tool always drops one extra seed for replanting. Blighted or dead wheat and crops destroyed by snow or drought give no extra seed.
- Abandoning a block or switching targets clears mining progress and cracks, including when the next block breaks instantly. The server checks the position, block type and crop growth stage so a delayed swing cannot break a replacement block or harvest a newly planted crop.

### Mobs and drops

- Bats, slimes and silverfish no longer gain health or damage as the world ages. This includes magma cubes and variants from ITE. Existing mobs lose the old day bonuses on load and keep their remaining health percentage, other modifiers and Nether or Underworld birth bonuses. Jade still shows the attack damage of hostile bats.
- Pillagers now drop exactly one emerald in addition to their usual loot, including after a fall or a Looting III kill. Patrol captains keep their Ominous Bottle drop.
- Normal and hardened Clay Golems only take direct attack damage from shovel melee hits. Mattocks and switching to a shovel after firing an arrow do not work. Environmental damage is unchanged.
- Phase Spiders deal 30% less melee damage after world-age scaling. Starting damage falls from 3 to 2.1. Reloading the world does not apply the reduction again.
- Fixed excessive ground speed for silverfish, Copperspines, Hoary Silverfish and Netherspawn. Existing movement attributes and pathfinding multipliers are preserved.
- The 1.5× birth bonus for monsters from the Nether and Underworld now affects only maximum health and attack damage. Loading an existing world removes the old bonuses to movement speed, follow range, armor, armor toughness, knockback resistance, attack speed and attack knockback. Other modifiers and the monster's remaining health percentage are preserved.
- With AI load reduction enabled, distant mobs that repeatedly fail to reach the same hidden player retry after 60, 120 and then 240 ticks. They check sight every 60 ticks. Seeing the player, changing targets or finding a path restores normal timing. Waiting for a pathfinding slot does not count as a failure.
- Added support for ITE's Extreme LH spawning rules, including separate deep and shallow spawn limits, blood moon scheduling and daylight checks.

### Enchantments and gear growth

- The new **Refresh** button on regular and emerald enchanting tables rerolls all three offers for free. Reopening the table keeps the new offers under the same conditions. Choosing an enchantment still costs XP and lapis lazuli as usual. Regular books, golden apples and already enchanted gear cannot be refreshed.
- Removed Rapid Strikes from gear, books, growth affixes and settings. Existing items keep their other enchantments, affixes and gear XP. Lunge now appears in enchantment settings.
- Capped ITE's Extend at level II. Older gear, books and growth affixes above II are capped on load. Servers can set a lower limit. The settings screen now shows each enchantment's valid range.
- Add-ons can register gear growth affixes through NeoForge with their own identifiers, weights, level caps, per-level bonuses and eligible gear. Existing MITE save and configuration keys are unchanged. ITE uses this support for its new Experience weapon affix.

### Just Enough Resources (JER)

- With JER installed, look up an item to see which mobs, dungeon chests, trial chambers, vaults and plants can supply it. Entries include rewards from nested loot tables and conditions such as the required tool, world day or killing blow.
- Villager pages show examples of randomized trades at the earliest level they unlock. Different payment options appear separately, and removed gear is filtered out. Add-ons can include their own rewards and trades.

Build file `MITE-Modern-0.4.5.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖从 0.4.4 正式版到 0.4.5 正式版的改动。

> **装有 ITE 的玩家和服主请先备份** `config/mite-common.toml` 和 `config/modern_ite-common.toml`。首次加载新版 ITE 时，两份文件中的 `[monster_spawning]` 和 `[GameMechanics.MobSpawning]` 会分别恢复默认值，包括手动修改的刷怪倍率和权重。首次启动后再按需填回自定义值。每份文件单独记录迁移状态，之后重启会保留调整。单装本体沿用 R196 刷怪规则，配置不会重置。

### 生存与采收

- 生存和冒险模式下，疾跑、砍树和锄地至少需要 1 点饱食度。饱食度耗尽时会立即停止疾跑，即使还有营养也无法继续。锄地限制对原版锄头、本体锄头和鹤嘴锄都生效。
- 玩家空手或持工具收割健康成熟的小麦时，除原有产量外，固定额外掉落 1 粒小麦种子用于补种。染病、枯死或因降雪、干旱被破坏的小麦不会额外返种。
- 放弃挖掘或切换目标时会清除旧方块的裂纹和挖掘进度，切换到可瞬间破坏的方块时也会重置。服务端会核对位置、方块类型和作物生长阶段，避免延迟到达的挖掘请求误破坏新放的方块或刚补种的作物。

### 怪物与掉落

- 蝙蝠、史莱姆和蠹虫的生命值与攻击伤害不再随世界天数增长，岩浆怪和 ITE 中的相关变种也适用。加载旧存档时会移除已有的天数加成，保留剩余生命比例、其他属性修饰以及下界和地底的出生加成。Jade 仍会显示敌对蝙蝠的攻击力。
- 每个掠夺者在原有掉落之外固定掉落 1 颗绿宝石，摔死或被抢夺 III 击杀时也一样。巡逻队长仍会掉落不祥之瓶。
- 普通和硬化形态的黏土魔像都只能用铲子近战打伤。鹤嘴锄不算铲子，射出箭后再切换到铲子也无效。环境伤害规则不变。
- 相位蜘蛛的近战伤害在世界天数成长结算后降低 30%，初始伤害从 3 点降至 2.1 点。重新读档不会重复降低伤害。
- 修复原版蠹虫、铜脊蠹虫、苍白蠹虫和地狱蠹虫在地面移动过快的问题，保留原有速度属性和寻路倍率。
- 下界和地底怪物的 1.5 倍出生加成现在只作用于最大生命值和攻击伤害。加载旧存档时会移除这项加成带来的额外移动速度、跟随距离、护甲、盔甲韧性、击退抗性、攻击速度和攻击击退，保留其他来源的属性修饰和怪物当前的剩余生命比例。
- 开启 AI 减负后，远处怪物对同一名被遮挡的玩家连续寻路失败时，会依次间隔 60、120、240 刻重试，最长间隔为 240 刻。每 60 刻仍会检查视线。重新看见玩家、更换目标或寻路成功后恢复正常频率，等待分配寻路次数不计为失败。
- 配合 ITE 启用极难 LH 自然刷怪规则，支持深浅层分别计算额度、血月刷怪调度和白天露天判定。

### 附魔与装备成长

- 普通附魔台和绿宝石附魔台新增「刷新」按钮，可免费重抽三档附魔选项。条件不变时，重新打开附魔台仍会保留刷新后的选项。实际附魔照常扣除经验和青金石。普通书、金苹果和已附魔的装备无法刷新。
- 移除「迅击」附魔。读取旧存档时会清除装备、附魔书和成长词缀中的迅击，保留其他附魔、词缀和装备经验。附魔设置同步清理迅击的旧配置，并补上「突进」条目。
- ITE 的「扩展」附魔最高为 II 级。旧装备、附魔书和成长词缀中超过 II 级的扩展会在读取时降至 II 级。服务器仍可设置更低的上限，附魔设置界面会显示各项可输入的等级范围。
- 支持附属模组通过 NeoForge 注册装备成长副属性，自行指定标识、抽取权重、等级上限、每级加成和适用装备。本体原有的存档与配置标识保持不变。ITE 新增的武器副属性「阅历」已使用这项功能。

### JER 物品来源查询

- 安装 Just Enough Resources（JER）后，可按物品反查生物掉落、地牢宝箱、试炼密室、宝库和植物产出。页面会展开嵌套战利品表，并标注所需工具、世界天数、击杀方式等获取条件。
- 村民交易页按最低解锁等级展示随机交易示例，分别列出不同付款方式，过滤已移除的装备。附属模组也可在这些页面补充自己的奖励和交易。

构建文件为 `MITE-Modern-0.4.5.jar`。

运行环境为 Minecraft 1.21.1、Java 21 和 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
