package mods.su5ed.gravisuitepatch;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Collections;
import java.util.List;

/**
 * Gravitation Suite: Reforged —— MixinBooter 版。
 *
 * 原 ASM coremod（IFMLLoadingPlugin + IClassTransformer）重写为 Mixin 实现，
 * 补丁内容与原版完全一致：
 * 1. 高级钻头缺失的 ItemDrill#energyUse/breakTime/breakBlock 覆写（矿机内使用崩溃 / 模式数值错误）
 * 2. getBrokenBlocks 对 null 玩家返回空集合（偶发崩溃）
 * 3. 终极兰波顿背包配方仅在 IC2 Classic 配置档下注册（实验档 JEI 缺物品）
 */
@Mod(
        modid = GraviSuitePatcher.MODID,
        name = GraviSuitePatcher.NAME,
        version = GraviSuitePatcher.VERSION,
        dependencies = "required-after:mixinbooter@[12.6,);required-after:gravisuite@[3.1.1,];after:ic2"
)
public class GraviSuitePatcher implements ILateMixinLoader {

    public static final String MODID = "gravisuitepatcher";
    public static final String NAME = "Gravitation Suite Patcher: Reforged";
    public static final String VERSION = "2.2.3";

    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList("mixins.gravisuitepatch.json");
    }

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new GraviFlightHandler());
        MinecraftForge.EVENT_BUS.register(new LappackPowerSupplyHandler());
        if (event.getSide().isClient()) {
            HeldModelFixHandler.register(); // 客户端限定：持有模型视角修复
            LappackTooltipHandler.register(); // 客户端限定：tooltip 状态行（ItemTooltipEvent 引用客户端类，服务端注册即崩）
        }
    }
}
