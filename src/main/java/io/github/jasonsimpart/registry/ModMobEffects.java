package io.github.jasonsimpart.registry;

import io.github.jasonsimpart.CreateDelightCore;
import io.github.jasonsimpart.content.effect.DaredevilFormEffect;
import io.github.jasonsimpart.content.effect.SimpleDisplayEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMobEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, CreateDelightCore.MODID);

    public static final DeferredHolder<MobEffect, DaredevilFormEffect> DAREDEVIL_FORM = MOB_EFFECTS.register("daredevil_form", DaredevilFormEffect::new);

    // 黑骑士 Tetra 相关状态（只做显示与判定，逻辑在 compat/tetra/TetraBlackKnightCompat）。
    public static final DeferredHolder<MobEffect, MobEffect> SOLAR_GUARD = MOB_EFFECTS.register("solar_guard",
            () -> new SimpleDisplayEffect(MobEffectCategory.BENEFICIAL, 0xFFBE40));
    public static final DeferredHolder<MobEffect, MobEffect> GHOST = MOB_EFFECTS.register("ghost",
            () -> new SimpleDisplayEffect(MobEffectCategory.BENEFICIAL, 0xCFE8FF));
    // 熔岩行者（1.20.1 dreadsteel 的 magma_walking，fire_ale 酒款的品质词条引用）。
    public static final DeferredHolder<MobEffect, MobEffect> MAGMA_WALKING = MOB_EFFECTS.register("magma_walking",
            () -> new SimpleDisplayEffect(MobEffectCategory.BENEFICIAL, 0xFF6A00));

    private ModMobEffects() {
    }

    public static void register(IEventBus modEventBus) {
        MOB_EFFECTS.register(modEventBus);
    }
}