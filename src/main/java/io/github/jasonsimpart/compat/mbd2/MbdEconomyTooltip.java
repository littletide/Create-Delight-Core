package io.github.jasonsimpart.compat.mbd2;

import io.github.jasonsimpart.registry.ModItems;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Rarity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import io.github.jasonsimpart.util.ModIds;

@EventBusSubscriber(modid = "createdelightcore", value = Dist.CLIENT)
public final class MbdEconomyTooltip {
    private MbdEconomyTooltip() {}
    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (!ModList.get().isLoaded(ModIds.MBD2) || !ModList.get().isLoaded(ModIds.LIGHTMANS_CURRENCY)) return;
        var stack = event.getItemStack();
        var lines = event.getToolTip();
        double price = MbdFoodEconomy.price(stack, true);
        if (price > 0) {
            boolean total = Screen.hasShiftDown();
            double amount = price * (total ? stack.getCount() : 1);
            Component money = amount < 1
                    ? Component.literal(String.format(java.util.Locale.ROOT, "%.1f ", amount)).append(MbdFoodEconomy.text(MbdFoodEconomy.money(1)))
                    : MbdFoodEconomy.text(MbdFoodEconomy.money(amount));
            lines.add(Component.translatable(total ? "tooltip.createdelight.total_price" : "tooltip.createdelight.single_price", money));
        }
        if (itemId(stack).equals("createdelightcore:sell_bin")) {
            lines.add(Component.translatable(Screen.hasControlDown() ? "tooltip.createdelight.hold_ctrl" : "tooltip.createdelight.hold_ctrl_to_see_more_info"));
            if (Screen.hasControlDown()) lines.add(Component.translatable("tooltip.createdelight.ctrl_sell_bin", MbdFoodEconomy.text(MbdFoodEconomy.money(1))));
        }
        // 订单/草稿/印章/条款/声望凭证与订单属性 tooltip 已由 Java 版 OrderClientTooltips 接管；
        // 这里只保留食物回收价格与 sell_bin 操作提示。
    }
    private static String itemId(net.minecraft.world.item.ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
