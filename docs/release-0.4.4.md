# MITE: Modern 0.4.4

December 12, 2026. Developed by NingMeng123.

## Changes since 0.4.3

### Mining, crafting and gear progression

- Added blocks of raw silver, raw mithril and raw adamantium. Copper, gold, iron, silver, mithril and adamantium now take time to pack into blocks and unpack into nine pieces of raw metal. The crafting time follows the corresponding refined metal block.
- Use a workbench of the required tier or higher to unpack mineral blocks. The inventory grid cannot unpack them. Switching to a lower-tier workbench mid-craft leaves the input intact. JEI and the crafting preview show the same requirements.
- Metal and raw metal blocks now drop correctly when mined with a pickaxe of the corresponding tier or higher. An iron pickaxe can mine a block of iron.
- Pickaxes require 30% more gear XP per level. The first level costs 130 XP, and each successive level costs 65 more. Existing levels and progress carry over.
- Gear modifier caps can be set individually from 1 to 255. Haste now defaults to rank 5 on pickaxes and 10 on other tools. Lowering a cap limits the active effect and tooltip while preserving the saved rank.
- Crafting progress is smoother in the inventory and at workbenches, smithing tables and fletching tables. The display tracks pauses and restarts caused by hunger. The server confirms completion.

### Combat and mounted enemies

- Added spears in ten materials from wood to vibranium, with crafting, repairs, quality and the Lunge enchantment. Left-click jabs recover at the weapon's attack speed. Hold right-click to charge. Lowering the spear starts a separate charge cooldown.
- Desert Camel Husks carry a spear-wielding Husk and a bow-wielding Parched. Skeleton horse riders use bows, and zombie horse riders charge with iron spears. Both horse riders can spawn in the Overworld.
- Horizontal and vertical melee checks each use full weapon reach. Vanilla combat and Better Combat use the same targeting and hit checks on both sides. The new configurable bonus defaults to 0.1 blocks every 10 XP levels, up to 1 block. The old elevation setting has been retired.
- Multi-target melee attacks now require Sweeping Edge on the attacking weapon, including in Better Combat. Monsters no longer gain melee reach from held weapons.
- Enchanted golden apples grant Absorption IV for 2 minutes (8 golden hearts) and Resistance II for 1 minute. Regeneration II and Fire Resistance I still last 1 minute each.
- Fixed attack animations when switching between Better Combat and Punchy. Offhand lanterns no longer obstruct first-person attacks. In third person, crouching preserves the resource pack's body and leg poses while arms and sleeves follow the attack.

### Monsters and blood moons

- Each trial spawner in the Overworld and Underworld allows at most one normal and one ominous completion, shared by all players. After normal rewards are dispensed, Bad Omen or Trial Omen can immediately start the ominous trial. Completing the ominous trial permanently disables that spawner, even if it was the first trial.
- The eight default monster armor tiers unlock 50% later. Leather starts on day 24 and vibranium on day 216. Existing custom date ranges take priority during migration.
- Pillagers, vindicators, evokers and illusioners roll armor for each empty slot based on the highest day reached in the world. Armor follows the model's pose. Weapons and captain banners stay in place.
- Throughout an Overworld blood moon day, natural hostile spawn attempts run at half the configured interval. ITE supplies the interval when installed. The chance of a lightning attempt per active chunk per tick doubles from 1 in 20,000 to 1 in 10,000 during daytime storms and nighttime dry lightning.
- Monsters look for targets within 25 blocks of a player along each axis, including the corners of that area. They keep pursuing their current player until another eligible player hits them or the original target disengages.
- The target player's client can suggest nearby pursuit routes. The server verifies each segment and spreads detour searches across ticks. Beyond the usual targeting area, monsters with targets normally recalculate paths every 60 ticks and keep following the current route between checks.
- Hostile mobs that go five minutes without a player target despawn, along with eligible wild mounts. The timer survives a reload and resets on acquiring a player target. Named mobs, bosses and tamed mounts are protected.

### Travel, survival and food

- Craft a four-seat raft from a boat and four planks. Dispensers can launch it. The 2.75-block-wide deck has two rows of seats, each with its own oar and two-handed rowing animation. Added support for Touch 'n Motion, Not Enough Animations and EMF player models.
- Fixed disappearing player legs in boats and chest boats with accelerated entity rendering.
- Ground sprinting now costs 0.025 base exhaustion per block, down from 0.05. Nutrient use matches walking. Successfully breaking a block costs 0.01 base exhaustion before modifiers. Interrupted mining costs nothing.
- Lemon, beetroot and torchflower seeds are edible again. Each gives 1 hunger point, 1 nutrition point and the same essential fat as melon seeds. Pitcher pods give 1 saturation point. Using them on farmland takes priority over eating.
- MITE scythes and Simply Swords scythes have a 20% chance to yield one wheat seed from short or tall grass. Bare hands retain a 12.5% chance. Bowls from pumpkin soup and flower salad now stack with ordinary bowls up to 16.
- Restored R196 obsidian formation when flowing lava falls into an empty space beside a water source or flowing water. The upstream flow can refill the space after mining.

### Wildlife, crops and villagers

- Land animals replenish only on blue moon nights. New chunks still generate their initial animals. Aquatic mobs can replenish on ordinary days.
- Fish spawn attempts and average school sizes are halved. The full single-player area cap falls from 20 to 10. Fish flee from players in the water within 8 blocks at 80% of normal player swimming speed, rising to 95% after a hit. Fish no longer drop XP.
- After breeding, both chickens now have a 20-minute cooldown.
- Natural pumpkin patches yield about 30% fewer pumpkins without changing patch frequency. Giant red and brown mushroom blocks are 30% less likely to drop small mushrooms. Silk Touch still collects the intact block.
- Trading and curing grant half as much positive villager reputation. Harming and killing villagers incur double the penalty. Jade shows stock, the earliest restock countdown and workstation status for adult villagers with professions.

### World loading and interface

- F3 shows integer X, Y and Z block coordinates, remaining rain and thunderstorm times in the Overworld, and tomorrow's forecast.
- Single-player worlds allow direct use of `/seed`. LAN hosts and guests need command permission level 2. Dedicated servers follow vanilla permissions. Recreating a world keeps its seed.
- Joining a world now prioritizes the nine chunks around the arrival point and waits for the client to render the terrain before placing the player. Reconnecting restores the player's vehicle. Fixed a loading terrain stall with ModernFix in single-player.
- Chunks now skip unnecessary crop checks each tick and reuse block palette conversions when saving. Structure unlock checks use existing crafting statistics, and the initial CurseForge update check starts in the background.

Build file `MITE-Modern-0.4.4.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖从 0.4.3 正式版到 0.4.4 正式版的改动。

### 采矿、合成与装备成长

- 新增粗银块、粗秘银块和粗艾德曼块。铜、金、铁、银、秘银和艾德曼的粗矿均可按九合一压块，再分解为九份粗矿。压块和分解都按对应金属块的制作难度计时。
- 分解矿物块需要达到对应等级的工作台，背包合成栏无法分解。制作中途换成低级工作台会保留原料。合成预览和 JEI 显示相同的等级要求。
- 同级或更高级的镐可以正常采掘金属块和粗矿块并获得掉落物。例如，铁镐现在可以采收铁块。
- 镐子每级所需的装备经验提高 30%。首次升级需要 130 点，此后每级递增 65 点。已有等级和级内经验保留。
- 可在「战斗与附魔 → 装备副属性等级上限」中逐项设置 1 至 255 级的上限。镐子的急速默认上限改为 5 级，其他工具仍为 10 级。调低上限只限制当前效果和显示，存档保留原等级。
- 背包、工作台、锻造台和制箭台的制作进度显示更平滑，能及时反映饥饿导致的暂停与恢复。制作完成以服务端确认为准。

### 战斗与骑士

- 新增从木制到振金的十种长矛，支持合成、维修、品质和突进附魔。左键突刺按武器攻速恢复，按住右键可冲锋，收矛后单独计算冲锋冷却。
- 沙漠新增骆驼尸壳，由持矛尸壳和持弓焦骸共同骑乘。主世界新增骷髅马骑士和僵尸马骑士，骷髅骑手使用弓，僵尸骑手持铁长矛冲刺。
- 玩家平打和斜打时，水平与垂直距离都按完整武器触及范围判定。原版近战与 Better Combat 的客户端选取和服务端校验采用相同规则。等级加成默认每满 10 级增加 0.1 格，最多增加 1 格，可在配置中调整。旧的高低差距离设置已移除。
- 只有实际攻击的武器带有横扫之刃时，近战才能同时命中多个目标，Better Combat 同样适用。怪物持械不再额外增加近战距离。
- 附魔金苹果提供 2 分钟伤害吸收 IV（8 颗金心）和 1 分钟抗性提升 II。生命恢复 II 和抗火 I 仍各持续 1 分钟。
- 修复同时使用 Punchy 和 Better Combat 时切换战斗模式后的攻击动画。副手提灯不再遮挡第一人称攻击视野。第三人称潜行攻击保留资源包的躯干和腿部姿势，双臂与袖层跟随武器动作。

### 怪物与血月

- 主世界和地底的每个试炼刷怪笼最多可完成一次普通试炼和一次不祥试炼，所有玩家共享进度。普通试炼发奖后，携带不祥之兆或试炼之兆靠近即可开启不祥试炼，无需等待冷却。无论此前是否完成过普通试炼，通关不祥试炼后该笼都会永久停用。
- 八档怪物护甲的默认启用日期延后到原来的 1.5 倍，皮革从第 24 天开始，振金从第 216 天开始。迁移旧配置时优先保留手动设置的日期区间。
- 掠夺者、卫道士、唤魔者和幻术师生成时，会按存档达到过的最高天数，为每个空护甲槽抽取装备。护甲随模型动作显示，保留原有武器和巡逻队长旗帜。
- 主世界血月全天的敌对生物自然刷怪间隔减半。安装 ITE 时采用扩展的间隔设置。白天雷雨和夜间干雷期间，每个活动区块每刻的落雷尝试概率从 1/20000 提高到 1/10000。
- 常规索敌范围为同维度玩家周围各轴 25 格，包含立方体的边界和角点。怪物锁定玩家后会持续追击，直到另一名符合反击条件的玩家命中它，或原目标脱战。
- 被追击玩家的客户端可以为附近怪物建议路线，服务端逐段校验，并将绕路搜索分摊到多个游戏刻。超出常规索敌范围后，已有目标的怪物通常每 60 刻重新寻路一次，间隔内继续沿原路线移动。
- 敌对怪连续 5 分钟没有玩家目标时会被清理，骑士符合条件的野生坐骑也会一并清理。读档后续计，重新锁定玩家会重置计时。命名怪、Boss 和驯服的坐骑受保护。

### 出行与生存

- 用一艘普通船和四块木板可合成四座木筏，支持发射器投放。2.75 格宽的一体式甲板设有两排座位，每个座位都有独立船桨和双手划桨动作。适配 Touch 'n Motion、Not Enough Animations 和 EMF 玩家模型。
- 修复开启加速实体渲染时，玩家坐在普通船和箱船内双腿消失的问题。
- 地面疾跑每格的基础耗竭从 0.05 降至 0.025，营养消耗与步行一致。每成功挖掉一个方块结算 0.01 基础耗竭，再应用相应修正。中断挖掘不扣耗竭。
- 柠檬种子、甜菜种子和火把花种子恢复食用，每颗提供 1 点饱食度、1 点营养及与西瓜种子相同的必需脂肪。瓶子草荚果每份补充 1 点饱和度。对准耕地使用时优先播种。
- 用本体镰刀或简易刀剑（Simply Swords）的战镰采收矮草和高草，有 20% 概率掉落一粒小麦种子。空手采收仍为 12.5%。南瓜汤和花朵沙拉返还的空碗可与普通碗堆叠至 16 个。
- 恢复 R196 黑曜石生成规则。流动岩浆下落到侧面有水源或流水的空格时，会在落点生成黑曜石。挖走后，上游岩浆可再次流入。

### 动物、作物与村民

- 陆生动物仅在蓝月夜自然补刷，新区块仍会生成初始动物。水生动物在普通日也可自然补刷。
- 鱼类补刷频率和平均鱼群规模减半，完整单人刷怪区域的鱼类上限从 20 降至 10。鱼类会避开 8 格内的水中玩家，逃离速度为玩家标准游速的 80%，受击后提高至 95%。鱼类死亡不再掉落经验球。
- 鸡繁殖后，双亲的冷却时间均调整为 20 分钟。
- 自然南瓜地的单簇产量约降低三成，生成南瓜地的概率不变。红色和棕色巨型蘑菇方块掉出小蘑菇的概率降低三成，精准采集仍可获得完整方块。
- 交易和治疗带来的村民正面声望减半，伤害和击杀带来的负面声望翻倍。Jade 会显示成年职业村民的库存、最早补货倒计时和工作站状态。

### 世界加载与界面

- F3 界面逐轴显示 X、Y、Z 整数方块坐标，并显示主世界降雨与雷暴的剩余时间及次日天气预报。
- 单人世界可直接使用 `/seed`。开放到局域网后，房主和访客都需要二级命令权限。独立服务器沿用原版权限，重新创建存档时沿用原种子。
- 登录时优先发送落点周围的九个区块，客户端确认地形已渲染后再让玩家入场。重连时恢复原有载具。修复与 ModernFix 共用时单人世界卡在加载地形的问题。
- 跳过不必要的作物逐刻检查，减少保存区块时重复的调色板转换。结构解锁进度会核对已有合成统计，首次检查 CurseForge 更新时改为在后台初始化网络请求。

构建文件为 `MITE-Modern-0.4.4.jar`。

运行环境为 Minecraft 1.21.1、Java 21 和 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
