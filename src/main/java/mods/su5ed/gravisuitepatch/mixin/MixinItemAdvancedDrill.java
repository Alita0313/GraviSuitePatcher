package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.Gravisuite;
import com.chocohead.gravisuite.items.ItemAdvancedDrill;
import com.chocohead.gravisuite.items.ItemGraviTool;
import ic2.api.item.ElectricItem;

import ic2.core.item.tool.ItemElectricTool;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.Vec3d;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
 *
 * 3. 大洞模式（3×3）服务端循环接管（v2.2.2）——同时修复幽灵方块与权限问题：
 *    移植版原循环在任一额外方块的 Forge BreakEvent 被领地/权限插件取消时
 *    直接 return false：剩余方块全部跳过（部分挖掘）、被拦截方块无回退包（幽灵），
 *    且外层 tryHarvestBlock 会把中心方块再走一遍原版管线——同一方块双重破坏事件，
 *    领地插件按违规次数惩罚的会误判双倍违规。接管后的行为：
 *    - 被拦截的方块：立即发 SPacketBlockChange 回退包消除幽灵，跳过并【继续】
 *      处理其余方块（领地边缘只挖领地外的，不再整轮报废）；
 *    - 每块破坏成功即权威发包；循环收尾再对 3×3×3 权威重发一轮方块状态，
 *      纠正一切客户端预测偏差（沙砾等软方块幽灵碰撞箱）；
 *    - 恒返回 true：外层管线立即中止，杜绝二次处理；
 *    - TileEntity 在移除前捕获（潜影盒等内容物不再被吞，v2.2.0 行为保留）；
 *    - 电量不足逐块中断并提示（移植版语义保留）；
 *    - 匠魂（Tinkers'）硬度规则：附加方块的玩家相对挖掘强度低于中心方块
 *      1/3 时跳过——秒破石头不会连带拆掉挨着的黑曜石/高硬度机器。
 *    注：本移植版 3×3 无客户端预测代码（服务端 !isRemote 门），额外方块的
 *    客户端移除完全由服务端发包驱动——"客户端预测 8 块"的前提在此不成立，
 *    幽灵方块全部源于上述服务端路径，均已闭合。
 * 4. 解锁附魔（IC2 基类两道锁）：getItemEnchantability 硬编码 0（附魔台无选项）、
 *    isBookEnchantable 硬编码 false（铁砧拒收附魔书）。覆写为铁级附魔能力 14。
 */
@Mixin(value = ItemAdvancedDrill.class, remap = false)
public abstract class MixinItemAdvancedDrill {

    @Shadow(remap = false)
    protected static boolean canBlockBeMined(World world, BlockPos pos, EntityPlayer player, boolean skipEffectivity) {
        throw new AssertionError();
    }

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

    /**
     * 大洞模式服务端循环接管：领地拦截回包续挖 + 逐块权威发包 + 收尾 3×3×3 兜底重发。
     */
    @Inject(method = "onBlockStartBreak", at = @At("HEAD"), cancellable = true)
    private void gravifix$bigHolesServer(ItemStack stack, BlockPos pos, EntityPlayer player,
                                         CallbackInfoReturnable<Boolean> cir) {
        if (readMode(stack) != ItemAdvancedDrill.DrillMode.BIG_HOLES || player.world.isRemote) {
            return; // 非大洞模式 / 客户端：走移植版原逻辑
        }
        if (!(player instanceof EntityPlayerMP)) {
            // 服务端非标准玩家（个别模组 FakePlayer）：移植版原循环对无连接玩家必然
            // ClassCastException，直接拦截本次破坏
            cir.setReturnValue(Boolean.TRUE);
            return;
        }

        World world = player.world;
        EntityPlayerMP playerMP = (EntityPlayerMP) player;
        double energyCost = ((ItemElectricTool) (Object) this).operationEnergyCost;

        // 内联复刻原版 Item#rayTrace（protected 无法直接调用；useLiquids=true 语义）
        Vec3d eye = player.getPositionEyes(1.0F);
        Vec3d look = player.getLook(1.0F);
        double reach = player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue();
        RayTraceResult ray = world.rayTraceBlocks(eye,
                eye.addVector(look.x * reach, look.y * reach, look.z * reach), true, false, false);

        Collection<BlockPos> blocks = ray != null
                ? ItemAdvancedDrill.getBrokenBlocks(player, ray)
                : new java.util.ArrayList<>();
        if (!blocks.contains(pos) && canBlockBeMined(world, pos, player, true)) {
            blocks.add(pos);
        }

        // 匠魂（Tinkers' Construct）ToolHelper.breakExtraBlock 的硬度规则基准：
        // 中心方块的玩家相对挖掘强度——附加方块比它难挖 3 倍以上则跳过
        // （秒破石头时挨着的黑曜石/机器不会被连带拆掉）
        float refStrength = world.getBlockState(pos).getPlayerRelativeBlockHardness(player, world, pos);

        boolean powerRanOut = false;
        for (BlockPos blockPos : blocks) {
            if (!ItemGraviTool.hasNecessaryPower(stack, energyCost, player)) {
                powerRanOut = true;
                break;
            }
            if (!world.isBlockLoaded(blockPos)) {
                continue;
            }
            IBlockState state = world.getBlockState(blockPos);
            Block block = state.getBlock();
            if (block.isAir(state, (IBlockAccess) world, blockPos)) {
                continue;
            }

            // 匠魂硬度规则：目标强度 × 3 仍低于中心强度则跳过
            // （strength=0 表示不可挖，同样被该式跳过；中心不可挖时不启用规则）
            if (refStrength > 0.0F
                    && state.getPlayerRelativeBlockHardness(player, world, blockPos) * 3.0F < refStrength) {
                continue;
            }

            int experience = ForgeHooks.onBlockBreakEvent(world,
                    playerMP.interactionManager.getGameType(), playerMP, blockPos);
            if (experience < 0) {
                // 领地/权限拦截：回退包消除幽灵，跳过该块继续其余方块
                // （移植版原版此处 return false：中断整轮 + 外层对中心方块二次处理）
                playerMP.connection.sendPacket(new SPacketBlockChange(world, blockPos));
                continue;
            }

            block.onBlockHarvested(world, blockPos, state, player);
            if (player.isCreative()) {
                if (block.removedByPlayer(state, world, blockPos, player, false)) {
                    block.onBlockDestroyedByPlayer(world, blockPos, state);
                }
            } else {
                TileEntity capturedTE = world.getTileEntity(blockPos); // 移除前捕获（保内容物）
                if (block.removedByPlayer(state, world, blockPos, player, true)) {
                    block.onBlockDestroyedByPlayer(world, blockPos, state);
                    block.harvestBlock(world, player, blockPos, state, capturedTE, stack);
                    if (experience > 0) {
                        block.dropXpOnBlockBreak(world, blockPos, experience);
                    }
                }
                stack.onBlockDestroyed(world, state, blockPos, player);
            }

            world.playEvent(2001, blockPos, Block.getStateId(state));
            playerMP.connection.sendPacket(new SPacketBlockChange(world, blockPos));
        }

        if (powerRanOut) {
            // 移植版原用 IC2.platform.messagePlayer（实测不做本地化，玩家看到裸键名）；
            // 改走移植版自家的 Gravisuite.messagePlayer —— 服务端 TextComponentTranslation，
            // 客户端按语言解析（与钻头模式切换消息同一条通道）
            Gravisuite.messagePlayer(player, "gravisuite.advancedDrill.ranOut", TextFormatting.RED);
        }

        // 收尾：3×3×3 权威重发，兜底纠正一切预测偏差
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    playerMP.connection.sendPacket(new SPacketBlockChange(world, pos.add(dx, dy, dz)));
                }
            }
        }

        cir.setReturnValue(Boolean.TRUE); // 已处理：外层管线立即中止，杜绝二次处理
    }

    @Unique
    private static ItemAdvancedDrill.DrillMode readMode(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        return nbt == null ? ItemAdvancedDrill.DrillMode.NORMAL : ItemAdvancedDrill.DrillMode.getFromID(nbt.getInteger("toolMode"));
    }
}
