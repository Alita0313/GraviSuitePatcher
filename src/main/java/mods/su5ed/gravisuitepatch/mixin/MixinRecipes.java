package mods.su5ed.gravisuitepatch.mixin;

import ic2.core.IC2;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.reflect.Field;

/**
 * 终极兰波顿背包配方修复。
 *
 * 配方引用的兰波顿背包在 IC2 Experimental 配置档下不存在，JEI 显示缺物品。
 * 原 ASM 补丁通过标签跳转把配方注册块包进 "IC2 Classic 配置档" 条件；
 * 这里等价重写为重定向 canCraftUltiLappack 字段读取（该方法中仅此一处读取，
 * 后接 ifeq 跳过整块），语义：配置允许且 Classic 配置档才注册。
 *
 * 注意：静态字段读取的 @Redirect 处理器必须零参数、自行返回新值
 * （不能像方法重定向那样接收原始值）；原值为 GraviSuite 的包私有字段，
 * 经反射读取（字段查找一次后缓存）。
 */
@Mixin(targets = "com.chocohead.gravisuite.Recipes", remap = false)
public abstract class MixinRecipes {

    @Unique
    private static Field gravifix$canCraftUltiLappack;

    @Redirect(method = "addCraftingRecipes",
            at = @At(value = "FIELD",
                    target = "Lcom/chocohead/gravisuite/Config;canCraftUltiLappack:Z",
                    opcode = Opcodes.GETSTATIC))
    private static boolean gravifix$ultiLappackClassicOnly() {
        return gravifix$readCanCraft() && IC2.version.isClassic();
    }

    @Unique
    private static boolean gravifix$readCanCraft() {
        try {
            if (gravifix$canCraftUltiLappack == null) {
                Field field = Class.forName("com.chocohead.gravisuite.Config").getDeclaredField("canCraftUltiLappack");
                field.setAccessible(true);
                gravifix$canCraftUltiLappack = field;
            }
            return gravifix$canCraftUltiLappack.getBoolean(null);
        } catch (ReflectiveOperationException e) {
            return false; // 保守处理：读取失败则不注册该配方
        }
    }
}
