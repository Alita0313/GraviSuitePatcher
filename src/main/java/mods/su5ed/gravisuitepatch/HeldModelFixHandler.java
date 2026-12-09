package mods.su5ed.gravisuitepatch;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.commons.lang3.tuple.Pair;

import javax.vecmath.Matrix4f;

/**
 * 高级钻头 / 高级链锯 / 金刚杵 / 重力工具四模式 第三人称手持模型修复（v2.2.1）。
 *
 * 移植版这些工具的模型 JSON 父级均为 ic2:item/default（→ minecraft:item/generated，
 * 平面物品模板），第三人称像普通物品一样扁平地捏在手里；IC2 自家工具用的是
 * ic2:item/tool/default（→ minecraft:item/handheld，手持工具模板）。
 *
 * 修复：模型烘焙完成后（ModelBakeEvent）用 BakedModelWrapper 包装这三件工具的
 * 烘焙模型——保留原贴图与几何，仅把各视角（第一/三人称、GUI、地面、固定框架）
 * 的变换矩阵替换为原版铁剑（纯 minecraft:item/handheld，与 ic2:item/tool/default
 * 同源同参数）的矩阵，手持观感与 IC2 钻头一致。
 *
 * 纯客户端逻辑：类仅在 client 侧注册加载（见 GraviSuitePatcher#preInit 的 side 判断）。
 * 不改 ModelBakery 的原因：本项目 mixin 无 refmap 生成，vanilla 客户端类注入需
 * 硬编码 SRG 名且时机脆弱（loadModel 返回 Forge IModel 而非 ModelBlock，事后改
 * parentLocation 私有字段也不会重建已解析的变换）；烘焙后事件包装是更稳的等价方案。
 */
public class HeldModelFixHandler {

    /** 需要修正为手持模板的工具模型路径 */
    private static final String[] FLAT_TOOLS = {
            "gravisuite:advanced_drill",
            "gravisuite:advanced_chainsaw",
            "gravisuite:vajra",
            "gravisuite:gravitool/hoe",
            "gravisuite:gravitool/treetap",
            "gravisuite:gravitool/wrench",
            "gravisuite:gravitool/screwdriver",
    };

    /** 移植版注册模型用 null variant（归一化为 normal），原版物品用 inventory——两者都试 */
    private static final String[] VARIANTS = {"normal", "inventory"};

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new HeldModelFixHandler());
    }

    @SubscribeEvent
    public void onModelBake(ModelBakeEvent event) {
        // 原版铁剑 = 纯 minecraft:item/handheld 变换
        IBakedModel reference = event.getModelRegistry().getObject(
                new ModelResourceLocation("minecraft:iron_sword", "inventory"));
        if (reference == null) {
            return;
        }
        for (String path : FLAT_TOOLS) {
            for (String variant : VARIANTS) {
                ModelResourceLocation key = new ModelResourceLocation(path, variant);
                IBakedModel original = event.getModelRegistry().getObject(key);
                if (original != null) {
                    event.getModelRegistry().putObject(key, new HandheldModelWrapper(original, reference));
                }
            }
        }
    }

    /** 保留原模型贴图/几何，视角变换矩阵套用手持模板 */
    private static final class HandheldModelWrapper extends BakedModelWrapper<IBakedModel> {
        private final IBakedModel reference;

        HandheldModelWrapper(IBakedModel original, IBakedModel reference) {
            super(original);
            this.reference = reference;
        }

        @Override
        public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType cameraTransformType) {
            Matrix4f matrix = this.reference.handlePerspective(cameraTransformType).getRight();
            return Pair.of(this, matrix);
        }
    }
}
