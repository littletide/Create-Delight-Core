package io.github.jasonsimpart.compat.kaleidoscopetavern;

import com.mojang.serialization.Codec;
import de.cadentem.quality_food.util.QualityUtils;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

/** Carries the real quality bottle through Tavern's launch path, which only takes a brew level. */
public final class TavernSplash {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents("createdelightcore");
    /** Replaces 1.20.1's NBT boolean on the thrown bottle ItemStack. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> MANAGED =
            COMPONENTS.registerComponentType("tavern_quality_splash", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));
    private static final ThreadLocal<ItemStack> SOURCE = new ThreadLocal<>();

    private TavernSplash() {}

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }

    public static boolean isManaged(ItemStack stack) {
        return !stack.isEmpty() && Boolean.TRUE.equals(stack.get(MANAGED.get()));
    }

    public static int qualityRank(ItemStack stack) {
        var quality = QualityUtils.getQuality(stack);
        return QualityUtils.isValidQuality(quality) ? quality.level() : 0;
    }

    /** Carries the real bottle through Tavern's factory, whose signature only takes BrewLevel. */
    public static void withSource(ItemStack source, Runnable launch) {
        ItemStack previous = SOURCE.get();
        SOURCE.set(source.copyWithCount(1));
        try {
            launch.run();
        } finally {
            if (previous == null) SOURCE.remove();
            else SOURCE.set(previous);
        }
    }

    public static ItemStack takeSource(Item item) {
        ItemStack source = SOURCE.get();
        if (source == null || !source.is(item)) return ItemStack.EMPTY;
        SOURCE.remove();
        return source;
    }

    public static List<MobEffectInstance> rollEffects(ItemStack source, RandomSource random) {
        List<MobEffectInstance> effects = new ArrayList<>();
        for (var entry : TavernQuality.effects(source)) {
            if (random.nextFloat() < entry.getSecond()) effects.add(new MobEffectInstance(entry.getFirst()));
        }
        return effects;
    }
}