# Gravitation Suite Patcher: Reforged

Fixes several issues in Gravitation Suite (1.12.2), and merges the functionality
of GraviFlyFix 1.2 by ancap (flight fix + radiation protection for the GraviChestplate).

**Requires: MixinBooter (no hard version requirement; built against 11.8) + Gravitation Suite 3.1.1+ + IndustrialCraft 2**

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

### 5. 重力胸甲单件防辐射（合并自 GraviFlyFix 1.2，作者 ancap；v2.2.4 改版）
- **现象**：穿着有电重力胸甲仍会遭受辐射（背包铀物品/铀棒/核爆污染区等），
  v2.2.3 及之前实际上完全没有防护效果
- **原因**：IC2 2.8.222 的 `hasCompleteHazmat` 逐槽迭代要求**每个**护甲槽都是
  `IHazmatLike` 且 `addsProtection`（空槽位直接否决）——单穿胸甲在脚槽即返回
  false；旧补丁只给胸甲实现 `addsProtection` 并重定向 `ItemHandlers$4` 一处
  调用点，未覆盖铀棒/核爆/特斯拉等其他辐射施加路径
- **修复（v2.2.4）**：在 `ItemArmorHazmat#hasCompleteHazmat` 返回值处拦截——
  原判定为 false 且玩家穿着有电重力胸甲时返回 true。该方法为 IC2 全部辐射
  施加点（背包放射性物品 / 铀棒 / 核爆辐射 / 特斯拉）的公共咽喉，一处拦截
  全覆盖，且不再依赖匿名类序号（`ItemHandlers$4`）这类跨版本脆弱目标

### 6. 重力胸甲飞行手感还原 1.7.10（本补丁新增）
- **现象**：1.7.10 开引擎后是纯粹的创造模式无惯性飞行；1.12.2 移植版变成 IC2 喷气背包
  推进模式，有明显升降惯性，必须额外开悬停模式才能滞空
- **修复**：关闭 IC2 喷气推进路径（`JetpackLogic` 门控恒 false，无推进/惯性/音效/粒子），
  改由创造飞行管理器接管——引擎开启且电量 ≥ 10000 EU 时赋予 `allowFlying`
  （双击空格起飞、纯创造手感），实际飞行耗电 278 EU/t（满电约 3 小时）；
  引擎关闭或电量不足立即收回飞行。创造/旁观模式玩家（v2.2.3）：引擎开关、
  悬停开关与悬停拉起照常生效（含计时器递减修复），但不干预其自带飞行
  能力、不扣电；引擎开启期间每 tick 清零摔落距离（1.7.10 原版行为，
  免疫摔落伤害），空中开启引擎时直接进入飞行状态（不闪坠）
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

### 9. 高级钻头 3×3 模式幽灵方块 + 权限修复（本补丁新增，v2.2.2 改版）
- **现象一（幽灵方块）**：大洞模式挖沙子/沙砾/泥土等软方块时，客户端显示方块
  已破坏但服务端状态未对齐，产生隐形碰撞箱卡住玩家，需重进或右键空气才恢复
- **现象二（权限问题）**：领地边缘挖掘时，周围方块跨入领地被插件
  （Residence/WorldGuard 等）拦截——整轮挖掘中途报废（只挖了一部分）、
  被拦截方块客户端显示消失（无回退包）、且中心方块被外层管线二次处理
  （同一方块双重 BreakEvent，按违规次数惩罚的插件会误判双倍违规）
- **原因**：移植版服务端 3×3 循环在任一方块的 Forge BreakEvent 被取消时
  直接 `return false`——中断剩余方块、被拦截方块不发回退包，且外层
  tryHarvestBlock 视"未处理"而对中心方块再走一遍原版管线
- **修复（v2.2.2 服务端循环接管）**：
  - 被拦截方块立即发 SPacketBlockChange 回退包消除幽灵，跳过该块并**继续**
    处理其余方块（领地边缘只挖领地外的，不再整轮报废）
  - 每块破坏成功即权威发包；循环收尾再对 3×3×3 权威重发一轮方块状态，
    兜底纠正一切客户端预测偏差（沙砾等软方块幽灵碰撞箱）
  - 恒返回 true：外层管线立即中止，杜绝中心方块二次处理与双重破坏事件
  - **匠魂硬度规则**：附加方块的玩家相对挖掘强度（按工具效率折算，非裸硬度）
    低于中心方块 1/3 时跳过——秒破石头不会连带拆掉挨着的黑曜石/高硬度机器
  - TileEntity 在移除前捕获（潜影盒等内容物不再被吞）；电量不足逐块中断
    并提示（v2.2.6：缺电提示改经 Gravisuite.messagePlayer 正确本地化——
    移植版原走 IC2.platform.messagePlayer，玩家看到的是裸键名
    `gravisuite.advancedDrill.ranOut`）；FakePlayer 等非标准玩家的崩溃路径一并拦截
- 注：本移植版 3×3 无客户端预测代码（服务端 !isRemote 门），额外方块的
  客户端移除完全由服务端发包驱动，幽灵方块全部源于上述服务端路径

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
- **v2.2.3 服务端崩溃修复**：ItemTooltipEvent 虽在 Forge 通用包，但其构造器
  签名引用客户端专属类 ITooltipFlag——tooltip 处理器已拆分为客户端限定类
  LappackTooltipHandler（仅客户端注册），专用服务端不再因加载该事件类崩溃

### 13. 高级钻头 / 高级链锯 / 金刚杵 / 重力工具 手持模型修复（v2.2.2 新增）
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
5. **GraviChestplate standalone radiation protection (v2.2.4 rework)** —
   IC2 2.8.222's `hasCompleteHazmat` iterates every armor slot and rejects
   on the first empty/non-hazmat one, so a lone chestplate can never pass
   (and the fullyProtects early-out is unreachable at the chest slot with
   empty feet); the old patch also only redirected one call site
   (`ItemHandlers$4`). Now `ItemArmorHazmat#hasCompleteHazmat`'s return
   value is intercepted: false + a charged GraviChestplate worn → true.
   That method is the common choke point of all IC2 radiation appliers
   (radioactive items in inventory, uranium rods, nuclear explosion
   fallout, tesla), so one hook covers everything, without depending on
   fragile anonymous-class numbering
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
9. **Advanced Drill 3×3 ghost blocks + claim protection (v2.2.2 rework)** —
    the port's server-side 3×3 loop bails out with `return false` the moment
    any block's BreakEvent gets canceled by a claim/protection plugin
    (Residence, WorldGuard...): the remaining blocks are skipped, the denied
    block gets no revert packet (ghost air), and the outer tryHarvestBlock
    re-processes the center block through the vanilla pipeline — a second
    BreakEvent for the same dig that violation-counting plugins read as double
    violations. The loop is now taken over: denied blocks get an immediate
    SPacketBlockChange revert and the loop CONTINUES with the rest (only the
    in-claim blocks stay); every broken block is confirmed with an
    authoritative packet plus a final 3×3×3 blanket re-send that corrects any
    soft-block (sand/gravel) prediction desync within the same tick; the
    method always returns true so the outer pipeline never double-processes.
    The Tinkers' Construct hardness rule is applied: an extra block whose
    player-relative dig strength (tool-effectiveness-adjusted, not raw
    hardness) is below 1/3 of the center block's is skipped — insta-mining
    stone no longer rips adjacent obsidian or hard machines. TileEntities
    are captured before removal per block (shulker-box contents
    no longer swallowed), the power-ran-out abort with message is preserved
    (v2.2.6: the message now goes through Gravisuite.messagePlayer so it
    actually localizes — the port sent it via IC2.platform.messagePlayer and
    players saw the raw key `gravisuite.advancedDrill.ranOut`),
    and the crash path for non-standard players (FakePlayer) is guarded. Note
    this port has no client-side 3×3 prediction (server-gated), so all ghost
    sources were the server paths above — now closed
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
13. **Held-model fix for the tools (v2.2.2)** — the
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

- 需先安装 **MixinBooter**（建议 11.8 及以上；模组本身未强制版本）
- 将 `GraviSuitePatcher-2.2.6.jar` 放入 `mods`
- **如果 mods 目录里有独立的 `graviflyfix` jar，必须移除** —— 其功能已并入本模组，
  同时保留会因重复注入而崩溃

## 从源码构建 / Building from Source

环境：JDK 8（自带 Gradle 5.6.4 wrapper，发行包走腾讯镜像）。编译依赖已随仓库
提供在 `libs/`（`!mixinbooter-11.8.jar`、`Gravitation Suite-3.1.1.jar`、
`industrialcraft-2-2.8.222-ex112.jar`），克隆即建：

```bash
gradlew.bat build            # 首次构建需联网下载 Forge 依赖
gradlew.bat build --offline  # 依赖缓存后推荐
```

产物：`build/libs/GraviSuitePatcher-2.2.6.jar`
