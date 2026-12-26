package io.github.jasonsimpart.mixin.quark;

import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.violetmoon.quark.content.mobs.module.StonelingsModule;

@Mixin(value = StonelingsModule.class, remap = false)
public abstract class StonelingsModuleMixin {
    /**
     * Quark 4.1-485 把 Stoneling 实体注册为 CREATURE，却把生成表挂到 MONSTER，
     * 导致 NeoForge 启动时对 200 多个群系逐个报 mob category mismatch。
     * 这里把生成表分类改成和实体一致的 CREATURE。
     */
    @Redirect(method = "register", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/MobCategory;MONSTER:Lnet/minecraft/world/entity/MobCategory;",
            opcode = org.objectweb.asm.Opcodes.GETSTATIC), remap = false)
    private MobCategory createdelightcore$useCreatureCategory() {
        return MobCategory.CREATURE;
    }
}