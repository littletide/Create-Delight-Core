package io.github.jasonsimpart.content.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 只用于显示/判定状态、不带属性修改的药水效果基类（黑骑士 Tetra 相关效果与熔岩行者用）。
 */
public class SimpleDisplayEffect extends MobEffect {
    public SimpleDisplayEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}