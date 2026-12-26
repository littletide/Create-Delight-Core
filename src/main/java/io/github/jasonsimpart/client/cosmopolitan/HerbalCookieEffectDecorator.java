package io.github.jasonsimpart.client.cosmopolitan;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.client.IItemDecorator;

import java.util.Map;

/**
 * 草本曲奇/草本曲奇面团的效果图标（1.21.1 DataComponents 版）。
 * 原 client_scripts/render/herbal_cookie.js 通过 stack.nbt 读取，1.21.1 KubeJS 没有该属性，
 * 图标实际从未绘制；这里直接读取 CUSTOM_DATA 根 CompoundTag 中的 Effects 列表。
 * 写入格式来自 Cosmopolitan HerbalFoodItem.saveMobEffect：
 *   Effects[0] = { EffectId: int(注册表 raw id), "forge:effect_id": "namespace:path", EffectDuration: int }
 * 同时兼容旧数据里的 c:effect_id 与 1..33 原版效果 id 映射。
 */
public final class HerbalCookieEffectDecorator implements IItemDecorator {
    private static final Map<Integer, String> LEGACY_VANILLA_EFFECTS = Map.ofEntries(
            Map.entry(1, "minecraft:speed"),
            Map.entry(2, "minecraft:slowness"),
            Map.entry(3, "minecraft:haste"),
            Map.entry(4, "minecraft:mining_fatigue"),
            Map.entry(5, "minecraft:strength"),
            Map.entry(6, "minecraft:instant_health"),
            Map.entry(7, "minecraft:instant_damage"),
            Map.entry(8, "minecraft:jump_boost"),
            Map.entry(9, "minecraft:nausea"),
            Map.entry(10, "minecraft:regeneration"),
            Map.entry(11, "minecraft:resistance"),
            Map.entry(12, "minecraft:fire_resistance"),
            Map.entry(13, "minecraft:water_breathing"),
            Map.entry(14, "minecraft:invisibility"),
            Map.entry(15, "minecraft:blindness"),
            Map.entry(16, "minecraft:night_vision"),
            Map.entry(17, "minecraft:hunger"),
            Map.entry(18, "minecraft:weakness"),
            Map.entry(19, "minecraft:poison"),
            Map.entry(20, "minecraft:wither"),
            Map.entry(21, "minecraft:health_boost"),
            Map.entry(22, "minecraft:absorption"),
            Map.entry(23, "minecraft:saturation"),
            Map.entry(24, "minecraft:glowing"),
            Map.entry(25, "minecraft:levitation"),
            Map.entry(26, "minecraft:luck"),
            Map.entry(27, "minecraft:unluck"),
            Map.entry(28, "minecraft:slow_falling"),
            Map.entry(29, "minecraft:conduit_power"),
            Map.entry(30, "minecraft:dolphins_grace"),
            Map.entry(31, "minecraft:bad_omen"),
            Map.entry(32, "minecraft:hero_of_the_village"),
            Map.entry(33, "minecraft:darkness")
    );

    @Override
    public boolean render(GuiGraphics guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        ResourceLocation effectId = getEffectId(stack);
        if (effectId == null) {
            return false;
        }
        ResourceLocation icon = ResourceLocation.fromNamespaceAndPath(
                effectId.getNamespace(), "textures/mob_effect/" + effectId.getPath() + ".png");
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(xOffset + 7.0F, yOffset, 200.0F);
        guiGraphics.pose().scale(0.5F, 0.5F, 1.0F);
        guiGraphics.blit(icon, 0, 0, 0.0F, 0.0F, 18, 18, 18, 18);
        guiGraphics.pose().popPose();
        return false;
    }

    private static ResourceLocation getEffectId(ItemStack stack) {
        CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return null;
        }
        CompoundTag root = customData.copyTag();
        if (!root.contains("Effects", Tag.TAG_LIST)) {
            return null;
        }
        ListTag effects = root.getList("Effects", Tag.TAG_COMPOUND);
        if (effects.isEmpty()) {
            return null;
        }
        CompoundTag effect = effects.getCompound(0);
        String id = effect.getString("forge:effect_id");
        if (id.isBlank()) {
            id = effect.getString("c:effect_id");
        }
        if (!id.isBlank()) {
            ResourceLocation parsed = ResourceLocation.tryParse(id);
            if (parsed != null) {
                return parsed;
            }
        }
        Tag rawId = effect.get("EffectId");
        if (rawId instanceof NumericTag numeric) {
            int legacyId = numeric.getAsInt();
            String legacy = LEGACY_VANILLA_EFFECTS.get(legacyId);
            if (legacy != null) {
                return ResourceLocation.parse(legacy);
            }
            var mobEffect = BuiltInRegistries.MOB_EFFECT.byId(legacyId);
            if (mobEffect != null) {
                return BuiltInRegistries.MOB_EFFECT.getKey(mobEffect);
            }
        }
        return null;
    }
}