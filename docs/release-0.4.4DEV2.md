# MITE: Modern 0.4.4DEV2

December 7, 2026. Developed by NingMeng123.

This changelog covers changes since the 0.4.3 stable release.

## Changes

- Delayed the default dates for all eight monster armor tiers to 1.5 times their previous values. Leather starts on day 24 and vibranium on day 216. Existing configurations migrate tier by tier, with priority given to custom date ranges.
- Newly spawned pillagers, vindicators, evokers and illusioners now roll armor for each empty slot based on the highest world day reached. Their armor follows their poses and preserves their weapons and patrol captain banners.
- Jade shows stock, the earliest restock time and workstation status for adult villagers with professions. Positive reputation from trading and curing is halved, and negative reputation from harming or killing villagers is doubled.
- Land animals replenish naturally only during blue moon nights. New chunks still receive their initial animals. Aquatic animals can spawn on ordinary nights, with fish spawn attempts and school sizes halved and the cap for a full single-player spawn area reduced from 20 to 10 fish.
- Fish flee from swimming players within eight blocks at 80% of standard player swim speed and accelerate to 95% after being hit. Fish no longer drop experience orbs on death.
- Fixed attacks when switching between Better Combat and vanilla combat with Punchy installed. Holding a lantern in the offhand no longer blocks the first-person view during Better Combat attacks. Third-person sneak attacks preserve the resource pack's body and leg pose while the arms follow the weapon animation.
- Fixed invisible player legs in boats and chest boats when accelerated entity rendering is enabled.
- Smoothed crafting and smithing progress in the inventory, crafting tables, smithing tables and fletching tables. The progress bar reflects pauses and resumptions caused by hunger, and the server confirms completion.
- Lemon, beetroot and torchflower seeds are edible again and match melon seeds: each gives 1 point of satiation, 1 point of nutrition and the same essential fat contribution. Pitcher pods are edible again and restore 1 point of saturation. Using these items on farmland still prioritizes planting.
- The world seed remains available in single-player. The LAN host and guests need command permission level 2 to query it, and dedicated servers use vanilla permissions. Recreating a world reuses its seed.

Build file `MITE-Modern-0.4.4DEV2.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖 0.4.3 正式版以来的改动。

- 八档怪物护甲的默认启用日期延后至原来的 1.5 倍。皮革从第 24 天开始，振金从第 216 天开始。旧配置按材质逐档迁移，优先保留手动设置的日期区间。
- 新生成的掠夺者、卫道士、唤魔者和幻术师会按存档达到过的最高世界天数，为各空护甲槽抽取装备。护甲随模型动作显示，保留原有武器和巡逻队长旗帜。
- Jade 会显示成年职业村民的库存、最早补货倒计时和工作站状态。交易和治疗带来的正面声望减半，伤害和击杀村民带来的负面声望翻倍。
- 陆生动物仅在蓝月夜自然补刷，新区块仍会生成初始动物。水生动物在普通夜也可自然刷新。鱼类补刷频率和鱼群规模减半，完整单人刷怪区域的鱼类上限由 20 降到 10。
- 鱼类会感知八格内在水中的玩家，以玩家标准游速的 80% 逃离，受击后提速至 95%。鱼类死亡时不再掉落经验球。
- 修复同时使用 Punchy 时，在 Better Combat 和原版战斗模式间切换后的攻击动画。副手提灯在 Better Combat 攻击时不再遮挡第一人称视野。第三人称潜行攻击保留资源包的躯干和腿部姿势，双臂跟随武器动画。
- 修复开启加速实体渲染时，玩家坐在普通船和箱船内双腿消失的问题。
- 背包、工作台、锻造台和制箭台的制作进度显示更平滑，并及时反映饥饿造成的暂停和恢复。制作完成以服务端确认为准。
- 柠檬种子、甜菜种子和火把花种子恢复食用，效果与西瓜种子一致：每颗提供 1 点饱食度、1 点营养和同等的必需脂肪。瓶子草荚果也可食用，每份补充 1 点饱和度。对准耕地使用时优先播种。
- 单人世界可直接查询种子。开放到局域网后，房主和访客均需二级命令权限查询。独立服务器沿用原版权限，重新创建存档时沿用原种子。

构建文件为 `MITE-Modern-0.4.4DEV2.jar`。

运行环境为 Minecraft 1.21.1、Java 21，以及 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
