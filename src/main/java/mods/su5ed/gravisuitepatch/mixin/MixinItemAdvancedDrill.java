package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemAdvancedDrill;
import ic2.api.item.ElectricItem;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.HashSet;

/**
 * 高级钻头修复。
 *
 * 1. 补齐 IC2 ItemDrill 声明而 GraviSuite 未覆写的三个方法（矿机内调用即崩），
 *    并按钻头模式返回正确数值（原版硬编码基础钻头行为）。
 *    方法按原名合并（不加 @Unique / 前缀），矿机经 IMiningDrill 接口的调用才能解析到。
 * 2. getBrokenBlocks 是静态方法（含重载，注入须带完整描述符），
 *    头部补 null 射线判断返回空集合（原 ASM 补丁逐字节等价）。
 * 3. 幽灵方块修复：BIG_HOLES（3×3）模式破坏后，服务端向挖掘者强制重发
 *    目标周围 3×3×3 的方块状态包（SPacketBlockChange，与原版单块挖掘的
 *    权威同步同款做法）。挖掘沙子/沙砾/泥土等软方块时客户端预测与服务端
 *    3×3 破坏集合一旦出现偏差，当 tick 即被纠正，杜绝"隐形碰撞箱"；
 *    同时覆盖原版逻辑中 BreakEvent 被取消时 return false 中断循环
 *    漏发后续同步包的路径。
 * 4. TileEntity 时序修复（与金刚杵同款 bug）：harvestBlock 在方块移除后才
 *    获取 TE，必然为 null —— 移除前逐块捕获，重定向获取调用返回捕获值。
 */
@Mixin(value = ItemAdvancedDrill.class, remap = false)
public abstract class MixinItemAdvancedDrill {

    @Unique
    private TileEntity gravifix$capturedTE;

    public int energyUse(ItemStack stack, World world, BlockPos pos, IBlockState state) {
        ItemAdvancedDrill.DrillMode mode = ItemAdvancedDrill.readDrillMode(stack);

        // 注意：mixin 方法内不用 switch(enum) —— 其生成的 $SwitchMap 合成类位于
        // mixin 包内，会被 mixin 命名空间规则拒绝加载（运行期 NoClassDefFoundError）。
        if (mode == ItemAdvancedDrill.DrillMode.LOW_POWER) {
            return 20;
        }
        if (mode == ItemAdvancedDrill.DrillMode.FINE) {
            return 6;
        }
        return 40; // NORMAL / BIG_HOLES
    }

    public int breakTime(ItemStack stack, World world, BlockPos pos, IBlockState state) {
        ItemAdvancedDrill.DrillMode mode = ItemAdvancedDrill.readDrillMode(stack);

        if (mode == ItemAdvancedDrill.DrillMode.BIG_HOLES || mode == ItemAdvancedDrill.DrillMode.LOW_POWER) {
            return 50;
        }
        if (mode == ItemAdvancedDrill.DrillMode.FINE) {
            return 160;
        }
        return 15; // NORMAL
    }

    public boolean breakBlock(ItemStack stack, World world, BlockPos pos, IBlockState state) {
        ItemAdvancedDrill.DrillMode mode = ItemAdvancedDrill.readDrillMode(stack);

        return ElectricItem.manager.use(stack, mode.energyCost, null);
    }

    /**
     * 解锁附魔（IC2 基类两道锁）：getItemEnchantability 硬编码 0（附魔台无选项）、
     * isBookEnchantable 硬编码 false（铁砧拒收附魔书）。覆写为铁级附魔能力 14。
     * 注意 getItemEnchantability 是原版方法，运行时为 SRG 名 func_77619_b
     * （明文名合并不构成覆写）；isBookEnchantable 为 Forge 新增方法，保留明文名。
     */
    public int func_77619_b() {
        return 14;
    }

    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return true;
    }

    @Inject(method = "getBrokenBlocks(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/RayTraceResult;)Ljava/util/Collection;",
            at = @At("HEAD"), cancellable = true)
    private static void gravifix$onGetBrokenBlocks(EntityPlayer player, RayTraceResult raytrace,
                                                   CallbackInfoReturnable<Collection<?>> cir) {
        if (player == null) {
            cir.setReturnValue(new HashSet<>());
        }
    }

    /** 每块移除前捕获其 TileEntity（重定向 removedByPlayer 调用，3×3 循环内逐块生效） */
    @Redirect(method = "onBlockStartBreak", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/Block;removedByPlayer(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;Z)Z"))
    private boolean gravifix$captureBeforeRemove(Block block, IBlockState state, World world, BlockPos pos,
                                                 EntityPlayer player, boolean willHarvest) {
        this.gravifix$capturedTE = world.getTileEntity(pos);
        return block.removedByPlayer(state, world, pos, player, willHarvest);
    }

    /** harvestBlock 处的 getTileEntity（移除后必为 null）换成移除前的捕获值 */
    @Redirect(method = "onBlockStartBreak", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;func_175625_s(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/tileentity/TileEntity;"))
    private TileEntity gravifix$useCapturedTE(World world, BlockPos pos) {
        TileEntity captured = this.gravifix$capturedTE;
        this.gravifix$capturedTE = null;
        return captured != null ? captured : world.getTileEntity(pos);
    }

    /** 幽灵方块修复：BIG_HOLES 破坏后权威重发 3×3×3 方块状态，纠正一切客户端预测偏差 */
    @Inject(method = "onBlockStartBreak", at = @At("RETURN"))
    private void gravifix$resyncArea(ItemStack stack, BlockPos pos, EntityPlayer player,
                                     CallbackInfoReturnable<Boolean> cir) {
        World world = player.world;
        if (readMode(stack) == ItemAdvancedDrill.DrillMode.BIG_HOLES
                && !world.isRemote && player instanceof EntityPlayerMP) {
            EntityPlayerMP playerMP = (EntityPlayerMP) player;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        playerMP.connection.sendPacket(new SPacketBlockChange(world, pos.add(dx, dy, dz)));
                    }
                }
            }
        }
    }

    @Unique
    private static ItemAdvancedDrill.DrillMode readMode(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        return nbt == null ? ItemAdvancedDrill.DrillMode.NORMAL : ItemAdvancedDrill.DrillMode.getFromID(nbt.getInteger("toolMode"));
    }
}
