package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemAdvancedNanoChestplate;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 高级纳米胸甲附魔解锁（1.7.10 行为：仅铁砧附魔书）。
 *
 * IC2 电动护甲基类 ItemArmorElectric 把 isBookEnchantable 硬编码 false
 * （铁砧拒收附魔书）。覆写解锁，保护/耐久等护甲附魔经附魔书正常生效。
 *
 * 附魔台保持不可用：getItemEnchantability 沿用基类 0——附魔台槽位虽然
 * 接受任何物品，但 0 附魔能力不会滚动出任何附魔选项（与 1.7.10 原版一致，
 * 当时本物品的附魔能力同样是 0，只能铁砧上书）。
 *
 * 注意：isBookEnchantable 为 Forge 新增方法，生产环境保留明文名。
 */
@Mixin(value = ItemAdvancedNanoChestplate.class, remap = false)
public abstract class MixinItemAdvancedNanoChestplate {

    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return true;
    }
}
