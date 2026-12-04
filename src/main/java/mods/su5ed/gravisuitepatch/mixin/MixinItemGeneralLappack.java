package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemGeneralLappack;
import ic2.api.item.ElectricItem;
import ic2.core.item.armor.ItemArmorElectric;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 兰波顿背包供电还原（1.7.10 行为）。
 *
 * 1.7.10 的兰波顿背包自带 onTick 供电逻辑（穿戴时自动给背包/快捷栏中的电动物品充电），
 * 1.12.2 移植版把该逻辑整个丢弃——类变成空壳，穿上去什么都不充。
 * IC2 1.12.2 的穿戴供电入口（ElectricItemManager.chargeFromArmor）只被喷气背包
 * 处理器调用，不会自动覆盖第三方背包。此处按 IC2 电池包惯例补回 onArmorTick
 * 充电循环：服务端每 tick 从背包向主物品栏（含快捷栏）中的电动物品转移能量，
 * 单 tick 上限为背包自身的传输限制（transferLimit），仅充不高于背包等级的物品。
 *
 * 目标是两个兰波顿背包（高级/终极）的共同抽象基类，一处注入全覆盖。
 * onArmorTick 为 Forge 新增方法，运行时保留明文名（无需 SRG 处理）。
 */
@Mixin(value = ItemGeneralLappack.class, remap = false)
public abstract class MixinItemGeneralLappack extends ItemArmorElectric {

    /** 仅为通过编译存在，mixin 框架不会实例化 mixin 类 */
    public MixinItemGeneralLappack() {
        super(null, null, EntityEquipmentSlot.CHEST, 0.0D, 0.0D, 0);
    }

    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        if (world == null || world.isRemote) {
            return;
        }

        double packet = Math.min(this.transferLimit, ElectricItem.manager.getCharge(stack));
        if (packet <= 0.0D) {
            return; // 背包没电
        }

        for (int i = 0; i < player.inventory.mainInventory.size(); i++) {
            ItemStack target = player.inventory.mainInventory.get(i);
            if (target.isEmpty() || target == stack) {
                continue;
            }

            double sent = ElectricItem.manager.charge(target, packet, this.tier, false, false);
            if (sent > 0.0D) {
                ElectricItem.manager.discharge(stack, sent, this.tier, false, false, false);
                packet = Math.min(this.transferLimit, ElectricItem.manager.getCharge(stack));
                if (packet <= 0.0D) {
                    return; // 背包放空
                }
            }
        }
    }
}
