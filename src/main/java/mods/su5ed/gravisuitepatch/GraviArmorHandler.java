package mods.su5ed.gravisuitepatch;

import com.chocohead.gravisuite.items.ItemGraviChestplate;
import ic2.api.item.ElectricItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.network.play.server.SPacketEntityStatus;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * 重力胸甲绝对免伤（还原 1.7.10 手感）。
 *
 * 1.7.10 中护甲管线对所有伤害类型都会结算吸收（魔法等亦然），移植到 1.12.2 后
 * setDamageBypassesArmor 类伤害完全绕过护甲导致"有电也掉血"。这里在伤害结算的
 * 最前端（LivingAttackEvent，等价于 attackEntityFrom 头部）按 1.7.10 的耗电
 * 标准（每点伤害 2000 EU，原版 getEnergyPerDamage 值）以电量 1:1 抵消全部伤害：
 * 电量足够则彻底取消本次攻击（无掉血/红屏/击退，天然覆盖穿透类伤害），
 * 电量不足则回落到原版管线（此前合并的量子级护甲属性继续兜底减伤）。
 *
 * 用 Forge 事件而非 mixin 原版 EntityLivingBase：效果相同，且规避了对已加载
 * 原版类做 late mixin 的加载时序风险。
 */
public class GraviArmorHandler {

    /** 每吸收 1 点伤害消耗的 EU（1.7.10 源码 getEnergyPerDamage 原值，可按整合包强度调整） */
    private static final double EU_PER_DAMAGE = 2000.0D;

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayer)) {
            return;
        }
        DamageSource source = event.getSource();
        // 虚空伤害保留致死：1.7.10 护甲同样不挡虚空，且避免坠入虚空后"死不掉也回不去"
        if (source == DamageSource.OUT_OF_WORLD) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.0F) {
            return;
        }

        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        ItemStack chest = player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if (!(chest.getItem() instanceof ItemGraviChestplate)) {
            return;
        }

        double cost = amount * EU_PER_DAMAGE;
        if (ElectricItem.manager.getCharge(chest) >= cost) {
            // 扣电仅服务端执行；事件两端都取消（伤害结算为服务端权威）
            if (!player.world.isRemote) {
                ElectricItem.manager.discharge(chest, cost, Integer.MAX_VALUE, true, false, false);
                // 完整受击反馈（零伤害）：受击状态包触发客户端抖动/红闪/音效，
                // 与原版伤害表现的协议一致（byte 2 = hurt 动画）
                if (player instanceof EntityPlayerMP) {
                    ((EntityPlayerMP) player).connection.sendPacket(new SPacketEntityStatus(player, (byte) 2));
                }
            }
            event.setCanceled(true);
        }
        // 电量不足：回落原版护甲管线
    }
}
