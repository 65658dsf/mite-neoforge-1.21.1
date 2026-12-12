# MITE: Modern 0.4.4-Dev3

December 8, 2026. Developed by NingMeng123.

This changelog covers changes since 0.4.4DEV2.

## Changes

- Added ten spear types across MITE's material tiers, with recipes, repairs, quality and the Lunge enchantment. Left-click thrusts recover at weapon attack speed. Releasing the right mouse button ends the charge and starts a separate cooldown.
- Added desert Camel Husks ridden by a spear-wielding Husk and a bow-wielding Parched. Skeleton horse jockeys and zombie horse jockeys can spawn in the Overworld. Skeleton riders use bows, and zombie riders charge with iron spears.
- Player melee reach now applies the full weapon reach on both the horizontal and vertical axes, with matching client and server rules for vanilla attacks and Better Combat. The level bonus is configurable and defaults to 0.1 blocks per 10 levels, up to 1 block.
- Holding a weapon no longer extends a monster's melee reach. Monsters keep pursuing their current player target until another eligible player lands a hit or the original target disengages.
- Reduced ground sprinting exhaustion from 0.05 to 0.025 per block and matched sprinting's nutrient use to walking. Successfully mining a block now costs 0.01 base exhaustion once, with the usual modifiers applied.
- The server prioritizes sending chunks around the login position and waits for the client to render the terrain before adding the player to the world. Reconnecting restores the player's vehicle. Fixed single-player worlds getting stuck on the terrain loading screen with ModernFix installed.
- Structure exploration progress now takes existing crafting statistics into account, and the first CurseForge update check initializes its network client in the background.

Build file `MITE-Modern-0.4.4-Dev3.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖 0.4.4DEV2 以来的改动。

- 新增十种材质的长矛，支持合成、维修、品质和突进附魔。左键突刺按武器攻速恢复，右键收矛后结算独立的冲锋冷却。
- 沙漠新增骆驼尸壳，由持矛尸壳与持弓焦骸共同骑乘。主世界新增骷髅马骑士和僵尸马骑士，骷髅骑手使用弓，僵尸骑手持铁长矛冲刺。
- 玩家近战的水平和垂直距离均按完整武器触及计算，原版攻击与 Better Combat 的客户端选取和服务端校验采用相同规则。等级距离加成可配置，默认每满 10 级增加 0.1 格，最多 1 格。
- 移除怪物持械带来的近战距离加成。怪物会持续追击当前玩家，直到另一名符合反击条件的玩家命中它，或原目标脱战。
- 地面疾跑的基础耗竭从每格 0.05 降至 0.025，疾跑的营养消耗与步行一致。成功挖掉一个方块时一次性结算 0.01 基础耗竭，再应用相应修正。
- 登录时优先发送落点周围的区块，客户端确认地形已渲染后才让玩家进入世界。重连时恢复玩家原有载具。修复与 ModernFix 共用时单人世界卡在加载地形的问题。
- 结构探索进度会核对已有合成统计，首次检查 CurseForge 更新时改为在后台初始化网络请求。

构建文件为 `MITE-Modern-0.4.4-Dev3.jar`。

运行环境为 Minecraft 1.21.1、Java 21，以及 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
