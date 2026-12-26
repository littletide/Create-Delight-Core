package io.github.jasonsimpart.content.order;

import io.github.jasonsimpart.network.SyncOrderMarketPayload;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 服务端 KJS {@code ported_cdr/custom/system.js} 的 Java 版：
 * 登录/定时同步订单市场饱和度与声望，以及 unopened_order / 印章 / 条款 / 声望凭证的右键交互。
 */
public final class OrderSyncEvents {
    private OrderSyncEvents() {
    }

    public static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OrderSyncEvents::onPlayerLoggedIn);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OrderSyncEvents::onPlayerTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OrderSyncEvents::onRightClickItem);
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            OrderReputationManager.ensureCertificate(player);
            syncOrderMarketSaturation(player);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide) {
            return;
        }
        if (player.level().getGameTime() % 200L != 0L) {
            return;
        }
        syncOrderMarketSaturation(player);
    }

    public static void syncOrderMarketSaturation(ServerPlayer player) {
        if (player == null) {
            return;
        }
        String raw = OrderPlayerData.getMarketSaturationRaw(player);
        long day = OrderMarketState.getDay(player);
        int reputationLevel;
        try {
            reputationLevel = OrderPlayerData.getReputationLevel(player);
        } catch (RuntimeException exception) {
            reputationLevel = -1;
        }
        PacketDistributor.sendToPlayer(player, new SyncOrderMarketPayload(
                raw == null ? "" : raw,
                day,
                player.getUUID().toString(),
                reputationLevel));
    }

    private static void cancel(PlayerInteractEvent.RightClickItem event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
    }

    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (event.getLevel().isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        InteractionHand hand = event.getHand();
        ItemStack stack = player.getItemInHand(hand);
        if (OrderDraftHelper.isItem(stack, OrderDraftHelper.UNOPENED_ORDER_ID)) {
            handleUnopenedOrder(event, serverPlayer, hand, stack);
        } else if (OrderDraftHelper.isItem(stack, OrderDraftHelper.ORDER_SEAL_ID)) {
            handleSeal(event, serverPlayer, hand, stack);
        } else if (OrderDraftHelper.isItem(stack, OrderDraftHelper.ORDER_CLAUSE_ID)) {
            handleClause(event, serverPlayer, hand, stack);
        } else if (OrderReputationManager.isCertificate(stack)) {
            handleCertificate(event, serverPlayer, hand, stack);
        }
    }

    private static void handleUnopenedOrder(PlayerInteractEvent.RightClickItem event, ServerPlayer player,
                                            InteractionHand hand, ItemStack draftStack) {
        ItemStack otherStack = hand == InteractionHand.MAIN_HAND
                ? player.getOffhandItem() : player.getMainHandItem();
        if (hand != InteractionHand.MAIN_HAND
                && (OrderDraftHelper.isItem(otherStack, OrderDraftHelper.ORDER_SEAL_ID)
                || OrderDraftHelper.isItem(otherStack, OrderDraftHelper.ORDER_CLAUSE_ID))) {
            return;
        }
        if (player.isShiftKeyDown() && otherStack.isEmpty()) {
            if (OrderDraftHelper.resetDraftDirections(draftStack)) {
                player.sendSystemMessage(Component.translatable(
                        "message.createdelight.order_draft_directions_cleared"));
            } else {
                player.sendSystemMessage(Component.translatable(
                        "message.createdelight.order_draft_direction_clear_failed"));
            }
            cancel(event);
            return;
        }
        if (OrderDraftHelper.isItem(otherStack, OrderDraftHelper.ORDER_SEAL_ID)) {
            if (!OrderDraftHelper.applyDraftSeal(draftStack, otherStack)) {
                player.sendSystemMessage(Component.translatable(
                        "message.createdelight.order_draft_material_failed"));
                cancel(event);
                return;
            }
            if (!player.isCreative()) {
                otherStack.shrink(1);
            }
            player.sendSystemMessage(Component.translatable(
                    "message.createdelight.order_draft_sealed"));
            cancel(event);
            return;
        }
        if (OrderDraftHelper.isItem(otherStack, OrderDraftHelper.ORDER_CLAUSE_ID)) {
            if (!OrderDraftHelper.applyDraftClause(draftStack, otherStack)) {
                player.sendSystemMessage(Component.translatable(
                        "message.createdelight.order_draft_clause_failed"));
                cancel(event);
                return;
            }
            if (!player.isCreative()) {
                otherStack.shrink(1);
            }
            player.sendSystemMessage(Component.translatable(
                    "message.createdelight.order_draft_clause_applied"));
            cancel(event);
            return;
        }
        OrderDraftHelper.openDraft(player, draftStack);
        cancel(event);
    }

    private static void handleSeal(PlayerInteractEvent.RightClickItem event, ServerPlayer player,
                                   InteractionHand hand, ItemStack sealStack) {
        ItemStack draftStack = hand == InteractionHand.MAIN_HAND
                ? player.getOffhandItem() : player.getMainHandItem();
        if (!OrderDraftHelper.isItem(draftStack, OrderDraftHelper.UNOPENED_ORDER_ID)) {
            return;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!OrderDraftHelper.applyDraftSeal(draftStack, sealStack)) {
            player.sendSystemMessage(Component.translatable(
                    "message.createdelight.order_draft_material_failed"));
            cancel(event);
            return;
        }
        if (!player.isCreative()) {
            sealStack.shrink(1);
        }
        player.sendSystemMessage(Component.translatable(
                "message.createdelight.order_draft_sealed"));
        cancel(event);
    }

    private static void handleClause(PlayerInteractEvent.RightClickItem event, ServerPlayer player,
                                     InteractionHand hand, ItemStack clauseStack) {
        ItemStack draftStack = hand == InteractionHand.MAIN_HAND
                ? player.getOffhandItem() : player.getMainHandItem();
        if (!OrderDraftHelper.isItem(draftStack, OrderDraftHelper.UNOPENED_ORDER_ID)) {
            return;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!OrderDraftHelper.applyDraftClause(draftStack, clauseStack)) {
            player.sendSystemMessage(Component.translatable(
                    "message.createdelight.order_draft_clause_failed"));
            cancel(event);
            return;
        }
        if (!player.isCreative()) {
            clauseStack.shrink(1);
        }
        player.sendSystemMessage(Component.translatable(
                "message.createdelight.order_draft_clause_applied"));
        cancel(event);
    }

    private static void handleCertificate(PlayerInteractEvent.RightClickItem event, ServerPlayer player,
                                          InteractionHand hand, ItemStack certificate) {
        if (!OrderReputationManager.isOwnedCertificate(player, certificate)) {
            CompoundTag root = OrderInfo.customTagOf(certificate);
            boolean hasOwner = root.contains("OrderCertificateOwner", Tag.TAG_STRING)
                    && !root.getString("OrderCertificateOwner").isBlank();
            int level = OrderPlayerData.getReputationLevel(player);
            if (!hasOwner && level >= 2) {
                certificate.set(DataComponents.CUSTOM_DATA,
                        CustomData.of(OrderReputationManager.createCertificateNbt(player)));
                OrderPlayerData.markCertificateIssued(player);
                player.getInventory().setChanged();
                player.sendSystemMessage(Component.translatable(
                        "message.createdelight.order_reputation_certificate.refreshed", level));
                player.swing(hand);
                cancel(event);
                return;
            }
            player.sendSystemMessage(Component.translatable(
                    "message.createdelight.order_reputation_certificate.not_owner"));
            cancel(event);
            return;
        }
        OrderReputationManager.refreshCertificate(player, certificate);
        player.sendSystemMessage(Component.translatable(
                "message.createdelight.order_reputation_certificate.refreshed",
                OrderPlayerData.getReputationLevel(player)));
        player.swing(hand);
        cancel(event);
    }
}