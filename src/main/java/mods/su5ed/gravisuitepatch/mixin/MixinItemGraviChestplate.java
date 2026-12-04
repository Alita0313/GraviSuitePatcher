package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemAdvancedElectricJetpack;
import com.chocohead.gravisuite.items.ItemGraviChestplate;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import ic2.api.item.ElectricItem;
import ic2.api.item.IHazmatLike;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraftforge.common.ISpecialArmor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * 重力胸甲增强。
 *
 * 一、创造飞行还原（本补丁新增）：1.7.10 的重力胸甲开引擎后是纯创造模式无惯性飞行，
 * 1.12.2 移植版变成了 IC2 喷气背包推进（有惯性、需悬停模式）。还原方式：
 *  - isJetpackActive 恒 false：JetpackLogic.onArmorTick 的第一道门就是它，
 *    返回 false 即完全跳过推进物理/音效/粒子（引擎开关 NBT isFlyActive 走独立路径不受影响）；
 *  - onArmorTick 头部接管：引擎开且电量 >= 10000（原版激活阈值）时 allowFlying = true
 *    （双击空格起飞，创造飞行手感），实际飞行中按 278 EU/t 扣电；
 *    引擎关 / 电量不足立即收回飞行。
 *
 * 二、（合并自 GraviFlyFix 1.2，作者 ancap）实现 IC2 IHazmatLike 有电防化防护，
 * 护甲属性委托量子胸甲（原版减伤贫弱，提升到量子护甲水准）。
 */
@Mixin(value = ItemGraviChestplate.class, remap = false)
public abstract class MixinItemGraviChestplate implements IHazmatLike {

    /** 创造飞行的电量阈值与原版喷气激活阈值一致 */
    private static final double FLIGHT_MIN_CHARGE = 10000.0D;

    /** 实际飞行中的耗电（EU/tick），278 与胸甲原有能量粒度一致，满电约 3 小时 */
    private static final double FLIGHT_EU_PER_TICK = 278.0D;

    @Unique
    private static final UUID gravifix$CHEST_ARMOR_UUID = UUID.fromString("9F3D476D-C118-4544-8365-64846904B48E");

    /**
     * 三、面板护甲属性修复（1.7.10 精确还原）：IC2 电动护甲基类未注册护甲属性
     * （面板显示为零甲）。1.7.10 原版面板值 = round(20 × 基础吸收比 0.4 × 伤害吸收比 1.1) = 9 点，
     * 且 1.7.10 没有韧性概念（1.9 才引入）——此处按 9 点护甲、无韧性修饰符还原。
     *
     * 注意：方法名必须用运行时 SRG 名 func_111205_h（Item.getItemAttributeModifiers）
     * 声明——明文名方法合并进目标类后不构成对父类混淆方法的覆写，等于死代码。
     * 物理减伤由 getProperties 按 1.7.10 数值（44% 吸收）经原版管线结算，
     * 此处补齐的是面板显示与直接读取 ARMOR 属性的模组计算（如穿甲公式）。
     */
    public Multimap<String, AttributeModifier> func_111205_h(EntityEquipmentSlot equipmentSlot) {
        Multimap<String, AttributeModifier> multimap = HashMultimap.create();
        if (equipmentSlot == EntityEquipmentSlot.CHEST) {
            multimap.put(SharedMonsterAttributes.ARMOR.getName(),
                    new AttributeModifier(gravifix$CHEST_ARMOR_UUID, "Armor modifier", 9.0D, 0));
        }
        return multimap;
    }

    /**
     * 创造飞行管理器（仅服务端；能力变化经 sendPlayerAbilities 同步客户端）。
     */
    @Inject(method = "onArmorTick", at = @At("HEAD"))
    private void gravifix$creativeFlight(World world, EntityPlayer player, ItemStack stack, CallbackInfo ci) {
        if (world == null || world.isRemote) {
            return;
        }
        if (player.capabilities.isCreativeMode || player.isSpectator()) {
            return; // 不干涉创造/旁观玩家自身的能力
        }

        boolean fly = ItemAdvancedElectricJetpack.isJetpackOn(stack)
                && ElectricItem.manager.getCharge(stack) >= FLIGHT_MIN_CHARGE;

        if (fly) {
            if (!player.capabilities.allowFlying) {
                player.capabilities.allowFlying = true;
                player.sendPlayerAbilities();
            }
            if (player.capabilities.isFlying) {
                ElectricItem.manager.discharge(stack, FLIGHT_EU_PER_TICK, Integer.MAX_VALUE, true, false, false);
            }
        } else if (player.capabilities.allowFlying) {
            player.capabilities.allowFlying = false;
            player.capabilities.isFlying = false;
            player.sendPlayerAbilities();
        }
    }

    /**
     * 恒返回 false：关闭 IC2 JetpackLogic 的喷气推进路径（推进/惯性/音效/粒子），
     * 飞行完全由上面的创造飞行管理器接管。
     */
    @Overwrite
    public boolean isJetpackActive(ItemStack stack) {
        return false;
    }

    @Override
    public boolean addsProtection(EntityLivingBase entity, EntityEquipmentSlot slot, ItemStack stack) {
        return ElectricItem.manager.getCharge(stack) > 0.0D;
    }

    /**
     * 四、护甲吸收还原 1.7.10 原版数值（替换量子委托）：
     * 吸收比 = 基础 0.4 × 伤害吸收比 1.1 = 0.44（单件吸收 44%，
     * 剩余 56% 真实掉血——受击反馈/节奏/击退天然走原版管线），
     * 吸收上限 = 25 × 电量 / 2000，每吸收 1 点伤害放电 2000 EU。
     */
    public ISpecialArmor.ArmorProperties getProperties(EntityLivingBase player, ItemStack armor,
                                                        DamageSource source, double damage, int slot) {
        double absorptionRatio = 0.4D * 1.1D;
        int energyPerDamage = getEnergyPerDamage();
        int damageLimit = energyPerDamage > 0
                ? (int) (25.0D * ElectricItem.manager.getCharge(armor) / energyPerDamage)
                : 0;
        return new ISpecialArmor.ArmorProperties(0, absorptionRatio, damageLimit);
    }

    /** 1.7.10 原值 2000（1.12.2 移植版误设为 20000） */
    public int getEnergyPerDamage() {
        return 2000;
    }

    public boolean handleUnblockableDamage(EntityLivingBase entity, ItemStack armor,
                                            DamageSource source, double damage, int slot) {
        return true;
    }
}
