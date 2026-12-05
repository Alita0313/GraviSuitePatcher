# Gravitation Suite Patcher: Reforged

Fixes several issues in Gravitation Suite (1.12.2), and merges the functionality
of GraviFlyFix 1.2 by ancap (flight fix + radiation protection for the GraviChestplate).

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
  引擎关闭或电量不足立即收回飞行。创造/旁观模式玩家不受干涉；
  引擎开启期间每 tick 清零摔落距离（1.7.10 原版行为，免疫摔落伤害），
  空中开启引擎时直接进入飞行状态（不闪坠）
- **悬停模式（v2.2.0）**：跳跃键 + IC2 模式切换键同按可切换悬停模式（NBT `hoverMode`，
  与 IC2 喷气背包操作、移植版 HUD 显示一致）。开启后引擎运转期间空中一旦下坠，
  立即自动拉起创造飞行——双击空格起飞、悬停不坠崖
- **附带修复（v2.2.0）**：移植版引擎开关去抖计时器（NBT `toggleTimer`）在引擎开启期间
  原本由 IC2 `JetpackLogic` 递减，被门控关闭后无人递减而冻结，导致 F 键把引擎打开后
  再也关不掉；现由本补丁在引擎开启期间接管递减

### 7. 重力胸甲护甲数值（v2.2.0 调整）
- 移植版自身的护甲数值保持原样（吸收比 1.1、每点伤害 20000 EU、IC2 电动护甲管线），
  本补丁不再对护甲属性/吸收做任何修改；有电时保留 IC2 防化服式辐射防护（见第 5 条）

### 8. 金刚杵精准采集修复（v2.2.0 改版：回归标准破坏管线）
- **现象**：精准模式破坏大量模组方块（头颅、潜影盒、TE 类机器等）掉落双份
  或丢失 NBT；此前逐方块打补丁治标不治本
- **原因**：移植版 onBlockStartBreak 手动复刻了一套"临时精准附魔 → 手动
  移除方块/掉落/发包"流程，与原版 `PlayerInteractionManager#tryHarvestBlock`
  存在时序与条件偏差（TileEntity 采集时机、canHarvest 传参、事件链顺序等），
  模组方块在偏差管线中重复结算掉落
- **修复**：废除手动精准掉落管线——精准模式下挖掘瞬间给金刚杵临时附上
  精准采集附魔（NBT 标记，所有附魔查询路径可见，挖掘完毕还原），
  挖掘权整体委托给 `tryHarvestBlock` 标准管线；原版与所有模组均按
  "带标准精准附魔的合法工具"处理，完整走 BreakEvent 权限 →
  harvestBlock → HarvestDropsEvent → NBT 保留链，杜绝双份掉落
- **重入保护**：tryHarvestBlock 内部会再次回调 onBlockStartBreak，
  以 ThreadLocal 标记放行内层回调，避免递归与二次处理
- **保留行为**：不可破坏方块（硬度 < 0，含基岩/末地门框/屏障/模组防爆方块）
  仍在委托前直接拒绝（标准管线自身不检查硬度）；耗电语义不变
  （门槛 canUse 3333 EU、破坏成功才扣电）；3333 EU/次与音效/方块同步包
  均由标准管线天然提供

### 9. 高级钻头 3×3 模式幽灵方块修复（本补丁新增）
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

### 10. 电动装备附魔解锁（本补丁新增，v2.2.0 扩展）
- **现象**：高级钻头、高级链锯、高级纳米胸甲、重力胸甲无法附魔——附魔台不出选项，
  铁砧也拒收附魔书
- **原因**：IC2 电动工具基类 ItemElectricTool 与电动护甲基类 ItemArmorElectric
  两道锁：getItemEnchantability 硬编码 0、isBookEnchantable 硬编码 false
- **修复**：
  - 高级钻头 / 高级链锯（工具）：两道锁全开，附魔能力铁级（14）——附魔台 +
    铁砧附魔书均可。时运/精准采集/锋利完整生效；效率增益有限（工具自身速度
    已超过效率 V 等效值）；耐久附魔无意义（耐久条是电量显示）
  - 高级纳米胸甲 / 重力胸甲（护甲）：**只开铁砧附魔书**，附魔台保持不可用
    （getItemEnchantability 沿用 0，与 1.7.10 原版一致——附魔台槽位虽可放入
    任何物品，0 附魔能力不会出任何选项）。保护/耐久等护甲附魔经附魔书生效

### 11. 重力工具第三方机械兼容修复（本补丁新增）
- **现象一**：扳手/螺丝刀模式对通用机械、热力膨胀、末域接口等遵循 Forge 通用
  旋转标准（Block#rotateBlock）的第三方机器完全无效
- **现象二**：扳手/螺丝刀模式右键第三方机器时连机器自身的 GUI 都无法打开
  （"右键无响应"）
- **原因**：移植版只识别 IC2 自家的 IWrenchable 接口；且非 IC2 方块时返回
  FAIL，在 Forge 交互链中短路，挡掉了后续一切交互
- **修复**：IC2 判定之后兜底调用 Forge 通用 rotateBlock（成功耗电 50 EU，
  与工具自身 ROTATE 常量一致）；无法旋转时返回 PASS 放行方块自身交互

### 12. 兰波顿背包能量供给还原 1.7.10（v2.2.0 新增）
- **现象**：1.7.10 的兰波顿背包放在背包里即可持续给穿戴中的胸甲（如飞行掉电的
  重力胸甲）补电；1.12.2 移植版把该逻辑整个丢弃，类成了空壳
- **1.7.10 原版逻辑**（反编译核实）：能量供给开关存 NBT `toolMode`，手持背包
  按住 IC2 模式切换键右键切换，tooltip 显示状态；服务端每 tick 遍历主物品栏，
  唯一充电对象是穿戴中的胸甲（IElectricItem），每次最多 transferLimit EU
  （高级 30000 / 终极 100000，电量不足按剩余），充电电源等级硬编码 4
  （保证 4 级重力胸甲受充）
- **还原**：以 Forge 事件实现（PlayerTick 充电 / RightClickItem 切换 /
  ItemTooltip 状态行），无需 mixin；开关缺省为**关**（与 1.7.10 原版一致）；
  穿戴时给手上工具供电是 IC2 原生机制，移植版已保留，不受影响

### 13. 高级钻头 / 高级链锯 / 金刚杵 / 重力工具 手持模型修复（v2.2.1 新增）
- **现象**：第三人称视角下工具像普通物品一样扁平地捏在手里（平面物品效果），
  而 IC2 钻头是倾斜的手持工具效果
- **原因**：移植版这些工具的模型 JSON 父级为 `ic2:item/default`
  （→ `minecraft:item/generated` 平面模板）；IC2 自家工具用的是
  `ic2:item/tool/default`（→ `minecraft:item/handheld` 手持模板）
- **修复**：模型烘焙完成后（ModelBakeEvent）以 BakedModelWrapper 包装各工具
  的烘焙模型——保留原贴图与几何，仅把各视角（第一/三人称、GUI、地面、
  固定框架）的变换矩阵替换为原版铁剑（纯 `minecraft:item/handheld`，
  与 IC2 工具模板同源同参数）的矩阵。覆盖：高级钻头、高级链锯、金刚杵、
  重力工具四模式（扳手/螺丝刀/锄头/取树液器）。纯客户端逻辑，服务端不加载该类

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
5. **GraviChestplate protection** — radiation protection while charged
   (merged from GraviFlyFix by ancap)
6. **GraviChestplate flight feel restored to 1.7.10** — the IC2 jetpack thrust
   path is disabled entirely; the chestplate now grants vanilla creative-style
   flight (`allowFlying`) while the engine is on and charge >= 10000 EU,
   draining 278 EU/t while flying, and revokes flight instantly when the engine
   is switched off or the battery runs low. Fall distance is zeroed while the
   engine runs (1.7.10 behavior), and enabling the engine mid-air enters
   flight directly. **Hover mode (v2.2.0)**: toggle with Jump + IC2 mode-switch
   key; while falling, creative flight engages automatically — double-tap
   space to fly, never drop. Also fixes the port's engine-toggle debounce
   timer freezing (the F key could switch the engine on but never off)
7. **GraviChestplate armor values left stock (v2.2.0)** — the port's own armor
   numbers are kept untouched; only the charged radiation protection remains
8. **Vajra Silk Touch reworked onto the standard break pipeline (v2.2.0)** —
    the port's hand-rolled silk harvest deviated from vanilla
    `PlayerInteractionManager#tryHarvestBlock` (TileEntity capture timing,
    canHarvest argument, event ordering), making many modded blocks drop
    double or lose NBT. The manual pipeline is now abolished: in silk mode a
    temporary Silk Touch enchantment is placed on the Vajra for the duration
    of the dig and the whole break is delegated to `tryHarvestBlock`, so
    vanilla and every mod treat it as a legal silk-enchanted tool — full
    BreakEvent permission → harvestBlock → HarvestDropsEvent → NBT retention
    chain, no more double drops. Re-entrancy is guarded with a ThreadLocal
    flag; unbreakable blocks (hardness < 0) are still rejected up front, and
    the energy semantics (canUse gate 3333 EU, charged only on success) are
    unchanged
9. **Advanced Drill 3×3 ghost blocks** — digging soft blocks (sand/gravel/
    dirt) in Big Holes mode could desync client prediction from the server's
    broken-block set, leaving invisible collision boxes. The server now
    authoritatively re-sends the 3×3×3 block states to the miner right after
    the drill's break logic (the same mechanism vanilla uses for single-block
    digs), correcting any desync within the same tick. The drill's
    harvestBlock also had the same fetch-TileEntity-after-removal bug as the
    Vajra — now captured per-block before removal, so shulker-box-style
    contents are no longer swallowed in 3×3 mode
10. **Electric gear enchanting unlocked** — IC2's electric tool and electric
    armor base classes hardcode enchantability to 0 (no table options) and
    isBookEnchantable to false (anvil rejects books). The Advanced Drill and
    Advanced Chainsaw get both locks opened with iron-grade enchantability
    (14) — table and anvil books both work; Fortune, Silk Touch and Sharpness
    apply fully, Efficiency has limited effect (the tools' base speed already
    exceeds it), Unbreaking is pointless (the durability bar displays
    charge). The Advanced Nano Chestplate and GraviChestplate only unlock
    anvil enchanting books; the enchanting table stays unusable for them
    (enchantability remains 0, exactly as in 1.7.10) — Protection and friends
    apply via books
11. **GraviTool third-party machine support** — the wrench/screwdriver modes
    only recognized IC2's own IWrenchable interface, and returned FAIL on
    everything else, which short-circuited the Forge interaction chain and
    even blocked the machines' own GUIs. A fallback now invokes the standard
    Forge `Block#rotateBlock` (50 EU per rotation, matching the tool's own
    ROTATE constant), and returns PASS when rotation isn't supported so the
    block's normal interaction proceeds
12. **Lappack power supply restored** (1.7.10 behavior) — the port dropped the
    lappack's in-inventory charging loop entirely. A lappack anywhere in the
    main inventory now recharges the worn chest armor every tick (capped by
    the pack's transfer limit, 30000 EU/t advanced / 100000 EU/t ultimate,
    charger tier hardcoded to 4 so the tier-4 GraviChestplate accepts it).
    Toggle with the IC2 mode-switch key + right-click while holding the pack;
    tooltip shows the state. The switch defaults to OFF, matching 1.7.10.
    Tool power while wearing the pack is IC2-native and untouched
13. **Held-model fix for the tools (v2.2.1)** — the
    port's tool model JSONs parent to `ic2:item/default` (→ vanilla flat
    `item/generated`), so the tools sit flat in the hand in third person
    instead of the tilted handheld look of IC2's own tools. After baking
    (ModelBakeEvent) the tools' baked models are wrapped: original
    textures and geometry are kept, but every perspective's transform matrix
    is replaced with the vanilla iron sword's (pure `minecraft:item/handheld`,
    same parameters IC2's tool template uses). Covers the Advanced Drill,
    Advanced Chainsaw, Vajra and all four GraviTool modes (wrench /
    screwdriver / hoe / treetap). Client-only class, never loaded
    on the server

---

## 安装 / Installation

- 需先安装 **MixinBooter**（12.x）
- 将 `GraviSuitePatcher-2.2.1.jar` 放入 `mods`
- **如果 mods 目录里有独立的 `graviflyfix` jar，必须移除** —— 其功能已并入本模组，
  同时保留会因重复注入而崩溃

## 从源码构建 / Building from Source

环境：JDK 8（自带 Gradle 5.6.4 wrapper，发行包走腾讯镜像）。编译依赖已随仓库
提供在 `libs/`（`!mixinbooter-12.6.jar`、`Gravitation Suite-3.1.1.jar`、
`industrialcraft-2-2.8.222-ex112.jar`），克隆即建：

```bash
gradlew.bat build            # 首次构建需联网下载 Forge 依赖
gradlew.bat build --offline  # 依赖缓存后推荐
```

产物：`build/libs/GraviSuitePatcher-2.2.1.jar`
