# MITE: Modern 0.4.7-Dev3

December 19, 2026. Developed by NingMeng123.

## Changes since 0.4.7-Dev1

### 0.4.7-Dev3

- Hostile mobs that successfully pick up an item are now exempt from the **five-minute cleanup for mobs without a player target**. A zombie that picks up a sword or eats dropped meat stays protected even after the sword breaks, the food is gone or the world reloads. A wounded skeleton using a bone to heal also qualifies.
- A mob that ignores a dropped item gains no protection. Simply spawning with equipment or being able to pick up loot does not count.
- On older saves, the game recognizes previously collected equipment when the mob is marked to persist and the equipped item is guaranteed to drop. Once recorded, the protection survives losing that item.
- The zombie equipment test now keeps a player nearby so the zombie can actively walk to a better weapon. The tests also cover name tags, reloading and the cleanup of riders and mounts.

### 0.4.7-Dev2 (including the December 19 rebuild)

#### Curing zombie villagers

- Use an **enchanted golden apple** on a zombie villager with Weakness to cure it immediately. Either hand works. Survival consumes one apple, Creative consumes none, and a failed attempt without Weakness costs nothing. An ordinary golden apple still takes 3–5 minutes.

#### Underworld coal

- Regular and deepslate coal ore are now disabled by default in newly generated Underworld chunks. The default for `underworld_generation.coal.chance_percent` changed from 10 to 0. Existing settings keep their saved value. To disable coal in an existing setup, set it to `0`. Existing chunks, Overworld coal and other ores are unaffected.

#### Villager trading

- Villagers of every rank now wait **at least 40 minutes** (48,000 game ticks at 20 TPS) before restocking. The first completed trade with a fully stocked villager starts the timer. Once the wait ends, the villager must reach their workstation during working hours.
- Further trades and reloading the world keep the original deadline. Sleeping through the night or changing the time of day cannot shorten the wait. A villager who becomes a zombie and is cured keeps the core mod's trade history and restock timer. Trading with a master or letting them restock does not unlock more offers.
- With Jade installed, the countdown accounts for both the remaining wait and the next working period.
- Reputation and Hero of the Village discounts now have a combined limit. The first payment slot costs **at least half the base price**, rounded up. A trade costing 9 emeralds still costs at least 5. The second payment slot stays at full price. Poor reputation can still raise prices.

#### Workbench titles

- All ten material workbenches now show their localized block name above the crafting grid, so you can tell which table you opened.

Build file `MITE-Modern-0.4.7-Dev3.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖从 0.4.7-Dev1 到 0.4.7-Dev3 的改动。

### 0.4.7-Dev3

- 敌对生物成功拾取物品后，**不再因连续五分钟没有锁定玩家而被清理**。例如，僵尸捡到剑后，即使剑损坏或丢失，重新读档后也会保留。僵尸吃掉地上的肉、受伤的骷髅拾取骨头回血，同样会获得保护。
- 怪物拒收地上的物品时不会获得保护。仅具备拾取能力或出生时自带装备，也不算成功拾取。
- 读取旧存档时，如果怪物已被标记为不会自然消失，且身上有必定掉落的装备，游戏会补记拾取记录。此后即使失去这件装备，保护仍然有效。
- 修正了僵尸拾取装备测试中因附近没有玩家而暂停寻路的问题，补充了命名牌、重新读档和骑乘关系下的清理测试。

### 0.4.7-Dev2（含 12 月 19 日重建内容）

#### 治愈僵尸村民

- 对处于虚弱状态的僵尸村民使用**附魔金苹果**，右键即可立即治愈，主手和副手均可。生存模式消耗 1 个，创造模式不消耗。目标没有虚弱效果时不会消耗苹果。使用普通金苹果仍需等待 3–5 分钟。

#### 地底煤矿

- 地底世界的新区块默认不再生成普通煤矿和深层煤矿。`underworld_generation.coal.chance_percent` 的默认值从 10% 调整为 0%。已有配置会保留显式设置的数值，想要关闭生成可手动改为 `0`。已生成的区块、主世界煤矿和其他矿石均不受影响。

#### 村民交易

- 所有等级的村民补货前都要**至少等待 40 分钟**（20 TPS 下为 48,000 个游戏刻）。从库存全满后的第一笔成交开始计时。时间到了，村民还需要在工作时段到达工作站才能补货。
- 继续交易或重新读档都不会重置计时，睡觉跳过夜晚或修改昼夜时间也无法提前补货。村民被感染再治愈后会保留本体的交易记录和原定补货时间。大师级村民继续交易或补货都不会再解锁新交易。
- 安装 Jade 后，补货倒计时会同时考虑剩余等待时间和村民的工作时段。
- 声望与「村庄英雄」的折扣叠加后，第一支付槽**最低五折**，遇到奇数向上取整。例如，原价 9 颗绿宝石的交易最低需付 5 颗。第二支付槽仍按原价收取，负面声望仍会导致涨价。

#### 工作台标题

- 10 种材质的工作台都会在合成栏上方显示当前工作台的本地化名称，打开界面就能分辨所用的工作台。

构建文件为 `MITE-Modern-0.4.7-Dev3.jar`。

运行环境为 Minecraft 1.21.1、Java 21 和 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
