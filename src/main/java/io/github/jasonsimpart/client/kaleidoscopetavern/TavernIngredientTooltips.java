package io.github.jasonsimpart.client.kaleidoscopetavern;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 从 KubeJS client_scripts/tooltip/tavern_base_colors.js 迁入：酒馆调酒原料的基础颜色与品质提示。
 * <p>原脚本用 modifyAll 给全部物品挂动态 tooltip，JEI 烘焙 2.6 万个物品时每次都要进一次 Rhino 回调；
 * 这里改成本地 Java 的 ItemTooltipEvent 监听，过滤条件、插入位置与显示文本保持与原脚本一致。</p>
 */
public final class TavernIngredientTooltips {
    private static final TagKey<Item> COCKTAIL_INGREDIENT = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", "cocktail_ingredient"));
    private static final String INGREDIENT_TAG_ID = "kaleidoscope_tavern:cocktail_ingredient";
    private static final String COLOR_TAG_PREFIX = "kaleidoscope_tavern:cocktail_ingredient_";
    private static final String COLOR_KEY_PREFIX = "color.kaleidoscope_tavern.";
    private static final String QUALITY_KEY = "tooltip.createdelightcore.tavern.quality";
    private static final Set<String> EXCLUDED_NAMESPACES = Set.of(
            "kaleidoscope_tavern", "kaleidoscope_fruit_brew", "kaleidoscope_world_liquor");
    private static final Set<String> EXCLUDED_IDS = Set.of(
            "smc:friends_drink", "smc:ice_tea", "minecraft:potion");

    private TavernIngredientTooltips() {
    }

    public static void append(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !stack.is(COCKTAIL_INGREDIENT)) {
            return;
        }

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (EXCLUDED_NAMESPACES.contains(itemId.getNamespace()) || EXCLUDED_IDS.contains(itemId.toString())) {
            return;
        }

        String color = findColorSuffix(stack);
        if (color == null) {
            return;
        }

        Component colorLine = Component.translatable(COLOR_KEY_PREFIX + "prefix").withStyle(ChatFormatting.GRAY)
                .append(Component.translatable(COLOR_KEY_PREFIX + color).withStyle(colorStyle(color)));

        Component qualityLine = null;
        try {
            Quality quality = QualityUtils.getQuality(stack);
            if (quality != null) {
                // 1.21.1 quality_food：Quality#getType().value().name() 返回品质名称组件。
                qualityLine = Component.translatable(QUALITY_KEY, quality.getType().value().name())
                        .withStyle(ChatFormatting.GRAY);
            }
        } catch (RuntimeException | LinkageError ignored) {
            qualityLine = null;
        }

        List<Component> lines = event.getToolTip();
        if (lines.size() > 1) {
            lines.add(1, colorLine);
        } else {
            lines.add(colorLine);
        }
        if (qualityLine != null) {
            if (lines.size() > 2) {
                lines.add(2, qualityLine);
            } else {
                lines.add(qualityLine);
            }
        }
    }

    /** 单次遍历物品标签，取第一个颜色后缀；没有颜色标签返回 null。 */
    private static String findColorSuffix(ItemStack stack) {
        for (Iterator<TagKey<Item>> iterator = stack.getTags().iterator(); iterator.hasNext(); ) {
            String tagId = iterator.next().location().toString();
            if (tagId.startsWith(COLOR_TAG_PREFIX)) {
                return tagId.substring(COLOR_TAG_PREFIX.length());
            }
        }
        return null;
    }

    private static ChatFormatting colorStyle(String color) {
        try {
            return ChatFormatting.valueOf(color.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownColor) {
            return ChatFormatting.RESET;
        }
    }
}