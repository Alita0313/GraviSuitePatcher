package mods.su5ed.gravisuitepatch;

import com.chocohead.gravisuite.items.ItemAdvancedElectricJetpack;
import com.chocohead.gravisuite.items.ItemGraviChestplate;
import ic2.api.item.ElectricItem;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

/**
 * 重力胸甲飞行事件兜底（合并自 GraviFlyFix 1.2，作者 ancap；语义已随创造飞行改版对齐）。
 *
 * 飞行条件与 MixinItemGraviChestplate 的创造飞行管理器一致：
 * 穿着重力胸甲 + 引擎开启（NBT isFlyActive）+ 电量 >= 10000。
 *
 * 每 tick 的能力管理由 armor tick mixin 负责，这里兜底两类 armor tick 覆盖不到的时机：
 * 1. 脱下胸甲后 armor tick 停止触发 —— 装备变更事件立即收回飞行（防卡飞行）；
 * 2. 登录 / 跨维度后玩家能力被重置 —— 满足条件时立即恢复（避免一拍闪断）。
 */
public class GraviFlightHandler {

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        this.onCapabilitiesReset(event.player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        this.onCapabilitiesReset(event.player);
    }

    @SubscribeEvent
    public void onLivingEquipmentChange(LivingEquipmentChangeEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof EntityPlayer && event.getSlot() == EntityEquipmentSlot.CHEST) {
            this.setGraviFlight((EntityPlayer) entity, isFlightCapable(event.getTo()));
        }
    }

    private void onCapabilitiesReset(EntityPlayer player) {
        if (isFlightCapable(player.inventory.mainInventory.get(2))) {
            this.setGraviFlight(player, true);
        }
    }

    private void setGraviFlight(EntityPlayer player, boolean value) {
        if (player.capabilities.isCreativeMode || player.isSpectator()) {
            return;
        }
        if (player.capabilities.allowFlying != value) {
            player.capabilities.allowFlying = value;
            if (!value) {
                player.capabilities.isFlying = false;
            } else if (!player.onGround) {
                player.capabilities.isFlying = true; // 1.7.10：空中恢复飞行权限直接进入飞行，避免闪坠
            }
            player.sendPlayerAbilities();
        }
    }

    private static boolean isFlightCapable(ItemStack stack) {
        return stack.getItem() instanceof ItemGraviChestplate
                && ItemAdvancedElectricJetpack.isJetpackOn(stack)
                && ElectricItem.manager.getCharge(stack) >= 10000.0D;
    }
}
