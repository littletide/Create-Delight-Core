package io.github.jasonsimpart.compat.tetra;

import io.github.jasonsimpart.CreateDelightCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import se.mickelus.tetra.effect.ItemEffect;
import se.mickelus.tetra.items.modular.IModularItem;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side pack effects, loaded only when Tetra is present.
 * 对应原 server_scripts/mods/tetra/effects.js（2026-12-26 迁入 Java）。
 */
public final class TetraCombatCompat {
    private static final ItemEffect OVERWHELM = effect("overwhelm");
    private static final ItemEffect FROZEN = effect("frozen");
    private static final ItemEffect IRRADIATION = effect("irradiation");
    private static final ItemEffect LIFE_DRAIN = effect("life_drain");
    private static final ItemEffect FORSTALL = effect("forstall");
    private static final ItemEffect FIBER_PROLIFERATION = effect("fiber_proliferation");
    private static final ItemEffect ICE_RESTRAINT = effect("ice_dragon_restraint");
    private static final ItemEffect FIRE_RESTRAINT = effect("fire_dragon_restraint");
    private static final ItemEffect LIGHTNING_RESTRAINT = effect("lightning_dragon_restraint");
    private static final ResourceLocation RADIATION_STATUS = ResourceLocation.fromNamespaceAndPath("alexscaves", "irradiated");
    private static final ResourceLocation VILLAGER_TYPE = ResourceLocation.fromNamespaceAndPath("minecraft", "villager");
    private static final ResourceLocation DRAGON_SINEW = ResourceLocation.fromNamespaceAndPath("tetra", "dragon_sinew");
    private static final ResourceLocation FORSTALL_SOUND = ResourceLocation.fromNamespaceAndPath("minecraft", "block.chain.place");
    private static final Map<UUID, Double> forstallCooldowns = new HashMap<>();

    private TetraCombatCompat() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TetraCombatCompat::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(TetraCombatCompat::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(TetraCombatCompat::onDrops);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IModularItem item) || stack.isEmpty()) {
            return;
        }

        // 压制：按目标当前生命百分比追加伤害（对间接伤害不生效）
        if (!event.getSource().isDirect() && hasEffect(item, stack, OVERWHELM)) {
            int level = item.getEffectLevel(stack, OVERWHELM);
            event.setAmount(event.getAmount() + (event.getEntity().getHealth() * level) / 100.0F);
        }

        // 龙类压制：对对应属性的龙追加伤害（没有间接伤害限制）
        ResourceLocation target = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if ("iceandfire".equals(target.getNamespace())) {
            ItemEffect restraint = switch (target.getPath()) {
                case "ice_dragon" -> ICE_RESTRAINT;
                case "fire_dragon" -> FIRE_RESTRAINT;
                case "lightning_dragon" -> LIGHTNING_RESTRAINT;
                default -> null;
            };
            if (restraint != null && hasEffect(item, stack, restraint)) {
                event.setAmount(event.getAmount() + item.getEffectLevel(stack, restraint));
            }
        }

        // 生命汲取：按最终伤害（此时尚未乘延缓倍率）比例回复
        if (hasEffect(item, stack, LIFE_DRAIN)) {
            player.heal((item.getEffectLevel(stack, LIFE_DRAIN) / 100.0F) * event.getAmount());
        }

        // 冻结：命中时按效果等级设置目标冻结 ticks（level * 20）
        if (hasEffect(item, stack, FROZEN)) {
            int frozenTicks = item.getEffectLevel(stack, FROZEN) * 20;
            if (frozenTicks > 0) {
                event.getEntity().setTicksFrozen(frozenTicks);
            }
        }

        // 延缓：冷却结束后的第一击按等级倍率结算，随后重新进入冷却
        if (hasEffect(item, stack, FORSTALL)) {
            UUID uuid = player.getUUID();
            Double cooldown = forstallCooldowns.get(uuid);
            if (cooldown == null || cooldown <= 0.0D) {
                event.setAmount(event.getAmount() * item.getEffectLevel(stack, FORSTALL));
            }
            forstallCooldowns.put(uuid, item.getEffectEfficiency(stack, FORSTALL) * 20.0D);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        // 延缓冷却递减；冷却归零时给自己播一声提示音
        if (!forstallCooldowns.isEmpty()) {
            Double count = forstallCooldowns.get(player.getUUID());
            if (count != null) {
                if (count <= 1.0D) {
                    forstallCooldowns.remove(player.getUUID());
                    if (player instanceof ServerPlayer serverPlayer) {
                        BuiltInRegistries.SOUND_EVENT.getHolder(FORSTALL_SOUND).ifPresent(holder -> {
                            SoundEvent sound = holder.value();
                            serverPlayer.playNotifySound(sound, SoundSource.PLAYERS, 1.0F, 1.0F);
                        });
                    }
                } else {
                    forstallCooldowns.put(player.getUUID(), count - 1.0D);
                }
            }
        }
        // 辐照：主手持有期间每 30 秒给自身叠 alexscaves:irradiated（时长累加 efficiency）
        if (player.level().getGameTime() % 600 != 0) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IModularItem item)) {
            return;
        }
        if (hasEffect(item, stack, IRRADIATION)) {
            BuiltInRegistries.MOB_EFFECT.getHolder(RADIATION_STATUS).ifPresent(status -> {
                MobEffectInstance previous = player.getEffect(status);
                int duration = (int) Math.round(item.getEffectEfficiency(stack, IRRADIATION))
                        + (previous == null ? 0 : previous.getDuration());
                // 旧效果用等级作为零基 amplifier，不额外减一。
                player.addEffect(new MobEffectInstance(status, duration, item.getEffectLevel(stack, IRRADIATION), true, true));
            });
        }
    }

    private static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (!VILLAGER_TYPE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()))) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof Player player)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IModularItem item) || stack.isEmpty()) {
            return;
        }
        if (!hasEffect(item, stack, FIBER_PROLIFERATION)) {
            return;
        }
        float efficiency = item.getEffectEfficiency(stack, FIBER_PROLIFERATION);
        if (efficiency <= 0.0F) {
            return;
        }
        int level = item.getEffectLevel(stack, FIBER_PROLIFERATION);
        Item sinew = BuiltInRegistries.ITEM.get(DRAGON_SINEW);
        if (sinew == Items.AIR) {
            return;
        }
        float chance = level / 100.0F;
        if (chance < 1.0F && event.getEntity().getRandom().nextFloat() >= chance) {
            return;
        }
        ItemStack drop = new ItemStack(sinew, Math.max(1, (int) efficiency));
        ItemEntity itemEntity = new ItemEntity(event.getEntity().level(),
                event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ(), drop);
        itemEntity.setPickUpDelay(10);
        event.getDrops().add(itemEntity);
    }

    public static int greedyLevel(ItemStack stack) {
        return stack.getItem() instanceof IModularItem item ? item.getEffectLevel(stack, effect("greedy")) : 0;
    }

    private static boolean hasEffect(IModularItem item, ItemStack stack, ItemEffect effect) {
        return effect != null && item.getEffects(stack).contains(effect);
    }

    private static ItemEffect effect(String name) {
        return ItemEffect.get(CreateDelightCore.MODID + ":" + name);
    }
}