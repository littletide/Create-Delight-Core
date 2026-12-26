package io.github.jasonsimpart.content.order;

import io.github.jasonsimpart.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** 订单商会声望凭证与机器许可（global.Order.reputation 的 Java 迁移部分）。 */
public final class OrderReputationManager {
    public static final String CERTIFICATE_ITEM_ID = "createdelightcore:order_reputation_certificate";

    private OrderReputationManager() {
    }

    public static boolean isCertificate(ItemStack stack) {
        return OrderDraftHelper.isItem(stack, CERTIFICATE_ITEM_ID);
    }

    public static CompoundTag createCertificateNbt(ServerPlayer player) {
        int level = OrderPlayerData.getReputationLevel(player);
        CompoundTag tag = new CompoundTag();
        tag.putInt("OrderReputationLevel", level);
        tag.putString("OrderCertificateOwner", player.getUUID().toString());
        CompoundTag permits = new CompoundTag();
        for (OrderRules.MachinePermit permit : OrderRules.MACHINE_PERMITS) {
            if (level >= permit.level()) {
                permits.putInt(permit.key(), 1);
            }
        }
        tag.put("OrderMachinePermits", permits);
        return tag;
    }

    public static ItemStack createCertificate(ServerPlayer player) {
        var item = ModItems.ORDER_REPUTATION_CERTIFICATE.get();
        if (item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item, 1);
        replaceCustomData(stack, createCertificateNbt(player));
        return stack;
    }

    public static void replaceCustomData(ItemStack stack, CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag.copy()));
    }

    public static boolean isOwnedCertificate(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || !isCertificate(stack)) {
            return false;
        }
        CompoundTag root = OrderInfo.customTagOf(stack);
        return root.contains("OrderCertificateOwner", net.minecraft.nbt.Tag.TAG_STRING)
                && player.getUUID().toString().equals(root.getString("OrderCertificateOwner"));
    }

    public static ItemStack findCertificate(ServerPlayer player) {
        if (player == null) {
            return null;
        }
        var inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            if (isOwnedCertificate(player, stack)) {
                return stack;
            }
        }
        for (ItemStack stack : inventory.armor) {
            if (isOwnedCertificate(player, stack)) {
                return stack;
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (isOwnedCertificate(player, stack)) {
                return stack;
            }
        }
        return null;
    }

    public static boolean refreshCertificate(ServerPlayer player, ItemStack stack) {
        if (!isOwnedCertificate(player, stack)) {
            return false;
        }
        replaceCustomData(stack, createCertificateNbt(player));
        player.getInventory().setChanged();
        return true;
    }

    public static ItemStack ensureCertificate(ServerPlayer player) {
        if (player == null || OrderPlayerData.getReputationLevel(player) < 2) {
            return null;
        }
        ItemStack existing = findCertificate(player);
        if (existing != null) {
            refreshCertificate(player, existing);
            return existing;
        }
        if (OrderPlayerData.isCertificateIssued(player)) {
            return null;
        }
        ItemStack certificate = createCertificate(player);
        if (certificate.isEmpty()) {
            return null;
        }
        if (!player.getInventory().add(certificate)) {
            player.drop(certificate, false);
        }
        player.containerMenu.broadcastChanges();
        OrderPlayerData.markCertificateIssued(player);
        player.sendSystemMessage(Component.translatable(
                "message.createdelight.order_reputation_certificate.issued",
                OrderPlayerData.getReputationLevel(player)));
        return certificate;
    }

    public static void notifyMachineUnlocks(ServerPlayer player, int beforeLevel, int afterLevel) {
        for (OrderRules.MachinePermit permit : OrderRules.MACHINE_PERMITS) {
            if (permit.level() > beforeLevel && permit.level() <= afterLevel) {
                player.sendSystemMessage(Component.translatable(
                        "message.createdelight.order_reputation_certificate.permit_unlocked",
                        permit.level(), Component.translatable(permit.nameKey())));
            }
        }
    }
}