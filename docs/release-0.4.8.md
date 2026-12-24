# MITE: Modern 0.4.8

December 24, 2026. Developed by NingMeng123.

## Changes since 0.4.7

### Enchanting and anvils

- If an item can roll an enchantment at the enchanting table, you can also apply a book of that level at an anvil. Book-only combinations still work, including Sharpness on axes, Thorns on helmets and Smite on maces. Material level caps, disabled enchantments and conflicts still apply.
- **Smite books now work on vibranium swords**, war hammers and other weapons that accept Sharpness, including daggers, knives, battle axes, scythes and Phantom Blades. By default, Sharpness and Bane of Arthropods still conflict with Smite. Phantom Blades use the conflict rules of a sword of the same material.
- With Simply Swords installed, you can now collect all **15 types of runic weapon** after applying an enchanted book. The first rune roll no longer changes the preview while you pick up the result with an empty cursor. Normal rune generation during smithing and inventory use is unchanged.

### Workbench tiers and JEI

- A higher-tier workbench can now craft lower-tier smithing tables. Meeting the minimum tier also counts toward recipe book unlocks. Ingredients and minimum tiers are unchanged.
- JEI lists all eligible workbenches for smithing and fletching table recipes, including higher tiers.
- Fixed a startup failure with MITE: Modern ITE when the add-on checked which workbench a smithing table requires.

### Netherite ingots

Craft **1 netherite ingot** on a mithril, adamantium or vibranium workbench. Place 1 netherite scrap in the center, 4 gold ingots along the sides and 4 mithril nuggets in the corners.

| Left | Center | Right |
| --- | --- | --- |
| Mithril nugget | Gold ingot | Mithril nugget |
| Gold ingot | Netherite scrap | Gold ingot |
| Mithril nugget | Gold ingot | Mithril nugget |

The old recipe no longer works. Crafting difficulty remains 25,600. A netherite block still yields 9 ingots. JEI lists all three eligible workbenches for both recipes.

### Clerics and emerald payments

- Every time a cleric advances to Apprentice, Journeyman, Expert or Master, it gets **two independent 50% chances** to offer an extra enchanted book. The chances of getting zero, one or two new offers are 25%, 50% and 25%. The cleric keeps its regular trades.
- Each book rolls its enchantment, level and price separately using the R196 librarian rules. Existing clerics start rolling at their next promotion. Opening the trade screen, restocking and reloading leave the rolls intact. JER previews these offers from Apprentice onward.
- When a trade charges matching emeralds in both payment slots and the total fits in one slot, the left slot now shows the full price. For example, a 32 + 8 offer shows **40 emeralds**. Selecting it pulls from multiple inventory stacks, which still hold up to 32 each. JER shows the combined price too.
- Offers that require two different items or more than 99 emeralds still use both slots. Existing discounts, demand and trade uses carry over.

### Soul sand and Underworld mining

- **Soul sand no longer collapses** when placed in midair, deprived of support, stepped on or hit by a nearby chain collapse. Dirt, coarse dirt, podzol, rooted dirt and mycelium still collapse as before.
- Old saves clear pending soul sand collapse checks and restore scheduled bubble column updates. Blocks already falling can land normally and stay in place.
- The default height range for stone-hosted adamantium ore in the Underworld is now **Y = −64 through 168**, inclusive. The upper limit applies to the whole vein. Deepslate adamantium keeps its original height distribution. Generation attempts and chances are unchanged. Resetting `underworld_generation.adamantium.height_range` restores the new range.

Build file `MITE-Modern-0.4.8.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖从 0.4.7 正式版到 0.4.8 正式版的改动。

### 附魔台与铁砧

- 同一件装备在附魔台能抽到的附魔，也可以用同级附魔书在铁砧上获得。斧头打锋利、头盔打荆棘、重锤打亡灵杀手等仅限附魔书的组合仍然可用。材质等级上限、禁用项和附魔互斥规则继续生效。
- **振金剑可以使用亡灵杀手附魔书了**。战锤，以及能附上锋利的短剑、小刀、战斧、镰刀和幻灵刃等武器也支持亡灵杀手。默认情况下，已有锋利或节肢杀手的武器仍不能再附上亡灵杀手。幻灵刃按同材质剑的规则判断附魔冲突。
- 修复简易刀剑（Simply Swords）**15 种符文武器**打书后无法取出的问题。鼠标没有拿着物品时，点击铁砧成品不再因首次随机生成符文而改变预览。正常锻造和背包交互中的符文生成规则保持不变。

### 工作台等级与 JEI

- 高阶工作台现在可以制作低阶锻造台。制作和解锁配方书都按最低工作台等级判断，原材料和最低等级要求保持不变。
- JEI 会列出所有能制作锻造台、制箭台的同级及更高阶工作台。
- 修复安装 MITE: Modern ITE 后，扩展查询锻造台所需工作台时可能导致游戏启动失败的问题。

### 下界合金锭配方

在**秘银、艾德曼或振金工作台**上，中心放 1 个下界合金碎片，上下左右各放 1 个金锭，四角各放 1 个秘银粒，即可合成 **1 个下界合金锭**。

| 左 | 中 | 右 |
| --- | --- | --- |
| 秘银粒 | 金锭 | 秘银粒 |
| 金锭 | 下界合金碎片 | 金锭 |
| 秘银粒 | 金锭 | 秘银粒 |

旧配方已失效。制作难度仍为 25,600，下界合金块仍可拆成 9 个锭。JEI 会为这两种配方列出上述三种工作台。

### 牧师附魔书与绿宝石付款

- 牧师升到学徒、老手、专家和大师时，每次升级都有**两次独立的 50% 机会**追加附魔书交易。新增 0、1、2 项的概率依次为 25%、50%、25%。常规交易全部保留。
- 每本书的附魔、等级和价格都按 R196 图书管理员的规则单独抽取。旧存档中的牧师从下次升级开始参与判定。打开交易界面、补货和读档都不会重抽。JER 从学徒等级起展示这些交易。
- 两个付款格收取相同的绿宝石且总数能放进一格时，左格会显示总价，右格留空。例如，原来分成 32 颗和 8 颗的报价，现在直接显示 **40 颗绿宝石**。点选报价可从背包中跨组凑齐，背包内仍为每组最多 32 颗。JER 预览也会显示合并后的价格。
- 需要两种不同物品或总价超过 99 颗绿宝石的交易仍使用两格。已有折扣、需求值和交易次数均会保留。

### 灵魂沙与地底采矿

- **灵魂沙不再坍塌**。悬空放置、挖掉支撑、踩踏或相邻土块发生连锁坍塌时，灵魂沙都会留在原位。泥土、粗泥土、灰化土、缠根泥土和菌丝体仍按原规则坍塌。
- 旧存档会清理灵魂沙待坍塌标记，并恢复气泡柱原定的更新时间和优先级。已经在半空的灵魂沙可正常落地，之后不会再次坍塌。
- 地底世界浅层艾德曼矿的默认生成范围调整为 **Y = −64 至 168**，包含两端，整条矿脉都受上限约束。深层艾德曼矿的高度分布保持不变，两种矿石的生成尝试次数和通过率也不变。还原 `underworld_generation.adamantium.height_range` 的默认设置即可使用新范围。

构建文件为 `MITE-Modern-0.4.8.jar`。

运行环境为 Minecraft 1.21.1、Java 21 和 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
