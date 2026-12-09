package mods.su5ed.gravisuitepatch;

import com.chocohead.gravisuite.items.ItemGeneralLappack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * 兰波顿背包 tooltip 状态行（仅客户端）。
 *
 * 必须独立成客户端限定类：ItemTooltipEvent 虽在 Forge 通用包，但其构造器签名
 * 引用客户端专属类 net.minecraft.client.util.ITooltipFlag——专用服务端上不存在。
 * 若本处理器与通用事件处理器同类注册，事件总线反射解析方法参数时会连带加载
 * ItemTooltipEvent 并触发 NoClassDefFoundError（开服即崩）。
 * 仅在 GraviSuitePatcher#preInit 的 client 分支内注册加载，服务端永不触达。
 */
public class LappackTooltipHandler {

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new LappackTooltipHandler());
    }

    /** tooltip 显示能量供给状态（插在物品名之后、其余信息之前） */
    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemGeneralLappack)) {
            return;
        }
        boolean enabled = LappackPowerSupplyHandler.isSupplyEnabled(stack);
        event.getToolTip().add(1, new TextComponentTranslation("gravisuitepatcher.message.powerSupply",
                LappackPowerSupplyHandler.supplyStatus(enabled)).getUnformattedComponentText());
    }
}
