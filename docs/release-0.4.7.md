# MITE: Modern 0.4.7

December 20, 2026. Developed by NingMeng123.

## Changes since 0.4.6

### Villager trades

- Novice farmers can now offer **1 emerald for 22 lemons** at the base price. Each restock allows up to 16 sales, worth 2 villager XP each. Existing offer lists stay intact.
- Villagers quote the full amount even when it exceeds one inventory stack. Each payment slot can temporarily hold up to **99 matching items**. Select an offer to fill it automatically or add items in batches. You can pay 16 lemons, then add the remaining 6. Unused items return in normal stacks when you take them back, switch offers or close the screen. Overflow drops beside you on closing.
- R196 offers once again use their full base quantities, including 18–21 wheat or 14–21 white wool. The gravel trade takes 4 gravel and 1 emerald for 4 or 5 flint. R196 enchanted books cost 1 ordinary book plus the full emerald price, up to 71 emeralds in the second slot.
- Existing offers keep their uses and demand. Recognizable R196 offers previously capped at 16 wheat or 8 white wool now use the original minimum of 18 or 14. Old enchanted book offers that used both slots for emeralds regain the book cost and keep the saved emerald total. Older saves did not record the excess above 64.
- Reputation and Hero of the Village discounts can reduce the first payment to **half the base price, rounded up**. A price of 9 can fall to 5. The second payment stays at full price and negative reputation can still raise prices.

### Restocking and curing

- Villagers of every rank need **at least 40 minutes** (48,000 game ticks at 20 TPS) after the first trade from full stock. They must then reach their workstation during working hours. Jade accounts for both the wait and working hours.
- More trades, reloading, sleeping and changing the time of day cannot restart or skip the wait. A villager keeps the core trade history and restock deadline through infection and curing. Master villagers no longer unlock new offers on trade or restock.
- Use an **enchanted golden apple** in either hand on a weakened zombie villager to cure it instantly. Survival consumes one apple. Creative mode and attempts without Weakness consume none. Ordinary golden apples still take 3–5 minutes to cure.
- Eating an enchanted golden apple now takes 10 ticks (0.5 seconds) by default, down from 32. An ordinary golden apple still takes 32 ticks (1.6 seconds). Both retain their effects.

### Mobs and combat

- Zombies, zombie villagers, husks, drowned, illagers and ravagers can hunt villagers day or night under their usual targeting rules. Vexes can assist evokers. Valid targets persist through dawn and reloading. Baby villager protections still apply. The extra hunts for animals remain limited to Overworld Blood Moon nights.
- Drowned can spot players and villagers on dry land during the day and follow them ashore. Spiders in bright daylight leave new targets alone outdoors, but continue chasing and throwing webs if they spotted you before dawn.
- Zombified piglins, piglins, hoglins and the Warden follow their own aggression rules again. These rules also apply to zombie calls for help, pursuit, reloading, sleep checks and Phantom Blades. Provoked zombified piglins can still retaliate in groups.
- A hostile mob that picks up equipment, eats dropped food or uses an item for repairs survives the five-minute idle cleanup, even after the item breaks or the world reloads. Naturally equipped gear and rejected items grant no protection. With ITE installed, unnamed Mimic Zombies holding death inventories are protected too.
- Harming potions, Dragon Zombie breath and other mob magic no longer scale with world age. Spawn modifiers and defenses still apply. Mob arrows and explosions still scale with the day count.

### Farming, building and mining

- Dropped items no longer trample farmland, seedlings, mature crops or melon and pumpkin stems. Zombies still can.
- All ten workbench types now show their localized names above the crafting grid.
- Block placement uses R196 hardness where available and material or item and block tags for other blocks. Before Endurance, a cobblestone wall costs 1.5 exhaustion and a wooden slab costs 0.4. Placing a door or bed, or merging slabs, costs one placement. Failed attempts cost nothing. Exhaustion is capped at 20 before Endurance, with the extra 15% charge removed.
- New Underworld chunks no longer generate coal or deepslate coal by default. The default for `underworld_generation.coal.chance_percent` changed from 10 to 0. Existing explicit values are preserved. Set it to `0` to disable coal in an existing configuration. Generated chunks, Overworld coal and other ores are unaffected.

Build file `MITE-Modern-0.4.7.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖从 0.4.6 正式版到 0.4.7 正式版的改动。

### 村民交易

- 新手农民有机会收购柠檬，平价时 **22 个柠檬换 1 颗绿宝石**。每轮最多交易 16 次，每次给村民 2 点经验。已有货单不会重抽。
- 所有职业的村民都会按完整数量报价。两个付款格都能临时合并多组同类物品，**每格最多放 99 个**。点选报价可以自动凑齐材料，也能分次付款。例如，先放 16 个柠檬，再补 6 个即可成交。取回材料、切换交易或关闭界面时，剩余物品按背包上限分组。关窗时背包装不下的物品会掉在身边。
- R196 额外货单恢复原始报价区间，例如 18–21 个小麦或 14–21 个白色羊毛。砂砾加工用 4 个砂砾和 1 颗绿宝石换 4 或 5 个燧石。R196 附魔书交易收取 1 本普通书，第二格一次付清全部绿宝石，最高 71 颗。
- 旧货单保留已用次数和需求值。能识别出数量被截断的 R196 货单，会将 16 个小麦、8 个白色羊毛分别修复为原区间下限 18 个和 14 个。原来两格都收绿宝石的附魔书交易会恢复普通书费用，绿宝石沿用存档中的合计数量。旧存档没有记录超过 64 颗的差额。
- 声望与「村庄英雄」折扣叠加后，第一格**最低五折，向上取整**。例如，原价 9 颗绿宝石最低收 5 颗。第二格仍按原价收取，负面声望仍可能导致涨价。

### 补货与治愈

- 所有等级的村民都从满库存后的第一笔成交开始计时，补货前**至少等待 40 分钟**（20 TPS 下为 48,000 个游戏刻）。时间到了还需要在工作时段回到工作站。Jade 的补货倒计时会同时考虑等待时间和工作时段。
- 继续交易、读档、睡觉跳夜或修改昼夜时间都无法重置或跳过等待。村民被感染再治愈后会保留本体的交易记录和原定补货时间。大师级村民不会再因交易或补货解锁新货单。
- 主手或副手拿着**附魔金苹果**右键处于虚弱状态的僵尸村民，即可立即治愈。生存模式消耗 1 个，创造模式或目标没有虚弱效果时不消耗。普通金苹果仍需等待 3–5 分钟。
- 附魔金苹果的默认食用时间从 32 tick 缩短至 10 tick（0.5 秒）。普通金苹果仍需 32 tick（1.6 秒），两者的食用效果均保持不变。

### 生物与战斗

- 僵尸、僵尸村民、尸壳、溺尸、灾厄村民和劫掠兽等恢复按各自的条件全天攻击村民。恼鬼可以协助唤魔者攻击村民。天亮或读档后仍会保留有效目标。幼年村民保护规则继续生效，额外的动物捕猎仍限于主世界血月夜晚。
- 白天溺尸也能发现站在岸上的玩家和村民，并上岸追击。普通蜘蛛在明亮的户外不会主动锁定新目标，天亮前已盯上你的蜘蛛仍会追击和吐网。
- 普通僵尸猪人、猪灵、疣猪兽和监守者恢复各自的攻击条件。僵尸求援、远近距离追击、读档、睡眠判定和幻灵刃选敌都会遵守这些条件。激怒僵尸猪人仍会引发群体反击。
- 敌对生物捡起装备、吃掉地上的食物或用物品修复自身后，即使物品损坏、耗尽或重新读档，也不会因五分钟未锁定玩家而被清理。出生自带的装备和拒收的物品不会触发保护。安装 ITE 后，保管死亡物品的玩家僵尸（拟态僵尸）即使没有命名也会保留。
- 女巫的伤害药水、ITE 龙头僵尸的龙息等怪物魔法伤害不再随世界天数增长。出生时的固定倍率和目标减伤仍然生效，怪物的箭矢和爆炸伤害仍随天数成长。

### 农田、建造与采矿

- 掉落物落地时不再踩坏耕地、幼苗、成熟作物、西瓜藤和南瓜藤。僵尸仍能踩坏作物。
- 10 种工作台都会在合成栏上方显示各自的本地化名称。
- 放置方块优先按 R196 硬度计算耗竭，其他方块按材质、物品或方块标签匹配。耐力减免前，圆石墙耗竭为 1.5 点，木半砖为 0.4 点。放门、放床或合并半砖只计一次，放置失败不计费。单次耗竭先按 20 点封顶，再应用耐力减免，取消额外的 15% 加成。
- 地底世界的新区块默认不再生成普通煤矿和深层煤矿。`underworld_generation.coal.chance_percent` 的默认值从 10 调为 0。旧配置会保留已设置的值，想关闭生成可手动改为 `0`。已生成的区块、主世界煤矿和其他矿石均不受影响。

构建文件为 `MITE-Modern-0.4.7.jar`。

运行环境为 Minecraft 1.21.1、Java 21 和 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
