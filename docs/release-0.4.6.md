# MITE: Modern 0.4.6

December 16, 2026. Developed by NingMeng123.

## Changes since 0.4.5

### Phantom Blades

- All nine Phantom Blades can now receive the sword enchantments available to their material at an enchanting table or anvil. The blades have no durability and cannot receive Efficiency, Unbreaking or Mending.
- Added **Swift Strike** exclusively for Phantom Blades. Each level increases base attack speed by 5%, up to 25% at level V. The tooltip shows the resulting cooldown.
- Hits, sweeping attacks, Looting and the cooldown on return now use the blade's enchantments at launch. Switching hotbar items while the blade is flying no longer changes these effects.

### Dungeon tracking and locator eyes

- The **Mossy Dungeon Eye** sends the nearest undiscovered dungeon spawner's coordinates to your chat. In Survival, a successful search consumes one eye. You keep the eye if there is no new dungeon nearby.
- Discoveries are shared by everyone in the world and saved by dimension and spawner position. Two players searching at the same time cannot claim the same spawner. Existing discovery records, including those of offline players, are merged on upgrade.
- Eyes of Ender and ITE's Fortress Eyes and Bastion Remnant Eyes use a single roll at launch. At the end of the flight, the eye has a 20% chance to shatter and otherwise drops as an item. Reloading the entity preserves that result.

### When Dungeons Arise integration

This section applies only to worlds with **When Dungeons Arise** installed.

- Its structures unlock for everyone once the world reaches day 64 and at least one Survival player has crafted or upgraded a mithril tool. A mithril pickaxe qualifies. Weapons and armor count toward equipment progress only. On login, existing crafting statistics help restore progress in older worlds. The server announces the unlock once.
- Mobs from the mod's regular and trial spawners have 1.5× health, attack damage and armor. Reloading does not apply the bonus again.
- By default, each item type in a generated chest or barrel has a 50% chance to remain. If it remains, about half its quantity is kept, with a minimum of one. Matching items across slots are counted together. The rule covers fixed contents and borrowed loot tables. Player-placed containers and already generated items are unaffected.
- Open **World & Resources → When Dungeons Arise** to adjust the reduction from 0% to 100%. At 0% all loot is kept. At 100% no loot is generated. Multiplayer changes require administrator permission and apply to newly generated loot.
- On the first load after the update, a saved reduction of 70% changes to 50%. Other values stay unchanged. You can select 70% again afterward.

### Survival and progression fixes

- Fixed a targeting issue that caused Endermen to chase players without provocation, both up close and at a distance. Staring, retaliation, curses and Ender items still provoke them under the usual conditions.
- Lemons follow potato growth timing, blight and treatment rules while retaining their four growth stages. The Harvesting enchantment now works on lemons.
- Completed smithing upgrades now count toward shared structure requirements and personal advancements, including shift-click collection. Previews, cancellations and repeated clicks no longer grant extra credit.

Build file `MITE-Modern-0.4.6.jar`.

Requires Minecraft 1.21.1, Java 21 and NeoForge 21.1.259 or newer within the 21.1 series. Install the mod on the client and server for multiplayer.

## 中文更新日志

本日志涵盖从 0.4.5 正式版到 0.4.6 正式版的改动。

### 幻灵刃与专属附魔

- 九种幻灵刃均可通过附魔台和铁砧获得对应材质剑的附魔。幻灵刃没有耐久度，不能附魔效率、耐久或经验修补。
- 新增幻灵刃专属附魔「迅击」，每级提高 5% 基础攻速，最高 V 级提高 25%。物品提示会显示实际冷却时间。
- 命中、横扫、抢夺和回程冷却均按幻灵刃出击时的附魔结算。飞行途中切换快捷栏物品不会改变这些效果。

### 地牢定位与三种定位之眼

- 使用「苔石地牢之眼」后，聊天栏会向使用者显示最近一座尚未定位的地牢刷怪笼坐标。生存模式下，成功定位消耗 1 颗眼，附近没有新地牢时保留物品。
- 同一世界的玩家共享定位记录，按维度和刷怪笼坐标分别保存。多人同时使用也不会重复定位同一座地牢。升级时会合并旧存档中各玩家的记录，包括离线玩家的记录。
- 末影之眼、ITE 的堡垒之眼和猪灵堡垒之眼恢复原版破碎规则。每次投掷只判定一次，飞行结束时有 20% 的概率破碎，其余情况掉落原物品。飞行途中重新读档也会保留判定结果。

### 地牢浮现之时联动

安装「地牢浮现之时」（When Dungeons Arise）后，以下规则生效。

- 世界达到第 64 天，且任一生存玩家曾合成或锻造升级出一件秘银工具后，全服解锁该模组的所有结构。秘银镐可以满足条件，秘银武器和护甲只计入装备进度。旧存档可在玩家登录时从制作统计补齐进度，全服解锁提示只发送一次。
- 结构内普通刷怪笼和试炼刷怪笼生成的怪物，其生命值、攻击伤害和护甲值提高至 1.5 倍。重新读档不会重复叠加。
- 默认将宝箱和木桶中每种物品的出现概率与出现后的数量各削减 50%。同种物品跨槽合并判定，保留时至少有 1 件。规则覆盖结构预置物品和借用的战利品表，玩家放置的容器及已生成的物品不受影响。
- 在「世界与资源 → 地牢浮现之时」可将宝箱战利品削弱比例设为 0% 至 100% 的整数。设为 0% 保留全部战利品，设为 100% 不生成战利品。多人游戏中由管理员修改，保存后仅影响新生成的战利品。
- 更新后首次加载时，旧配置中的 70% 会自动改为 50%，其他数值保持不变。之后仍可手动调回 70%。

### 生存与进度修复

- 修复末影人仅因玩家靠近或进入远距离追击范围就主动追击的问题。凝视、反击、诅咒及末影物品的激怒规则保持不变。
- 柠檬沿用四个生长阶段，生长计时、病害和治疗改用马铃薯的规则。「丰收」附魔现在可以识别柠檬果实。
- 锻造升级完成的装备现在会计入全服结构解锁条件和个人成就，普通领取与快捷转移均生效。预览和取消不会增加进度，重复点击也不会多计。

构建文件为 `MITE-Modern-0.4.6.jar`。

运行环境为 Minecraft 1.21.1、Java 21 和 NeoForge 21.1.259 或更新的 21.1 系列版本。多人游戏的客户端与服务端均须安装本模组。

开发者 NingMeng123。
