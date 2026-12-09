package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemAdvancedElectricJetpack;
import com.chocohead.gravisuite.items.ItemGraviChestplate;
import ic2.api.item.ElectricItem;
import ic2.api.item.IHazmatLike;
import ic2.core.IC2;
import ic2.core.util.StackUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 重力胸甲增强。
 *
 * 一、创造飞行还原（本补丁新增）：1.7.10 的重力胸甲开引擎后是纯创造模式无惯性飞行，
 * 1.12.2 移植版变成了 IC2 喷气背包推进（有惯性、需悬停模式）。还原方式：
 *  - isJetpackActive 恒 false：IC2 JetpackLogic.onArmorTick（由 JetpackHandler 每玩家 tick
 *    调度）的第一道门就是它，返回 false 即完全跳过推进物理/音效/粒子（引擎开关 NBT
 *    isFlyActive 走独立路径不受影响）；
 *  - onArmorTick 头部接管：引擎开且电量 >= 10000（原版激活阈值）时 allowFlying = true
 *    （双击空格起飞，创造飞行手感），实际飞行中按 278 EU/t 扣电；
 *    引擎关 / 电量不足立即收回飞行；引擎开启期间每 tick 清零 fallDistance（1.7.10 原版
 *    行为，免疫摔落伤害）。创造/旁观玩家：引擎开关、悬停开关与悬停拉起均照常
 *    生效（含计时器递减修复），但其自带飞行能力不被授予/回收、不扣电。
 *
 * 二、悬停模式（1.7.10 悬浮模式还原，v2.2.0）：跳跃键 + IC2 模式切换键同按切换
 *  （NBT hoverMode，与 IC2 喷气背包 / 移植版 HUD 的开关惯例一致）。开启后引擎运转期间
 *  一旦下坠立即自动拉起创造飞行（isFlying = true），配合双击空格起飞实现"绝不往下坠"。
 *
 * 三、toggleTimer 接管（v2.2.0 修复）：移植版引擎开关去抖计时器（NBT toggleTimer）只在
 *  引擎关闭时由其自身递减，引擎开启期间的递减原本由 IC2 JetpackLogic 门内代码负责——
 *  isJetpackActive 被本补丁恒置 false 后无人递减，计时器冻结在 10，F 键将引擎打开后
 *  再也关不掉。此处补上引擎开启期间的递减，两项合并等价于 IC2 原版的无条件递减。
 *
 * 四、（合并自 GraviFlyFix 1.2，作者 ancap）实现 IC2 IHazmatLike 有电防化防护。
 *
 * 五、附魔解锁（1.7.10 行为，v2.2.0）：仅铁砧附魔书，附魔台保持不可用。
 */
@Mixin(value = ItemGraviChestplate.class, remap = false)
public abstract class MixinItemGraviChestplate implements IHazmatLike {

    /** 创造飞行的电量阈值与原版喷气激活阈值一致 */
    private static final double FLIGHT_MIN_CHARGE = 10000.0D;

    /** 实际飞行中的耗电（EU/tick），278 与胸甲原有能量粒度一致，满电约 3 小时 */
    private static final double FLIGHT_EU_PER_TICK = 278.0D;

    /**
     * 创造飞行 + 悬停模式管理器（仅服务端；能力变化经 sendPlayerAbilities 同步客户端）。
     */
    @Inject(method = "onArmorTick", at = @At("HEAD"))
    private void gravifix$creativeFlight(World world, EntityPlayer player, ItemStack stack, CallbackInfo ci) {
        if (world == null || world.isRemote) {
            return;
        }

        NBTTagCompound nbt = StackUtil.getOrCreateNbtData(stack);
        byte toggleTimer = nbt.getByte("toggleTimer");

        // 引擎开启期间递减去抖计时器（引擎关闭期间由移植版自身递减，见类注释三）
        if (toggleTimer > 0 && ItemAdvancedElectricJetpack.isJetpackOn(stack)) {
            nbt.setByte("toggleTimer", toggleTimer = (byte) (toggleTimer - 1));
        }

        // 悬停模式开关：跳跃键 + IC2 模式切换键同按（与 IC2 喷气背包操作一致）
        if (IC2.keyboard.isJumpKeyDown(player) && IC2.keyboard.isModeSwitchKeyDown(player) && toggleTimer == 0) {
            boolean hover = !ItemAdvancedElectricJetpack.isHovering(stack);
            nbt.setBoolean("hoverMode", hover);
            nbt.setByte("toggleTimer", (byte) 10);
            gravifix$sendHoverMessage(player, hover);
        }

        // 创造/旁观玩家自带飞行能力：引擎开关与悬停开关照常参与（含上方计时器修复），
        // 但不重复授予/回收其飞行能力、不扣电（1.7.10 原版对创造模式同样不扣电）
        boolean selfFlight = player.capabilities.isCreativeMode || player.isSpectator();

        boolean fly = ItemAdvancedElectricJetpack.isJetpackOn(stack)
                && ElectricItem.manager.getCharge(stack) >= FLIGHT_MIN_CHARGE;

        if (fly) {
            if (!selfFlight) {
                if (!player.capabilities.allowFlying) {
                    player.capabilities.allowFlying = true;
                    if (!player.onGround) {
                        player.capabilities.isFlying = true; // 1.7.10：空中开引擎直接进入飞行
                    }
                    player.sendPlayerAbilities();
                }
                if (player.capabilities.isFlying) {
                    ElectricItem.manager.discharge(stack, FLIGHT_EU_PER_TICK, Integer.MAX_VALUE, true, false, false);
                }
            }
            // 悬停模式：空中一旦下坠立即拉起飞行（1.7.10 悬浮模式语义）——
            // 对所有玩家生效：创造/旁观玩家 allowFlying 自带，此处仅置 isFlying 并同步
            if (ItemAdvancedElectricJetpack.isHovering(stack)
                    && !player.capabilities.isFlying
                    && !player.onGround
                    && player.motionY < 0.0D) {
                player.capabilities.isFlying = true;
                player.sendPlayerAbilities();
            }
            player.fallDistance = 0.0F; // 1.7.10：引擎开启期间免疫摔落伤害（对所有玩家）
        } else if (!selfFlight && player.capabilities.allowFlying) {
            player.capabilities.allowFlying = false;
            player.capabilities.isFlying = false;
            player.sendPlayerAbilities();
        }
    }

    /** 悬停模式切换提示：黄色 "悬停模式" + 绿/红 开启/关闭（开关文本复用移植版语言键） */
    @Unique
    private static void gravifix$sendHoverMessage(EntityPlayer player, boolean hover) {
        ITextComponent status = new TextComponentTranslation(hover ? "gravisuite.message.on" : "gravisuite.message.off")
                .setStyle(new Style().setColor(hover ? TextFormatting.DARK_GREEN : TextFormatting.DARK_RED));
        player.sendMessage(new TextComponentTranslation("gravisuitepatcher.message.hoverMode")
                .setStyle(new Style().setColor(TextFormatting.YELLOW))
                .appendSibling(new TextComponentString(" "))
                .appendSibling(status));
    }

    /**
     * 恒返回 false：关闭 IC2 JetpackLogic 的喷气推进路径（推进/惯性/音效/粒子），
     * 飞行完全由上面的创造飞行管理器接管。
     */
    @Overwrite
    public boolean isJetpackActive(ItemStack stack) {
        return false;
    }

    /**
     * 五、附魔解锁（1.7.10 行为，v2.2.0）：IC2 电动护甲基类 ItemArmorElectric
     * 把 isBookEnchantable 硬编码 false（铁砧拒收附魔书）。覆写解锁，保护/耐久
     * 等护甲附魔经附魔书正常生效。
     * 附魔台保持不可用：getItemEnchantability 沿用基类 0——附魔台槽位虽然接受
     * 任何物品，但 0 附魔能力不会滚动出任何附魔选项（与 1.7.10 原版一致，
     * 当时本物品的附魔能力同样是 0，只能铁砧上书）。
     * 注意：isBookEnchantable 为 Forge 新增方法，生产环境保留明文名。
     */
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return true;
    }

    @Override
    public boolean addsProtection(EntityLivingBase entity, EntityEquipmentSlot slot, ItemStack stack) {
        return ElectricItem.manager.getCharge(stack) > 0.0D;
    }
}
