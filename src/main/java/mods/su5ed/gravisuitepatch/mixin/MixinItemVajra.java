package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemVajra;
import ic2.api.item.ElectricItem;
import ic2.core.item.tool.ItemElectricTool;
import ic2.core.util.StackUtil;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * 金刚杵（Vajra）精准采集修复 v2：废除移植版的手动精准掉落管线，全面回归
 * 原版 / Forge 标准破坏管线。
 *
 * 【背景】移植版 onBlockStartBreak 自行复刻了一套"临时加精准附魔 → 手动
 * removedByPlayer / harvestBlock / 掉经验 / 发方块包"的破坏流程。该复刻与
 * 原版 PlayerInteractionManager#tryHarvestBlock 存在多处时序/条件偏差
 * （TE 采集时机、canHarvest 传参、事件链顺序等），大量模组方块（头颅、
 * 潜影盒、TE 类机器等）因此掉落双份或丢失 NBT——逐方块打补丁治标不治本。
 *
 * 【方案】精准模式下不再手动生成掉落，而是在挖掘瞬间给金刚杵临时附上
 * 精准采集附魔（NBT 标记，与移植版原手法一致，所有查询路径可见），随后把
 * 挖掘权整体委托给 interactionManager#tryHarvestBlock —— 原版与所有模组
 * 都会认为玩家在用一把带标准精准附魔的合法工具挖掘，100% 走各自的精准
 * 掉落逻辑（BreakEvent 权限 → removedByPlayer → harvestBlock →
 * HarvestDropsEvent → NBT 保留），杜绝双份掉落。
 *
 * 【重入保护】tryHarvestBlock 内部（Forge 补丁）会再次回调本物品的
 * onBlockStartBreak——ThreadLocal 标记期间内层回调直接返回 false 放行
 * 原版管线，避免无限递归与二次处理。
 *
 * 【附带保留】
 *  - 不可破坏方块（硬度 < 0：基岩/末地门框/屏障/模组防爆）仍直接拒绝——
 *    标准管线本身不检查硬度，需在委托前拦截；
 *  - 耗电语义与移植版一致：门槛 canUse(3333 EU)，仅在实际破坏成功后扣除；
 *  - 移植版"挖掘后移除精准附魔"的清理逻辑保留，并升级为还原玩家原有
 *    精准等级（若有）。
 *
 * 方法名说明：onBlockStartBreak 为 Forge 新增方法，生产环境保留明文名。
 */
@Mixin(value = ItemVajra.class, remap = false)
public abstract class MixinItemVajra {

    /** 重入标记：本补丁发起的标准挖掘期间为 true（ThreadLocal 保证 FakePlayer 等场景线程安全） */
    @Unique
    private static final ThreadLocal<Boolean> gravifix$delegating = new ThreadLocal<Boolean>() {
        @Override
        protected Boolean initialValue() {
            return Boolean.FALSE;
        }
    };

    @Inject(method = "onBlockStartBreak", at = @At("HEAD"), cancellable = true)
    private void gravifix$silkStandardPipeline(ItemStack stack, BlockPos pos, EntityPlayer player,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (gravifix$delegating.get()) {
            // 内层回调：本补丁委托的标准挖掘，放行原版管线（精准附魔标记已在物品上）
            cir.setReturnValue(Boolean.FALSE);
            return;
        }

        // 与移植版一致的门槛：精准功能开启 + 精准模式 + 服务端 + 电量足够，
        // 任一不满足则回落移植版原逻辑（其内部会再走 super 默认行为）
        if (!ItemVajra.accurateEnabled
                || !StackUtil.getOrCreateNbtData(stack).getBoolean("accurate")
                || player.world.isRemote
                || !ElectricItem.manager.canUse(stack, ((ItemElectricTool) (Object) this).operationEnergyCost)) {
            return;
        }

        World world = player.world;
        if (!(player instanceof EntityPlayerMP)) {
            // 服务端非标准玩家实体（个别模组的 FakePlayer）：无 interactionManager 可委托，
            // 也不能回落移植版旧手动管线（正是双份掉落来源），直接拦截本次破坏
            cir.setReturnValue(Boolean.TRUE);
            return;
        }

        IBlockState state = world.getBlockState(pos);
        if (state.getBlockHardness(world, pos) < 0.0F) {
            // 不可破坏方块：标准管线不检查硬度，委托前拦截，防止精准强拆防爆方块
            cir.setReturnValue(Boolean.TRUE);
            return;
        }

        // 临时精准附魔（等级 10 与移植版一致，所有附魔查询路径均可见）
        int priorSilk = EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, stack);
        stack.addEnchantment(Enchantments.SILK_TOUCH, 10);

        gravifix$delegating.set(Boolean.TRUE);
        boolean harvested;
        try {
            // 完全交还原版标准挖掘管线（Forge 补丁会再次回调 onBlockStartBreak，由重入标记放行）
            harvested = ((EntityPlayerMP) player).interactionManager.tryHarvestBlock(pos);
        } finally {
            gravifix$delegating.set(Boolean.FALSE);
            // 清理临时附魔，还原玩家原有精准等级（若有）
            Map<Enchantment, Integer> enchants = EnchantmentHelper.getEnchantments(stack);
            if (priorSilk > 0) {
                enchants.put(Enchantments.SILK_TOUCH, priorSilk);
            } else {
                enchants.remove(Enchantments.SILK_TOUCH);
            }
            EnchantmentHelper.setEnchantments(enchants, stack);
        }

        if (harvested) {
            ElectricItem.manager.use(stack, ((ItemElectricTool) (Object) this).operationEnergyCost, player);
        }

        // 已由标准管线处理完毕：返回 true 中止外层（Forge 语义：true = 已处理，
        // 外层 tryHarvestBlock 立即返回，绝不重复挖掘/掉落）
        cir.setReturnValue(Boolean.TRUE);
    }
}
