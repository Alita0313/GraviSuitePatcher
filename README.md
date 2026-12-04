# Gravitation Suite Patcher: Reforged

Fixes several issues in Gravitation Suite (1.12.2), and merges the functionality
of GraviFlyFix 1.2 by ancap (flight fix + armor upgrade for the GraviChestplate).

**Requires: MixinBooter 12.x + Gravitation Suite 3.1.1+ + IndustrialCraft 2**

---

## 修复内容

### 1. 高级钻头在矿机中崩溃（原 1.0.x 补丁）
- **现象**：高级钻头放入矿机（Miner）使用时[游戏崩溃](https://pastebin.com/HjFY2MHH)
- **原因**：GraviSuite 未覆写 IC2 `ItemDrill` 声明的 `energyUse` / `breakTime` / `breakBlock` 三个方法
- **修复**：补齐三个覆写，并按钻头模式返回正确数值——
  正常 40EU/15 挡、大洞 40EU/50 挡、省电 20EU/50 挡、精细 6EU/160 挡；
  破坏方块按模式电耗（`DrillMode.energyCost`）实际扣电

### 2. 高级钻头偶发崩溃（原 1.0.x 补丁）
- **现象**：使用高级钻头时[偶发崩溃](https://pastebin.com/LSz9Hcx1)
- **原因**：null 被传入 `ItemAdvancedDrill#getBrokenBlocks`
- **修复**：玩家为 null 时直接返回空集合

### 3. 终极兰波顿背包 JEI 缺失物品（原 1.0.x 补丁）
- **现象**：JEI 中终极兰波顿背包配方显示缺失物品
- **原因**：配方引用的兰波顿背包在 IC2 Experimental 配置档下不存在
- **修复**：配方仅在 IC2 Classic 配置档下注册

### 4. 重力胸甲飞行权限丢失（合并自 GraviFlyFix 1.2，作者 ancap）
- **现象**：登录、跨维度等玩家能力重置节点后，重力胸甲赋予的飞行权限丢失；更换胸甲后权限未及时收回
- **修复**：在登录 / 跨维度 / 胸甲槽位变更三个事件点同步 `allowFlying`

### 5. 重力胸甲防护（合并自 GraviFlyFix 1.2，作者 ancap；数值按 1.7.10 还原）
- **辐射防护**：胸甲有电时提供 IC2 防化服式防护（`IHazmatLike`）

### 6. 重力胸甲飞行手感还原 1.7.10（本补丁新增）
- **现象**：1.7.10 开引擎后是纯粹的创造模式无惯性飞行；1.12.2 移植版变成 IC2 喷气背包
  推进模式，有明显升降惯性，必须额外开悬停模式才能滞空
- **修复**：关闭 IC2 喷气推进路径（`JetpackLogic` 门控恒 false，无推进/惯性/音效/粒子），
  改由创造飞行管理器接管——引擎开启且电量 ≥ 10000 EU 时赋予 `allowFlying`
  （双击空格起飞、纯创造手感），实际飞行耗电 278 EU/t（满电约 3 小时）；
  引擎关闭或电量不足立即收回飞行。创造/旁观模式玩家不受干涉

### 7. 重力胸甲护甲吸收还原 1.7.10（v2.1.0 改版）
- **现象**：1.12.2 移植版每点伤害耗电误设为 20000 EU（1.7.10 为 2000），且对穿透
  护甲类伤害（魔法等）无任何防护
- **修复**：`getProperties` 按 1.7.10 原版数值实现——单件吸收 44% 伤害
  （基础 0.4 × 吸收比 1.1），剩余 56% 真实掉血（受击抖动/红闪/音效/击退/
  节奏全部走原版管线，天然还原），每吸收 1 点伤害放电 2000 EU（原值），
  吸收上限 = 25 × 电量 / 2000；穿透护甲类伤害经 handleUnblockableDamage
  同样参与吸收结算

### 8. 金刚杵精准采集修复（本补丁新增）
- **现象一（吞内容物）**：精准模式采集潜影盒等依赖方块实体（TileEntity）数据的方块时
  掉出"空盒"，内容物被吞
- **原因一**：原版代码在移除方块（连带销毁 TileEntity）之后才获取 TileEntity
  传给掉落逻辑，必然拿到 null；原版 Minecraft 的标准流程是移除前捕获
- **修复一**：在方块移除前捕获 TileEntity 并重定向掉落逻辑处的获取调用，
  与原版时序对齐
- **现象二（强拆防爆方块）**：金刚杵的 canHarvestBlock 覆写只排除了基岩，
  末地门框、屏障、模组防爆方块（硬度 < 0）在精准模式下仍会被拆除
- **修复二**：精准模式下硬度为负的方块直接拒绝破坏
- 注：本修复不改变金刚杵原本正确的行为——Forge 破坏事件（领地保护有效）、
  标准掉落管线、3333 EU/次耗电均保持原样

### 9. 重力胸甲面板护甲属性修复（本补丁新增）
- **现象**：IC2 电动护甲基类未注册护甲/韧性属性，胸甲面板显示为零甲，
  直接读取护甲属性的模组计算（如穿甲公式）也把它当裸甲
- **修复**：以原版胸甲槽位标准修饰符（UUID 不可变，兼容保护附魔/饰品叠加）
  按 1.7.10 精确还原——9 点护甲（round(20×0.4×1.1)），无韧性修饰符（1.7.10 无韧性概念）
- 注：物理减伤本身无需此项——ISpecialArmor 已委托量子胸甲实现
  （100% 吸收率，每点伤害 2000 万 EU 级电量上限），加上绝对免伤事件三层覆盖；
  此项补齐的是显示面板与属性读取类模组的观感/计算

### 10. 高级钻头 3×3 模式幽灵方块修复（本补丁新增）
- **现象**：大洞模式挖沙子/沙砾/泥土等软方块时，客户端显示方块已破坏但服务端
  状态未对齐，产生隐形碰撞箱卡住玩家，需重进或右键空气才恢复
- **原因**：钻头的 3×3 破坏只对成功破坏的方块逐个发包，客户端预测与服务端
  破坏集合在多种时序下（含 BreakEvent 被取消时中断循环漏发后续包）产生偏差
- **修复**：大洞模式破坏结束后，服务端向挖掘者权威重发目标周围 3×3×3 的
  方块状态包（SPacketBlockChange，原版单块挖掘的同款同步机制）——任何预测
  偏差当 tick 即被纠正
- **顺带修复**：3×3 破坏的 harvestBlock 同样存在"方块移除后才取 TileEntity"
  的时序 bug（与金刚杵同款），已在移除前逐块捕获，潜影盒等内容物方块
  不再被吞

### 13. 高级钻头附魔解锁（本补丁新增）
- **现象**：高级钻头无法附魔——附魔台不出选项，铁砧也拒收附魔书
- **原因**：IC2 电动工具基类两道锁：getItemEnchantability 硬编码 0、
  isBookEnchantable 硬编码 false
- **修复**：覆写解锁，附魔能力设为铁级（14）。时运/精准采集完整生效；
  效率增益有限（钻头自身速度已超过效率 V 等效值）；耐久附魔无意义
  （电动工具耐久条是电量显示）

### 11. 重力工具第三方机械兼容修复（本补丁新增）
- **现象一**：扳手/螺丝刀模式对通用机械、热力膨胀、末域接口等遵循 Forge 通用
  旋转标准（Block#rotateBlock）的第三方机器完全无效
- **现象二**：扳手/螺丝刀模式右键第三方机器时连机器自身的 GUI 都无法打开
  （"右键无响应"）
- **原因**：移植版只识别 IC2 自家的 IWrenchable 接口；且非 IC2 方块时返回
  FAIL，在 Forge 交互链中短路，挡掉了后续一切交互
- **修复**：IC2 判定之后兜底调用 Forge 通用 rotateBlock（成功耗电 50 EU，
  与工具自身 ROTATE 常量一致）；无法旋转时返回 PASS 放行方块自身交互

### 12. 兰波顿背包供电还原 1.7.10（本补丁新增）
- **现象**：穿戴兰波顿背包后不再给背包/快捷栏中的电动物品充电
- **原因**：1.7.10 的兰波顿背包自带 onTick 供电循环，1.12.2 移植版把该逻辑整个丢弃，
  类成了空壳；IC2 的穿戴供电入口只服务于自家喷气背包，不会覆盖第三方背包
- **修复**：在两个兰波顿背包（高级/终极）的共同基类上补回 onArmorTick 充电循环——
  服务端每 tick 从背包向主物品栏（含快捷栏）电动物品转移能量，单 tick 上限为
  背包传输限制（高级 30000 EU/t），仅充不高于背包等级的物品

---

## English Summary

1. **Advanced Drill crashes in a Miner** — added missing `energyUse`/`breakTime`/`breakBlock`
   overrides with per-drill-mode values ([original crash](https://pastebin.com/HjFY2MHH))
2. **Occasional Advanced Drill crash** — `getBrokenBlocks` now returns an empty
   collection for null players ([original crash](https://pastebin.com/LSz9Hcx1))
3. **Ultimate Lappack recipe shows a missing item in JEI** — the recipe is only
   registered on the IC2 Classic profile
4. **GraviChestplate flight permission lost on login / dimension change** —
   `allowFlying` is re-synced on login, dimension change, and chest slot swap
   (merged from GraviFlyFix by ancap)
5. **GraviChestplate protection** — radiation protection while charged, and
   quantum-grade armor properties (merged from GraviFlyFix by ancap)
6. **GraviChestplate flight feel restored to 1.7.10** — the IC2 jetpack thrust
   path is disabled entirely; the chestplate now grants vanilla creative-style
   flight (`allowFlying`) while the engine is on and charge >= 10000 EU,
   draining 278 EU/t while flying, and revokes flight instantly when the engine
   is switched off or the battery runs low
7. **GraviChestplate armor absorption restored to exact 1.7.10 values** —
   the chestplate absorbs 44% of damage per hit (0.4 base × 1.1 ratio),
   the remaining 56% deals real damage (natural vanilla hurt feedback,
   rhythm and knockback), draining 2000 EU per absorbed damage point
   (the port had wrongly set 20000), capped at 25 × charge / 2000.
   Armor-bypassing damage also participates via handleUnblockableDamage
10. **Advanced Drill 3×3 ghost blocks** — digging soft blocks (sand/gravel/
    dirt) in Big Holes mode could desync client prediction from the server's
    broken-block set, leaving invisible collision boxes. The server now
    authoritatively re-sends the 3×3×3 block states to the miner right after
    the drill's break logic (the same mechanism vanilla uses for single-block
    digs), correcting any desync within the same tick. The drill's
    harvestBlock also had the same fetch-TileEntity-after-removal bug as the
    Vajra — now captured per-block before removal, so shulker-box-style
    contents are no longer swallowed in 3×3 mode
13. **Advanced Drill enchanting unlocked** — IC2's electric tool base hardcodes
    enchantability to 0 (no table options) and isBookEnchantable to false
    (anvil rejects books). Both are now overridden with iron-grade
    enchantability (14). Fortune and Silk Touch work fully; Efficiency has
    limited effect (the drill's base speed already exceeds it); Unbreaking is
    pointless (the durability bar displays charge)
11. **GraviTool third-party machine support** — the wrench/screwdriver modes
    only recognized IC2's own IWrenchable interface, and returned FAIL on
    everything else, which short-circuited the Forge interaction chain and
    even blocked the machines' own GUIs. A fallback now invokes the standard
    Forge `Block#rotateBlock` (50 EU per rotation, matching the tool's own
    ROTATE constant), and returns PASS when rotation isn't supported so the
    block's normal interaction proceeds
12. **Lappack inventory power supply restored** (1.7.10 behavior) — the port
    dropped the lappack's own charging loop entirely, so wearing it charged
    nothing. An onArmorTick loop now transfers energy from the worn lappack to
    electric items in the main inventory (hotbar included), capped by the
    pack's transfer limit per tick and only charging items of equal or lower
    tier

---

## 安装 / Installation

- 需先安装 **MixinBooter**（12.x）
- 将 `GraviSuitePatcher-2.1.0.jar` 放入 `mods`
- **如果 mods 目录里有独立的 `graviflyfix` jar，必须移除** —— 其功能已并入本模组，
  同时保留会因重复注入而崩溃

## 从源码构建 / Building from Source

环境：JDK 8（自带 Gradle 5.6.4 wrapper）。编译依赖需放入 `libs/`：
`!mixinbooter-12.6.jar`、`Gravitation Suite-3.1.1.jar`、`industrialcraft-2-2.8.222-ex112.jar`

```bash
gradlew.bat build            # 首次构建需联网下载 Forge 依赖
gradlew.bat build --offline  # 依赖缓存后推荐
```

产物：`build/libs/GraviSuitePatcher-2.1.0.jar`
