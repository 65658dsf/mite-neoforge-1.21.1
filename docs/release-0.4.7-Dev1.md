# MITE: Modern 0.4.7-Dev1

December 17, 2026. Developed by NingMeng123.

## Changes since 0.4.6

### Mob behavior and damage

- Ordinary zombified piglins, piglins, hoglins and the Warden now decide when to attack according to their own rules. Nearby target searches, long-range pursuit, zombie calls for help, world reloads, sleep checks and Phantom Blades respect those rules. Attacking a zombified piglin can still provoke the group.
- Ordinary spiders in bright outdoor light leave new targets alone. A spider that was already chasing you at dawn can keep pursuing you and spitting webs at its usual interval.
- Drowned can spot you on dry land during the day, even if you never entered the water. They can follow you ashore, strike on land and give up when you get far enough away.
- Magic damage from mobs, including witches' harming potions and ITE Dragon Zombies' breath, no longer increases with the world day. Fixed spawn modifiers and the target's defenses still apply. Arrows and explosions caused by mobs still scale with the day.

### Food, farming and building

- Eating an **enchanted golden apple** now takes 10 ticks (0.5 seconds) by default. An ordinary golden apple still takes 32 ticks (1.6 seconds). Absorption and other effects are unchanged.
- Dropped items can land on farmland, seedlings, mature crops and melon or pumpkin stems without trampling them. Zombies can still damage crops.
- Block placement uses the original R196 hardness where available. Newer blocks use material and item or block tags. For example, a cobblestone wall costs 1.5 exhaustion and a wooden slab costs 0.4 before discounts.
- Placing a door, placing a bed or merging two slabs costs exhaustion only once. Failed or canceled placements and actions that turn into eating cost no placement exhaustion. Each charge is capped at 20 before the Endurance discount. The general 15% surcharge no longer applies.

### ITE compatibility

- With ITE installed, the five-minute cleanup for mobs without a target now skips Mimic Zombies carrying a player's death inventory. The protection also covers unnamed Mimic Zombies after a world reload.

Build file `MITE-Modern-0.4.7-Dev1.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖从 0.4.6 正式版到 0.4.7-Dev1 的改动。

### 生物索敌与伤害

- 普通僵尸猪人、猪灵、疣猪兽和监守者恢复各自的攻击条件。近距离索敌、远距离追击、僵尸求援、读档、睡眠判定和幻灵刃选敌都会遵守这些条件。主动攻击僵尸猪人仍会引发群体反击。
- 普通蜘蛛在明亮的户外不会主动锁定新目标。天亮前已经盯上你的蜘蛛仍会继续追击，并按原来的间隔吐网。
- 白天即使你一直站在岸上，溺尸也能主动发现你。它们还会跟着你上岸攻击，拉开足够远的距离后才会放弃追击。
- 女巫的伤害药水、ITE 龙头僵尸的龙息等怪物魔法伤害不再随世界天数增长。怪物出生时的固定倍率和目标减伤仍然生效，怪物的箭矢和爆炸伤害仍随天数成长。

### 食物、农田与建造

- **附魔金苹果**默认食用时间从 32 tick 缩短到 10 tick（0.5 秒）。普通金苹果仍需 32 tick（1.6 秒），两者的吸收心和其他效果均保持不变。
- 掉落物落地时不再踩坏耕地、幼苗、成熟作物、西瓜藤和南瓜藤。僵尸仍能踩坏作物。
- 放置方块时优先按 R196 的硬度计算耗竭。新增方块按材质以及物品或方块标签匹配。例如，耐力减免前放置一面圆石墙消耗 1.5 点耗竭，放置一块木半砖消耗 0.4 点。
- 放置一扇门、一张床，或把两块半砖叠成一个完整方块，都只计算一次放置耗竭。放置失败、取消或转为进食时不产生放置耗竭。单次耗竭先按 20 点封顶，再应用耐力减免，不再额外增加 15%。

### ITE 兼容性

- 安装 ITE 后，保管玩家死亡物品的玩家僵尸（拟态僵尸）不再因连续五分钟没有目标而被清理。即使没有自定义名称，重新读档后也会保留。

构建文件为 `MITE-Modern-0.4.7-Dev1.jar`。

运行环境为 Minecraft 1.21.1、Java 21 和 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
