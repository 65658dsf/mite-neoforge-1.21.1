# MITE: Modern 0.4.4DEV5

December 10, 2026. Developed by NingMeng123.

This changelog covers changes since 0.4.4-Dev4.

## Changes

- Added client-assisted monster pursuit to reduce server pathfinding load in multiplayer caves. By default, the pursued player's client can suggest routes for nearby monsters. The server verifies each segment and spreads detour searches across multiple ticks.
- Normal target acquisition runs within 25 blocks along each axis of a player in the same dimension, including the cube's edges and corners. Outside that range, monsters with a target try to find a pursuit route every 60 ticks and follow their existing route between attempts.
- Hostile mobs despawn after five minutes without a player target. Acquiring a player target cancels the countdown, and the timer persists across saves. Eligible wild mounts are removed with their riders. Named mobs, bosses and player-tamed mounts are protected.
- Reduced per-tick crop processing by scanning for legacy crop data once per chunk load and skipping chunks without active crop timers after migration.
- Reduced repeated palette conversions when saving chunks. Uniform sections skip index expansion, and mixed sections reuse converted local indices.

Build file `MITE-Modern-0.4.4DEV5.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖 0.4.4-Dev4 以来的改动。

- 新增客户端辅助寻路，降低多人矿洞中的服务端寻路开销。默认由被追击玩家的客户端为附近怪物建议路线，服务端逐段校验，并把绕路搜索分摊到多个游戏刻。
- 常规索敌范围为同维度玩家周围各轴 25 格，包含立方体的边界和角点。超出范围后，已有目标的敌对怪每 60 刻尝试一次追击寻路，间隔内沿已有路线移动。
- 敌对怪生成后或失去玩家仇恨后开始五分钟倒计时，重新锁定玩家会取消计时，保存和读档后仍保留计时。骑士到期时会一并清理符合条件的野生坐骑。命名怪、Boss 和玩家驯服的坐骑受保护。
- 减少区块逐刻检查作物的开销。每次加载区块只扫描一次旧作物数据，迁移后无作物计时的区块会提前跳过。
- 减少区块保存时的重复调色板转换。单一方块状态的区块段跳过索引展开，混合区块段复用已转换的局部索引。

构建文件为 `MITE-Modern-0.4.4DEV5.jar`。

运行环境为 Minecraft 1.21.1、Java 21，以及 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
