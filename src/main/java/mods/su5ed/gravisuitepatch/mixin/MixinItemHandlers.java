package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemGraviChestplate;
import ic2.api.item.ElectricItem;
import ic2.core.item.armor.ItemArmorHazmat;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 重力胸甲单件防辐射（还原 1.7.10 手感）。
 *
 * IC2 1.12.2 的辐射施加点是 ItemHandlers$4.onUpdate（放射性物品背包 tick）：
 * 未通过 hasCompleteHazmat（要求全套四件防化服）即施加辐射药水。
 * 重定向该判定：单穿有电重力胸甲也视为防化达标。
 *
 * 注：目标是 IC2 模组类（late mixin 安全），不碰原版 isPotionApplicable
 * （对已加载原版类做 late mixin 有时序风险）。
 */
@Mixin(targets = "ic2.core.item.ItemHandlers$4", remap = false)
public abstract class MixinItemHandlers {

    @Redirect(method = "onUpdate",
            at = @At(value = "INVOKE",
                    target = "Lic2/core/item/armor/ItemArmorHazmat;hasCompleteHazmat(Lnet/minecraft/entity/EntityLivingBase;)Z"))
    private static boolean gravifix$graviChestHazmat(EntityLivingBase entity) {
        if (ItemArmorHazmat.hasCompleteHazmat(entity)) {
            return true;
        }
        if (entity instanceof EntityPlayer) {
            ItemStack chest = ((EntityPlayer) entity).getItemStackFromSlot(EntityEquipmentSlot.CHEST);
            if (chest.getItem() instanceof ItemGraviChestplate
                    && ElectricItem.manager.getCharge(chest) > 0.0D) {
                return true; // 单穿有电重力胸甲 = 免疫辐射
            }
        }
        return false;
    }
}
