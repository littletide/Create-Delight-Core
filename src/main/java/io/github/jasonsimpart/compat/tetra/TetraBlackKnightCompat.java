package io.github.jasonsimpart.compat.tetra;

import io.github.jasonsimpart.CreateDelightCore;
import io.github.jasonsimpart.registry.ModMobEffects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import se.mickelus.tetra.effect.ItemEffect;
import se.mickelus.tetra.items.modular.IModularItem;

/**
 * 黑骑士 Tetra 材料效果（1.21.1 / Tetra 7.0 移植自 CDR 的 black_knight_materials.js）。
 * <p>
 * 效果 key 与 kubejs/data/tetra/materials/metal 下的 7 个材质一致，统一使用 createdelightcore: 前缀；
 * 护甲效果等级按 4 个护甲栏逐个累加模块化护甲上的同名效果（等价于 tetrawear 的 ArmorHelper）。
 */
public final class TetraBlackKnightCompat {
    // 常量照 CDR 原值。
    private static final int SOLAR_RECHARGE_TICKS = 140;
    private static final int SOLAR_MAX_CHARGES = 3;
    private static final float SOLAR_REDUCTION_PER_LEVEL = 0.04F;
    private static final float SOLAR_REDUCTION_CAP = 0.24F;
    private static final float RAGE_BONUS_PER_STEP = 0.01F;
    private static final int RAGE_BONUS_STEPS_CAP = 5;
    private static final float RAGE_BONUS_CAP = 0.30F;
    private static final float FROST_BONUS_PER_LEVEL = 0.03F;
    private static final float FROST_BONUS_CAP = 0.18F;
    private static final float DRAGON_FIRE_BONUS_PER_LEVEL = 0.04F;
    private static final float DRAGON_FIRE_BONUS_CAP = 0.24F;
    private static final int GHOST_BASE_SAFE_TICKS = 60;
    private static final int GHOST_MIN_SAFE_TICKS = 20;

    private static final String TAG_SOLAR_CHARGES = "tetra_solar_guard_charges";
    private static final String TAG_SOLAR_NEXT_CHARGE = "tetra_solar_guard_next_charge";
    private static final String TAG_GHOST_LAST_ACTIVITY = "tetra_ghoststeel_last_activity";

    private static final ResourceLocation ICE_AND_FIRE_FROZEN = ResourceLocation.fromNamespaceAndPath("iceandfire", "frozen");

    private static final ItemEffect DARK_FLAME = effect("dark_flame");
    private static final ItemEffect RAGE_SOUL = effect("rage_soul");
    private static final ItemEffect FROST_TOOTH = effect("frost_tooth");
    private static final ItemEffect DRAGON_FIRE = effect("dragon_fire");
    private static final ItemEffect SOLAR_GUARD = effect("solar_guard");
    private static final ItemEffect GHOSTSTEEL = effect("ghoststeel");

    private TetraBlackKnightCompat() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TetraBlackKnightCompat::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(TetraBlackKnightCompat::onPlayerTick);
    }

    private static ItemEffect effect(String name) {
        return ItemEffect.get(CreateDelightCore.MODID + ":" + name);
    }

    /** 4 个护甲栏上该效果等级之和。 */
    private static int armorEffectLevel(LivingEntity entity, ItemEffect effect) {
        int total = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof IModularItem item) {
                total += item.getEffectLevel(stack, effect);
            }
        }
        return total;
    }

    /** 主手/副手较高的该效果等级。 */
    private static int heldEffectLevel(LivingEntity entity, ItemEffect effect) {
        int main = effectLevel(entity.getMainHandItem(), effect);
        int off = effectLevel(entity.getOffhandItem(), effect);
        return Math.max(main, off);
    }

    private static int effectLevel(ItemStack stack, ItemEffect effect) {
        return stack.getItem() instanceof IModularItem item ? item.getEffectLevel(stack, effect) : 0;
    }

    private static long gameTime(Player player) {
        return player.level().getGameTime();
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) {
            return;
        }

        // 受击方：熔岩行者免火伤 + 日耀护盾减伤/反伤 + 刷新魂钢脱战计时。
        if (target instanceof Player player) {
            if (player.hasEffect(ModMobEffects.MAGMA_WALKING) && event.getSource().is(DamageTypeTags.IS_FIRE)) {
                event.setCanceled(true);
                return;
            }
            handleDefense(event, player);
        }

        // 攻击方：仅直接近战且主手是 Tetra 模块化物品。
        Entity direct = event.getSource().getDirectEntity();
        Entity causing = event.getSource().getEntity();
        if (causing instanceof Player attacker && direct == attacker && attacker != target) {
            handleAttack(event, attacker, target);
        }
    }

    private static void handleAttack(LivingIncomingDamageEvent event, Player player, LivingEntity target) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IModularItem item)) {
            return;
        }
        CompoundTag data = player.getPersistentData();
        long now = gameTime(player);

        if (armorEffectLevel(player, GHOSTSTEEL) > 0) {
            data.putLong(TAG_GHOST_LAST_ACTIVITY, now);
        }

        int level = item.getEffectLevel(stack, DARK_FLAME);
        if (level > 0) {
            target.igniteForSeconds(Math.min(12, 2 + level));
        }

        level = item.getEffectLevel(stack, RAGE_SOUL);
        if (level > 0) {
            float missingHealth = Math.max(0F, 1F - player.getHealth() / Math.max(1F, player.getMaxHealth()));
            int steps = Math.min(RAGE_BONUS_STEPS_CAP, (int) Math.floor(missingHealth * 10F + 0.0001F));
            float bonus = Math.min(RAGE_BONUS_CAP, steps * level * RAGE_BONUS_PER_STEP);
            if (bonus > 0F) {
                event.setAmount(event.getAmount() * (1F + bonus));
            }
        }

        level = item.getEffectLevel(stack, FROST_TOOTH);
        if (level > 0 && isFrozen(target)) {
            float bonus = Math.min(FROST_BONUS_CAP, level * FROST_BONUS_PER_LEVEL);
            event.setAmount(event.getAmount() * (1F + bonus));
            target.knockback(Math.min(0.6D, level * 0.1D), player.getX() - target.getX(), player.getZ() - target.getZ());
        }

        level = item.getEffectLevel(stack, DRAGON_FIRE);
        if (level > 0) {
            boolean fullyCharged;
            try {
                fullyCharged = player.getAttackStrengthScale(0.5F) >= 0.95F;
            } catch (RuntimeException ignored) {
                fullyCharged = false;
            }
            if (player.isSprinting() || fullyCharged) {
                float bonus = Math.min(DRAGON_FIRE_BONUS_CAP, level * DRAGON_FIRE_BONUS_PER_LEVEL);
                event.setAmount(event.getAmount() * (1F + bonus));
                target.igniteForSeconds(Math.min(12, 4 + level));
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false));
            }
        }
    }

    private static void handleDefense(LivingIncomingDamageEvent event, Player player) {
        CompoundTag data = player.getPersistentData();
        long now = gameTime(player);

        if (armorEffectLevel(player, GHOSTSTEEL) > 0) {
            data.putLong(TAG_GHOST_LAST_ACTIVITY, now);
        }

        int solarLevel = armorEffectLevel(player, SOLAR_GUARD) + heldEffectLevel(player, SOLAR_GUARD);
        if (solarLevel <= 0) {
            return;
        }
        data.putLong(TAG_SOLAR_NEXT_CHARGE, now + SOLAR_RECHARGE_TICKS);

        int charges = data.getInt(TAG_SOLAR_CHARGES);
        if (charges <= 0) {
            return;
        }

        float incoming = event.getAmount();
        float reduction = Math.min(SOLAR_REDUCTION_CAP, solarLevel * SOLAR_REDUCTION_PER_LEVEL);
        float finalDamage = incoming * (1F - reduction);
        event.setAmount(finalDamage);
        data.putInt(TAG_SOLAR_CHARGES, charges - 1);

        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof LivingEntity living && living != player && living.isAlive()) {
            float reflected = Math.min(6F, Math.max(0.5F, (incoming - finalDamage) * 0.75F));
            try {
                living.hurt(player.damageSources().magic(), reflected);
                living.igniteForSeconds(1);
            } catch (RuntimeException exception) {
                CreateDelightCore.LOGGER.debug("Black knight solar guard reflect failed: {}", exception.toString());
            }
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }

        // 熔岩行者：不被点燃、不叠火。
        if (player.hasEffect(ModMobEffects.MAGMA_WALKING)) {
            player.clearFire();
            if (player.isInLava()) {
                player.setRemainingFireTicks(0);
            }
        }

        long now = gameTime(player);
        if (now % 10 != 0) {
            return;
        }
        CompoundTag data = player.getPersistentData();

        // 日耀护盾：每 140 tick 回 1 层，最多 min(3, ceil(等级/2)) 层，有层数时挂显示效果。
        int solarLevel = armorEffectLevel(player, SOLAR_GUARD) + heldEffectLevel(player, SOLAR_GUARD);
        if (solarLevel > 0) {
            int maxCharges = Math.min(SOLAR_MAX_CHARGES, Math.max(1, (solarLevel + 1) / 2));
            int charges = Math.min(maxCharges, data.getInt(TAG_SOLAR_CHARGES));
            long nextCharge = data.getLong(TAG_SOLAR_NEXT_CHARGE);
            if (nextCharge <= 0L) {
                nextCharge = now + SOLAR_RECHARGE_TICKS;
            } else if (charges < maxCharges && now >= nextCharge) {
                charges++;
                nextCharge = now + SOLAR_RECHARGE_TICKS;
            }
            data.putInt(TAG_SOLAR_CHARGES, charges);
            data.putLong(TAG_SOLAR_NEXT_CHARGE, nextCharge);
            if (charges > 0) {
                player.addEffect(new MobEffectInstance(ModMobEffects.SOLAR_GUARD, 30, charges - 1, false, true));
            }
        } else {
            data.putInt(TAG_SOLAR_CHARGES, 0);
            data.putLong(TAG_SOLAR_NEXT_CHARGE, now + SOLAR_RECHARGE_TICKS);
        }

        // 魂钢：挂显示效果；脱战 safeTicks 后给速度 I 并让追自己的怪脱仇恨。
        int ghostLevel = armorEffectLevel(player, GHOSTSTEEL);
        if (ghostLevel <= 0) {
            data.putLong(TAG_GHOST_LAST_ACTIVITY, now);
            return;
        }
        long lastActivity = data.getLong(TAG_GHOST_LAST_ACTIVITY);
        if (lastActivity <= 0L) {
            data.putLong(TAG_GHOST_LAST_ACTIVITY, now);
            return;
        }
        player.addEffect(new MobEffectInstance(ModMobEffects.GHOST, 30, Math.min(2, ghostLevel - 1), false, true));
        int safeTicks = Math.max(GHOST_MIN_SAFE_TICKS, GHOST_BASE_SAFE_TICKS - (ghostLevel - 1) * 5);
        if (now - lastActivity < safeTicks) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, true, false));
        double radius = Math.min(24.0D, 8.0D + ghostLevel * 2.0D);
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius), mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
            mob.setAggressive(false);
        }
    }

    private static boolean isFrozen(LivingEntity target) {
        if (target.getTicksFrozen() > 0) {
            return true;
        }
        return BuiltInRegistries.MOB_EFFECT.getHolder(ICE_AND_FIRE_FROZEN).map(target::hasEffect).orElse(false);
    }
}