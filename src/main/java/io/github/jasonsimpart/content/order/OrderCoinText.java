package io.github.jasonsimpart.content.order;

import io.github.lightman314.lightmanscurrency.api.money.value.MoneyValue;
import io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 1.20.1 MoneyUtil.convertBaseValueToString 的 Java 版。
 * 字体与空格格式与 KJS 版保持一致（createdelightcore:coin_font，数量与字形之间无空格）。
 */
public final class OrderCoinText {
    private static final ResourceLocation COIN_FONT = ResourceLocation.fromNamespaceAndPath("createdelightcore", "coin_font");

    private OrderCoinText() {
    }

    public static MutableComponent formatBaseValue(double values) {
        MutableComponent component = Component.empty();
        if (values > 0) {
            MoneyValue money = CoinValue.fromNumber("main", (long) Math.max(0, values));
            List<ItemStack> coins = money instanceof CoinValue coinValue ? coinValue.getAsItemList() : List.of();
            for (ItemStack coin : coins) {
                String glyph = switch (BuiltInRegistries.ITEM.getKey(coin.getItem()).toString()) {
                    case "createdelightcore:iron_coin" -> "\uAA01";
                    case "createdelightcore:copper_coin" -> "\uAA02";
                    case "createdelightcore:gold_coin" -> "\uAA03";
                    case "createdelightcore:emerald_coin" -> "\uAA04";
                    case "createdelightcore:netherite_coin" -> "\uAA05";
                    default -> null;
                };
                if (glyph == null) {
                    continue;
                }
                component.append(Component.literal(Integer.toString(coin.getCount())));
                component.append(Component.literal("§f" + glyph + "§r")
                        .withStyle(style -> style.withFont(COIN_FONT)));
                component.append(Component.literal(" "));
            }
        } else {
            return Component.literal("§f\uAA01§r").withStyle(style -> style.withFont(COIN_FONT));
        }
        return component;
    }
}