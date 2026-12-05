package mods.su5ed.gravisuitepatch.mixin;

import com.chocohead.gravisuite.items.ItemAdvancedChainsaw;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 高级链锯附魔解锁（1.7.10 行为）。
 *
 * IC2 电动工具基类 ItemElectricTool 两道锁：getItemEnchantability 硬编码 0
 * （附魔台不出选项）、isBookEnchantable 硬编码 false（铁砧拒收附魔书）。
 * 覆写解锁，附魔能力设为铁级（14）——锋利/精准采集完整生效；
 * 耐久附魔无意义（电动工具耐久条是电量显示）。
 *
 * 注意：getItemEnchantability 是原版方法，运行时为 SRG 名 func_77619_b
 * （明文名合并不构成覆写）；isBookEnchantable 为 Forge 新增方法，保留明文名。
 */
@Mixin(value = ItemAdvancedChainsaw.class, remap = false)
public abstract class MixinItemAdvancedChainsaw {

    public int func_77619_b() {
        return 14;
    }

    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return true;
    }
}
