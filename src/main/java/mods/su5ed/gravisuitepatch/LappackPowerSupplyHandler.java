package mods.su5ed.gravisuitepatch;

import com.chocohead.gravisuite.Gravisuite;
import com.chocohead.gravisuite.items.ItemGeneralLappack;
import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItem;
import ic2.core.IC2;
import ic2.core.init.Localization;
import ic2.core.util.StackUtil;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * 兰波顿背包能量供给还原（1.7.10 行为）。
 *
 * 1.7.10 逻辑（ItemAdvancedLappack.onTick + ServerTickHandler 反编译核实）：
 *  - 能量供给开关存 NBT "toolMode"（0=关 / 1=开），手持背包按住 IC2 模式切换键
 *    右键切换，tooltip 显示状态；
 *  - 服务端每 tick 遍历主物品栏（36 格，含快捷栏）——背包放在背包里即生效，
 *    无需穿戴（它本身占胸甲槽）；
 *  - 唯一充电对象：穿戴中的胸甲（armor slot 2），需为 IElectricItem；
 *  - 每次最多 transferLimit EU（电量不足按剩余），charge 的电源等级硬编码 4
 *    （保证 4 级重力胸甲也能受充），放电按背包自身等级。
 *
 * 与 1.7.10 完全一致：开关缺省为关。
 * 穿戴时给手上工具供电是 IC2 原生 chargeFromArmor 机制，移植版已保留，不在此处理。
 *
 * 实现说明：走 Forge 事件（PlayerTick / RightClickItem），无需 mixin；
 * tooltip 状态行在客户端限定类 LappackTooltipHandler（ItemTooltipEvent
 * 的构造器签名引用客户端专属类 ITooltipFlag，服务端注册会
 * NoClassDefFoundError）。
 */
public class LappackPowerSupplyHandler {

    /** 1.7.10 原版 NBT 键，跨版本迁移的物品状态可直接延续 */
    private static final String MODE_KEY = "toolMode";

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote) {
            return;
        }

        EntityPlayer player = event.player;
        ItemStack chest = player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if (chest.isEmpty() || !(chest.getItem() instanceof IElectricItem)) {
            return; // 没穿电动护甲，无事可做
        }

        for (int i = 0; i < player.inventory.mainInventory.size(); i++) {
            ItemStack pack = player.inventory.mainInventory.get(i);
            if (pack.isEmpty() || !(pack.getItem() instanceof ItemGeneralLappack)) {
                continue;
            }
            if (!isSupplyEnabled(pack)) {
                continue;
            }

            double packet = Math.min(((IElectricItem) pack.getItem()).getTransferLimit(pack),
                    ElectricItem.manager.getCharge(pack));
            if (packet <= 0.0D) {
                continue; // 背包没电
            }
            // 电源等级硬编码 4（1.7.10 原样）：4 级重力胸甲也能受充
            double sent = ElectricItem.manager.charge(chest, packet, 4, false, false);
            if (sent > 0.0D) {
                ElectricItem.manager.discharge(pack, sent,
                        ((IElectricItem) pack.getItem()).getTier(pack), false, false, false);
            }
        }
    }

    /** 手持背包 + 模式切换键右键：切换能量供给 */
    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemGeneralLappack)) {
            return;
        }
        if (!IC2.keyboard.isModeSwitchKeyDown(event.getEntityPlayer())) {
            return; // 普通右键：正常穿脱，不干预
        }

        event.setCanceled(true); // 拦截穿戴等后续交互（客户端服务端都拦，防预测）
        EntityPlayer player = event.getEntityPlayer();
        if (player.world.isRemote) {
            return;
        }

        boolean enabled = !isSupplyEnabled(stack);
        NBTTagCompound nbt = StackUtil.getOrCreateNbtData(stack);
        nbt.setInteger(MODE_KEY, enabled ? 1 : 0);

        Gravisuite.messagePlayer(player, "gravisuitepatcher.message.powerSupply", TextFormatting.GOLD,
                new Object[]{supplyStatus(enabled)});
    }

    /** 开关状态：NBT 缺省视为关（与 1.7.10 原版一致）。客户端 tooltip 处理器复用 */
    static boolean isSupplyEnabled(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        if (nbt == null || !nbt.hasKey(MODE_KEY)) {
            return false;
        }
        return nbt.getInteger(MODE_KEY) == 1;
    }

    /** "开启/关闭" 带颜色的本地化文本（复用移植版语言键）。客户端 tooltip 处理器复用 */
    static String supplyStatus(boolean enabled) {
        return (enabled ? TextFormatting.DARK_GREEN : TextFormatting.DARK_RED)
                + Localization.translate(enabled ? "gravisuite.message.on" : "gravisuite.message.off");
    }
}
