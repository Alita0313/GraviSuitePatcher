package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemVajra;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 金刚杵（Vajra）精准采集修复。
 *
 * 1.7.10 时代精准采集依赖的方块数据在 1.12.2 移植版中被错误处理，两处真 bug：
 *
 * 1. TileEntity 采集时序错误（吞内容物根源）：
 *    原版代码在 removedByPlayer（移除方块并销毁其 TileEntity）之后才调用
 *    world.getTileEntity(pos) 传给 harvestBlock —— 此时必然为 null。
 *    潜影盒等依赖 TE 数据组装掉落的方块会精准采集出"空盒"，内容物被吞。
 *    原版 Minecraft 的标准流程是在移除前捕获 TE。修复：HEAD 处捕获，
 *    重定向 harvestBlock 处的 getTileEntity 调用返回捕获值。
 *
 * 2. 不可破坏方块强拆：
 *    金刚杵的 canHarvestBlock 覆写只排除了基岩，末地门框、屏障、
 *    模组防爆方块（硬度 < 0）在精准模式下仍会被拆除。
 *    修复：精准模式下硬度 < 0 直接拒绝（吞掉本次破坏，不回落原版管线）。
 *
 * 目标方法名说明：onBlockStartBreak 是 Forge 新增方法，生产环境保留明文名
 * （已从生产 jar 字节码核实）；getTileEntity 为 SRG 名 func_175625_s。
 */
@Mixin(value = ItemVajra.class, remap = false)
public abstract class MixinItemVajra {

    @Unique
    private TileEntity gravifix$capturedTE;

    @Inject(method = "onBlockStartBreak", at = @At("HEAD"), cancellable = true)
    private void gravifix$captureAndGuard(ItemStack stack, BlockPos pos, EntityPlayer player,
                                          CallbackInfoReturnable<Boolean> cir) {
        if (stack.getTagCompound() == null || !stack.getTagCompound().getBoolean("accurate")) {
            return; // 未开启精准采集模式，不干预
        }

        World world = player.world;
        IBlockState state = world.getBlockState(pos);

        if (state.getBlockHardness(world, pos) < 0.0F) {
            // 不可破坏方块（基岩/末地门框/屏障/模组防爆方块）：拒绝并拦截，
            // 返回 true 防止回落原版管线后被宽松的 canHarvestBlock 覆写拆掉
            cir.setReturnValue(Boolean.TRUE);
            return;
        }

        // 按原版时序在方块移除前捕获 TileEntity
        this.gravifix$capturedTE = world.getTileEntity(pos);
    }

    @Redirect(method = "onBlockStartBreak", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;func_175625_s(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/tileentity/TileEntity;"))
    private TileEntity gravifix$useCapturedTE(World world, BlockPos pos) {
        TileEntity captured = this.gravifix$capturedTE;
        this.gravifix$capturedTE = null;
        return captured != null ? captured : world.getTileEntity(pos);
    }
}
