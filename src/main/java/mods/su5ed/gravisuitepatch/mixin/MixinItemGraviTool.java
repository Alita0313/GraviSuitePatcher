package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemGraviTool;
import ic2.api.item.ElectricItem;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 重力工具第三方机械兼容修复。
 *
 * 1.12.2 移植版的扳手/螺丝刀模式只识别 IC2 自家的 IWrenchable 接口，
 * 对通用机械/热力膨胀/末影接口等遵循 Forge 通用标准（Block#rotateBlock）的
 * 机器完全无效；且非 IC2 方块时返回 FAIL 会在 Forge 交互链中短路，
 * 连机器自身的 GUI 都被挡掉（"右键无响应"的真正原因）。
 *
 * 修复：在 onItemUseFirst 返回后兜底——
 *  - IC2 原生已处理（SUCCESS）则不动；
 *  - 扳手/螺丝刀模式下尝试 Forge 通用 rotateBlock，成功则耗电 50 EU（与
 *    工具自身 ROTATE 常量一致）并挥手；
 *  - 无法旋转时返回 PASS 放行方块自身交互（恢复机器 GUI 等正常响应）。
 */
@Mixin(value = ItemGraviTool.class, remap = false)
public abstract class MixinItemGraviTool {

    /** 与 ItemGraviTool.ROTATE 常量一致（50 EU） */
    private static final double ROTATE_ENERGY_COST = 50.0D;

    @Inject(method = "onItemUseFirst", at = @At("RETURN"), cancellable = true)
    private void gravifix$thirdPartyRotate(EntityPlayer player, World world, BlockPos pos, EnumFacing side,
                                           float hitX, float hitY, float hitZ, EnumHand hand,
                                           CallbackInfoReturnable<EnumActionResult> cir) {
        if (cir.getReturnValue() == EnumActionResult.SUCCESS) {
            return; // IC2 原生 IWrenchable 路径已处理
        }

        ItemStack stack = player.getHeldItem(hand);
        ItemGraviTool.GraviToolMode mode = ItemGraviTool.readToolMode(stack);
        if (mode != ItemGraviTool.GraviToolMode.WRENCH && mode != ItemGraviTool.GraviToolMode.SCREWDRIVER) {
            return;
        }

        if (world.isRemote) {
            // 客户端同步放行 FAIL → PASS，保证交互链预测一致
            if (cir.getReturnValue() == EnumActionResult.FAIL) {
                cir.setReturnValue(EnumActionResult.PASS);
            }
            return;
        }

        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block.isAir(state, (IBlockAccess) world, pos)) {
            cir.setReturnValue(EnumActionResult.PASS);
            return;
        }

        if (ElectricItem.manager.canUse(stack, ROTATE_ENERGY_COST) && block.rotateBlock(world, pos, side)) {
            ElectricItem.manager.use(stack, ROTATE_ENERGY_COST, player);
            player.swingArm(hand);
            cir.setReturnValue(EnumActionResult.SUCCESS);
        } else {
            // 无法旋转：放行方块自身交互，修复第三方机器右键无响应
            cir.setReturnValue(EnumActionResult.PASS);
        }
    }
}
