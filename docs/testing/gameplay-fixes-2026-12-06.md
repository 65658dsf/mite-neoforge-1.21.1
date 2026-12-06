# 2026-12-06 玩法问题修复

作者：NingMeng123。两个模组均保持 `0.4.2-PreView1`。

## 修改

1. **JEI 附魔显示**：物品的 `supportsEnchantment` 接口复用实际铁砧的适用规则；JEI 虚拟铁砧也调用 `R196BookAnvil.plan`，覆盖没有实体铁砧时遗漏的本体及 ITE 附魔。
2. **禁用经验修补**：默认配置、同步配置快照、随机附魔和交易候选统一禁用。保留旧装备原始附魔数据，但经验球挑选维修装备时排除禁用附魔，完整经验直接给予玩家；仅含禁用附魔的旧村民附魔书交易也会被移除。
3. **地狱疣成熟时间**：每次种植抽取 10～40 分钟的成熟时长，使用区块持久化生长计时，三个年龄阶段共享同一时长。随机刻不能提前催熟；暂停模拟、卸载区块或关闭随机刻时暂停，不补算离线时间。继续要求下界与灵魂沙，不要求日照。旧存档按已有年龄迁移，Jade 读取真实剩余时间。
4. **村民附魔书等级**：原版附魔书交易移至学徒；本体和 ITE 候选也从学徒开始。读取旧村民交易时过滤新手附魔书，不能靠旧存档绕过限制。
5. **紧急守备优先级**：保留死亡事件最高优先级，并在复活阵入口再次优先尝试紧急守备。紧急守备可用时保留位置、复活阵和绑定；冷却时才由复活阵接管。
6. **怪物流体增益**：原生水中转化会先丢弃旧实体，清空其效果，然后发布转化完成事件。因此在 `Mob.convertTo` 调用前复制增益，成功后交给新实体；保留等级、剩余时长、无限时长及隐藏效果链。普通水/岩浆接触和真实僵尸转溺尸分别回归。
7. **提灯战斗动作**：Better Combat 的真实攻击动画层活跃时，提灯让出第一人称手部、第三人称手臂姿势和持物变换；收招与取消渐出期间同样保留战斗动画控制，结束后恢复提灯姿势。支持左右惯用手及 Punchy。

## 验证

- 本体 2240 项 JUnit，ITE 43 项 JUnit，全部通过。
- 本体定向服务端回归覆盖 72 项测试，包括旧存档经验球拾取、铁砧正常/快捷取出、村民交易、水中转化及地狱疣计时。
- 1801 种地狱疣成熟时长逐一检查：10/40 分钟边界、不能提前一刻成熟、暂停和恢复。
- 实际客户端同时加载 JEI 19.57.0.451、Better Combat 2.4.0、Player Animator 2.0.4 和 Punchy 3.2b；36 组物品与附魔组合在 JEI 的已发布铁砧配方中均存在，提灯左右手、攻击和收招兼容检查通过。生成的第一/第三人称画面已检查。
- ITE 全量服务端回归 369 项中 366 项通过，包括新增的紧急守备与绑定复活阵连续两次救援用例。其余 3 项失败已使用两个仓库修改前 HEAD 的独立源码副本复现；基线为 368 项中 365 项通过。相同失败为 `monsterStepsUseFixedFactorAndOnlyCountSuccessfulHits`、`calendarAndEquipmentShareTheSameProgress`、`onlyAcceptedRecentAttackAttemptsCreateAShortDefensiveMemory`，分别涉及旧阶梯伤害测试、日期装备阶段断言和空间实体查询夹具，不属于本次 7 项问题。

## 重跑

本体定向运行：

```powershell
.\gradlew.bat -I tools/testing/gameplay-fixes.gradle -PmiteGameTestNamespaces=mite,mite_fixes,mite_trades test jar runGameTestServer
```

ITE 构建时指定同级本体：

```powershell
.\gradlew.bat -PmiteJar=../mite-neoforge-1.21.1/build/libs/MITE-Modern-0.4.2-PreView1.jar test jar compileGametestJava
```

客户端审计入口为 ITE 的 `tools/verification/gameplay-fixes-client.gradle`，同时开启 `modernIteWithJei`，在独立测试实例安装上述可选动画模组。测试不会打开玩家原有存档。

## 本次本地证据

- 本体：`build/verification/gameplay-regressions.log`、`build/test-results/test/`。
- ITE：`build/verification/gameplay-fixes-build.log`、`build/verification/gameplay-fixes-gametest.log`、`build/verification/gameplay-fixes-client-audit.json`、`build/verification/mob-render-audit/`。
- 修改前对照：工作区 `.verification/baseline/baseline-ite-gametest.log`，副本通过 `git archive HEAD` 创建。
- 交付：两个仓库 `build/libs/` 中的同版本 JAR；不含 GameTest/客户端审计代码。
