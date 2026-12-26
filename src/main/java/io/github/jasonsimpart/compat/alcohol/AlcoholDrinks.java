package io.github.jasonsimpart.compat.alcohol;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Startup configuration shared by consumption, tooltips and client-only JEED recipes. */
public final class AlcoholDrinks {
    public static final int MAX_AMPLIFIER = 4;
    public static final int STANDARD_DURATION = 30 * 20;
    private static final Map<String, Profile> PROFILES = new LinkedHashMap<>();
    private static final Set<String> FLUIDS = new LinkedHashSet<>();

    private AlcoholDrinks() {}

    /** 1.20.1 compatible entry point: fixed duration with the standard (lowest) dose. */
    public static void registerDrink(String source, int duration) {
        registerDrink(source, duration, 0);
    }

    /** Sources are item IDs or #item tags. Capture native drunk/tipsy before FoodBuilder removes them. */
    public static void registerDrink(String source, int duration, int amplifier) {
        id(source.startsWith("#") ? source.substring(1) : source);
        if (duration <= 0 || amplifier < 0 || amplifier > MAX_AMPLIFIER) {
            throw new IllegalArgumentException("Invalid alcohol dose for " + source);
        }
        if (PROFILES.containsKey(source)) return;
        if (!source.startsWith("#")) {
            Item item = BuiltInRegistries.ITEM.get(id(source));
            if (item == null) throw new IllegalArgumentException("Unknown alcohol item: " + source);
            var food = item.components().get(DataComponents.FOOD);
            if (food != null) {
                for (String effect : List.of("youkaishomecoming:drunk", "brewinandchewin:tipsy")) {
                    var original = food.effects().stream()
                            .map(net.minecraft.world.food.FoodProperties.PossibleEffect::effect)
                            .filter(instance -> id(effect).equals(BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect().value())))
                            .findFirst();
                    if (original.isPresent()) {
                        duration = original.get().getDuration();
                        amplifier = Math.min(MAX_AMPLIFIER, original.get().getAmplifier());
                        break;
                    }
                }
            }
        }
        PROFILES.put(source, new Profile(source, duration, amplifier));
    }

    public static void registerBonus(String source, String effect, int duration, int amplifier) {
        registerBonus(source, effect, duration, amplifier, Scaling.FIXED);
    }

    /**
     * 1.20.1 compatible quality bonus. {@code durationOnly} lets Quality Food extend the duration
     * without raising the amplifier (used for fire resistance / magma walking style effects).
     */
    public static void registerQualityBonus(String source, String effect, int duration, int amplifier, boolean durationOnly) {
        registerBonus(source, effect, duration, amplifier, durationOnly ? Scaling.DURATION_ONLY : Scaling.QUALITY);
    }

    private static void registerBonus(String source, String effect, int duration, int amplifier, Scaling scaling) {
        Profile profile = PROFILES.get(source);
        if (profile == null) throw new IllegalArgumentException("Register drink before its bonus: " + source);
        if (duration <= 0 || amplifier < 0) throw new IllegalArgumentException("Invalid bonus for " + source);
        var bonus = new Bonus(id(effect), duration, amplifier, scaling);
        profile.bonuses.removeIf(existing -> existing.effect.equals(bonus.effect));
        profile.bonuses.add(bonus);
    }

    public static void registerFluid(String fluid) {
        FLUIDS.add(id(fluid).toString());
    }

    /** Describes effects applied by a native drink action; consumption must not apply them again. */
    public static void registerTooltipEffect(String source, String effect, int duration, int amplifier) {
        Profile profile = PROFILES.get(source);
        if (profile == null) throw new IllegalArgumentException("Register drink before its tooltip: " + source);
        if (duration <= 0 || amplifier < 0) throw new IllegalArgumentException("Invalid tooltip effect for " + source);
        var tooltip = new Bonus(id(effect), duration, amplifier, Scaling.FIXED);
        profile.nativeTooltips.removeIf(existing -> existing.effect.equals(tooltip.effect));
        profile.nativeTooltips.add(tooltip);
    }

    public static Map<String, List<String>> tooltipEffectSources() {
        Map<String, List<String>> sources = new LinkedHashMap<>();
        PROFILES.forEach((source, profile) -> profile.nativeTooltips.forEach(tooltip ->
                sources.computeIfAbsent(tooltip.effect.toString(), key -> new ArrayList<>()).add(source)));
        return sources;
    }

    public static List<String> sources() { return List.copyOf(PROFILES.keySet()); }
    public static List<String> fluids() { return List.copyOf(FLUIDS); }

    /** New instances are essential: native effect application may mutate instances. */
    public static List<MobEffectInstance> effects(ItemStack stack) {
        Profile profile = profile(stack);
        Holder<MobEffect> drunk = effect("youkaishomecoming:drunk");
        if (profile == null || drunk == null) return List.of();
        List<MobEffectInstance> result = new ArrayList<>();
        result.add(new MobEffectInstance(drunk, profile.duration, profile.amplifier));
        for (Bonus bonus : profile.bonuses) {
            Holder<MobEffect> effect = effect(bonus.effect.toString());
            if (effect == null) continue;
            MobEffectInstance instance = bonus.create(stack);
            result.add(instance != null ? instance : new MobEffectInstance(effect, bonus.duration, bonus.amplifier));
        }
        return result;
    }

    public static List<MobEffectInstance> tooltipEffects(ItemStack stack) {
        List<MobEffectInstance> result = new ArrayList<>(effects(stack));
        Profile profile = profile(stack);
        if (profile != null) for (Bonus tooltip : profile.nativeTooltips) {
            Holder<MobEffect> effect = effect(tooltip.effect.toString());
            if (effect != null) result.add(new MobEffectInstance(effect, tooltip.duration, tooltip.amplifier));
        }
        return result;
    }

    /** Whether any quality-scaled bonus on this drink would actually change with its quality. */
    public static boolean hasQualityBonus(ItemStack stack) {
        Profile profile = profile(stack);
        if (profile == null || !de.cadentem.quality_food.util.QualityUtils.hasQuality(stack)) return false;
        for (Bonus bonus : profile.bonuses) {
            if (bonus.scaling == Scaling.FIXED) continue;
            if (effect(bonus.effect.toString()) != null) return true;
        }
        return false;
    }

    private static Profile profile(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Profile profile = null;
        // Native wine tags define the complete fixed profile, including companion effects.
        for (Profile candidate : PROFILES.values()) {
            if (candidate.tag != null && stack.is(candidate.tag)) {
                profile = candidate;
                break;
            }
        }
        if (profile == null) profile = PROFILES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return profile;
    }

    /** Called exactly once, after the native drink has applied its other effects and returned its container. */
    public static void consume(List<MobEffectInstance> effects, LivingEntity consumer) {
        if (consumer.level().isClientSide || effects.isEmpty()) return;
        MobEffectInstance dose = effects.get(0);
        Holder<MobEffect> drunk = dose.getEffect();
        Holder<MobEffect> sober = effect("youkaishomecoming:sober");
        MobEffectInstance current = consumer.getEffect(drunk);
        if ((sober == null || !consumer.hasEffect(sober))
                && (current == null || current.getAmplifier() < MAX_AMPLIFIER)) {
            int duration = current == null || current.isInfiniteDuration() ? dose.getDuration()
                    : Math.min(dose.getDuration(), current.getDuration());
            int amplifier = current == null ? dose.getAmplifier()
                    : Math.min(MAX_AMPLIFIER, current.getAmplifier() + dose.getAmplifier() + 1);
            // Remove hidden lower-level effects as well; they must never resume after a short higher dose.
            if (current != null) consumer.removeEffect(drunk);
            consumer.addEffect(new MobEffectInstance(drunk, duration, amplifier));
        }
        for (int i = 1; i < effects.size(); i++) consumer.addEffect(new MobEffectInstance(effects.get(i)));
    }

    /** True for the drunk effect that Tavern splashes should replace with the quality-aware dose. */
    public static boolean isDrunkEffect(Holder<MobEffect> effect) {
        return effect != null && effect.equals(effect("youkaishomecoming:drunk"));
    }

    /** 1.20.1 splash semantics: a higher dose replaces the current effect chain, a lower one is ignored. */
    public static boolean applyDrunk(MobEffectInstance dose, LivingEntity consumer, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity source) {
        if (consumer.level().isClientSide) return false;
        Holder<MobEffect> sober = effect("youkaishomecoming:sober");
        if (sober != null && consumer.hasEffect(sober)) return false;
        Holder<MobEffect> drunk = dose.getEffect();
        MobEffectInstance current = consumer.getEffect(drunk);
        if (current != null) {
            int currentLevel = current.getAmplifier();
            int doseLevel = dose.getAmplifier();
            if (currentLevel > doseLevel) return false;
            if (currentLevel == doseLevel && (current.isInfiniteDuration()
                    || (!dose.isInfiniteDuration() && current.getDuration() >= dose.getDuration()))) return false;
            consumer.removeEffect(drunk);
        }
        return consumer.addEffect(new MobEffectInstance(drunk, dose.getDuration(), dose.getAmplifier()), source);
    }

    private static ResourceLocation id(String value) {
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null) throw new IllegalArgumentException("Invalid alcohol resource ID: " + value);
        return id;
    }

    private static Holder<MobEffect> effect(String value) {
        return BuiltInRegistries.MOB_EFFECT.getHolder(id(value)).orElse(null);
    }

    private static final class Profile {
        final TagKey<Item> tag;
        final int duration;
        final int amplifier;
        final List<Bonus> bonuses = new ArrayList<>();
        final List<Bonus> nativeTooltips = new ArrayList<>();

        Profile(String source, int duration, int amplifier) {
            this.tag = source.startsWith("#") ? TagKey.create(Registries.ITEM, id(source.substring(1))) : null;
            this.duration = duration;
            this.amplifier = amplifier;
        }
    }

    private record Bonus(ResourceLocation effect, int duration, int amplifier, Scaling scaling) {
        /** Applies the drink stack's quality to this bonus; fixed bonuses and unqualified stacks keep base values. */
        MobEffectInstance create(ItemStack stack) {
            Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effect).orElse(null);
            MobEffectInstance base = new MobEffectInstance(holder, duration, amplifier);
            if (scaling == Scaling.FIXED || !de.cadentem.quality_food.util.QualityUtils.hasQuality(stack)) return base;
            var type = de.cadentem.quality_food.util.QualityUtils.getType(stack);
            if (type == null) return base;
            MobEffectInstance scaled = de.cadentem.quality_food.util.FoodUtils.modifyEffect(base, type.value()).orElse(null);
            if (scaled == null) return base;
            if (scaling == Scaling.QUALITY) return scaled;
            return new MobEffectInstance(holder, scaled.getDuration(), amplifier);
        }
    }

    private enum Scaling {
        /** Quality does not touch this bonus. */
        FIXED,
        /** Quality extends duration and may raise amplifier. */
        QUALITY,
        /** Quality extends duration only; amplifier stays at the configured value. */
        DURATION_ONLY
    }
}
