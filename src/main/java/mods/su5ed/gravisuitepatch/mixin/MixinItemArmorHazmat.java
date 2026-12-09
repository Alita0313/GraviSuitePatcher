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
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 重力胸甲单件防辐射（还原 1.7.10 手感，v2.2.4 改版）。
 *
 * IC2 2.8.222 的 hasCompleteHazmat 逐槽迭代要求每个护甲槽都是 IHazmatLike
 * 且 addsProtection（空槽位直接 false）——单穿重力胸甲在脚槽即被否决，
 * fullyProtects 早退机制永远轮不到胸甲槽，单件防护不可能经由原判定成立。
 *
 * 修复：在 ItemArmorHazmat#hasCompleteHazmat 返回值处拦截——原判定为 false
 * 且玩家穿着有电重力胸甲时返回 true。这是 IC2 全部辐射施加点的公共咽喉
 * （背包放射性物品 ItemHandlers$4、铀棒 ItemReactorUranium、核爆辐射
 * ExplosionIC2、特斯拉 TileEntityTesla 均调用本方法），一处拦截全覆盖，
 * 也消除了旧方案对匿名类序号（ItemHandlers$4）的脆弱依赖。
 *
 * 注：目标是 IC2 模组类（late mixin 安全）；方法为 IC2 明文名（非混淆）。
 */
@Mixin(value = ItemArmorHazmat.class, remap = false)
public abstract class MixinItemArmorHazmat {

    @Inject(method = "hasCompleteHazmat", at = @At("RETURN"), cancellable = true)
    private static void gravifix$graviChestHazmat(EntityLivingBase entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || !(entity instanceof EntityPlayer)) {
            return;
        }
        ItemStack chest = ((EntityPlayer) entity).getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if (chest.getItem() instanceof ItemGraviChestplate
                && ElectricItem.manager.getCharge(chest) > 0.0D) {
            cir.setReturnValue(Boolean.TRUE); // 单穿有电重力胸甲 = 视为防化达标
        }
    }
}
