package mods.su5ed.gravisuitepatch.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * 按需加载插件：目标类（GraviSuite）不存在时自动跳过对应注入。
 *
 * 存在性探测用 classpath 资源查找（getResourceAsStream），
 * 绝不使用 Class.forName —— shouldApplyMixin 可能在目标类加载过程中被回调，
 * 重入类加载会被 JVM 永久缓存为失败导致 NoClassDefFoundError。
 */
public class GraviSuiteMixinPlugin implements IMixinConfigPlugin {

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return isClassOnClasspath(targetClassName);
    }

    private static boolean isClassOnClasspath(String className) {
        String path = className.replace('.', '/').concat(".class");
        return GraviSuiteMixinPlugin.class.getClassLoader().getResourceAsStream(path) != null;
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
