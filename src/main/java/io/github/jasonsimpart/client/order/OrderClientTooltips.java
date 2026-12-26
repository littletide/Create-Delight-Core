package io.github.jasonsimpart.client.order;

import io.github.jasonsimpart.content.order.OrderCoinText;
import io.github.jasonsimpart.content.order.OrderDraftHelper;
import io.github.jasonsimpart.content.order.OrderGoodsQuality;
import io.github.jasonsimpart.content.order.OrderInfo;
import io.github.jasonsimpart.content.order.OrderMarketState;
import io.github.jasonsimpart.content.order.OrderNbt;
import io.github.jasonsimpart.content.order.OrderRules;
import io.github.jasonsimpart.content.order.data.OrderCustomerData;
import io.github.jasonsimpart.content.order.data.OrderDataManager;
import io.github.jasonsimpart.content.order.data.OrderDraftSealData;
import io.github.jasonsimpart.content.order.data.OrderTypeData;
import io.github.jasonsimpart.network.ClientOrderMarketCache;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** client_scripts/order/order.js 的 Java 迁移：订单/草稿/印章/条款/声望凭证/机器许可 tooltip。 */
public final class OrderClientTooltips {
    private static final String ORDER_ITEM = "createdelightcore:order";
    private static final String UNOPENED_ORDER_ITEM = OrderDraftHelper.UNOPENED_ORDER_ID;
    private static final String SEAL_ITEM = OrderDraftHelper.ORDER_SEAL_ID;
    private static final String CLAUSE_ITEM = OrderDraftHelper.ORDER_CLAUSE_ID;
    private static final String CERTIFICATE_ITEM = "createdelightcore:order_reputation_certificate";
    private static final String TICKET_ITEM = "lightmanscurrency:ticket";

    private OrderClientTooltips() {
    }

    public static void append(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        List<Component> tooltip = event.getToolTip();
        CompoundTag root = OrderInfo.customTagOf(stack);
        boolean shift = Screen.hasShiftDown();
        switch (id) {
            case TICKET_ITEM -> appendGuildVoucher(root, tooltip);
            case ORDER_ITEM -> appendOrder(root, tooltip, shift);
            case UNOPENED_ORDER_ITEM -> appendUnopenedOrder(root, tooltip);
            case SEAL_ITEM -> appendSeal(root, tooltip);
            case CLAUSE_ITEM -> appendClause(root, tooltip);
            case CERTIFICATE_ITEM -> appendCertificate(root, tooltip);
            default -> {
                OrderRules.MachinePermit permit = OrderRules.permitForItem(id);
                if (permit != null) {
                    appendMachinePermit(permit, tooltip);
                }
            }
        }
        appendOrderEntries(stack, tooltip);
    }

    // ---------------------------------------------------------------------
    // 票券 / 订单属性
    // ---------------------------------------------------------------------

    private static void appendGuildVoucher(CompoundTag root, List<Component> tooltip) {
        Double color = OrderNbt.optNumber(root, "TicketColor");
        Double ticketId = OrderNbt.optNumber(root, "TicketID");
        if (color == null || ticketId == null) {
            return;
        }
        if (Math.round(color) != OrderRules.GUILD_VOUCHER_COLOR
                || Math.round(ticketId) != OrderRules.GUILD_VOUCHER_TICKET_ID) {
            return;
        }
        tooltip.add(Component.translatable("item.createdelight.name.guild_voucher")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.createdelight.order.guild_voucher")
                .withStyle(ChatFormatting.GRAY));
    }

    private static void appendOrderEntries(ItemStack stack, List<Component> tooltip) {
        MutableComponent line = Component.empty();
        boolean added = false;
        for (TagKey<Item> tag : stack.getTags().toList()) {
            ResourceLocation location = tag.location();
            if (!location.toString().startsWith("createdelightcore:order")) {
                continue;
            }
            String[] parts = location.getPath().split("/");
            if (parts.length < 2) {
                continue;
            }
            String type = parts[1];
            if (!OrderDataManager.hasOrderType(type)) {
                continue;
            }
            int quality = OrderGoodsQuality.getQuality(stack, type);
            if (quality <= 0) {
                continue;
            }
            line.append(Component.translatable("tooltip.createdelight.order.entries." + type));
            line.append("-");
            line.append(Component.translatable("tooltip.createdelight.order.tier." + quality));
            line.append(" ");
            added = true;
        }
        if (added) {
            tooltip.add(line);
        }
    }

    // ---------------------------------------------------------------------
    // 正式订单
    // ---------------------------------------------------------------------

    private static void appendOrder(CompoundTag root, List<Component> tooltip, boolean shift) {
        if (!root.contains(OrderInfo.ORDER_INFO_TAG, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag info = root.getCompound(OrderInfo.ORDER_INFO_TAG);
        ListTag entries = info.getList("entries", Tag.TAG_COMPOUND);
        String type = info.getString("type");
        OrderCustomerData customer = OrderDataManager.customer(type).orElse(null);
        String rarity = customer == null || customer.rarity().isBlank()
                ? "COMMON" : customer.rarity().toUpperCase(Locale.ROOT);
        int rewardMoney = customer == null ? 0 : customer.rewardMoney();
        String rewardType;
        int rewardCount;
        if (customer == null || customer.reward().isBlank()) {
            rewardType = "createdelightcore:orders/" + type;
            rewardCount = 1;
        } else {
            rewardType = customer.reward();
            rewardCount = customer.rewardCount();
        }
        CompoundTag rewardMultipliers = info.contains("rewardMultipliers", Tag.TAG_COMPOUND)
                ? info.getCompound("rewardMultipliers") : null;
        double giftMultiplier = rewardMultipliers == null ? 1.0D
                : Math.max(0.0D, OrderNbt.number(rewardMultipliers, "gifts", 1.0D));
        long rewardAmount = Math.max(0L, Math.round(rewardCount * (double) entries.size() * giftMultiplier));

        tooltip.add(tr("tooltip.createdelight.order.title",
                tr("tooltip.createdelight.order.customer." + type)));

        CompoundTag generationSpec = info.contains("generationSpec", Tag.TAG_COMPOUND)
                ? info.getCompound("generationSpec") : null;
        double gradeRaw = OrderNbt.number(info, "orderGrade", 0.0D);
        if (gradeRaw == 0.0D && generationSpec != null) {
            gradeRaw = OrderNbt.number(generationSpec, "orderGrade", 1.0D);
        }
        if (gradeRaw == 0.0D) {
            gradeRaw = 1.0D;
        }
        int grade = (int) Math.round(gradeRaw);
        tooltip.add(tr("tooltip.createdelight.order.grade", String.valueOf(grade),
                tr("tooltip.createdelight.order.grade." + grade)).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("rarity." + rarity.toLowerCase(Locale.ROOT))
                .withStyle(style -> style.withColor(rarityColor(rarity))));

        List<String> modifiers;
        if (info.contains("modifiers")) {
            modifiers = OrderNbt.stringList(info, "modifiers");
        } else if (generationSpec != null) {
            modifiers = OrderNbt.stringList(generationSpec, "modifiers");
        } else {
            modifiers = List.of();
        }
        if (!modifiers.isEmpty()) {
            tooltip.add(tr("tooltip.createdelight.order.modifiers.title"));
            for (String modifier : modifiers) {
                tooltip.add(tr("tooltip.createdelight.order.modifiers.entry",
                        tr("tooltip.createdelight.order_clause." + modifier + ".name"))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        tooltip.add(Component.empty());

        tooltip.add(tr("tooltip.createdelight.order.require.title"));
        for (int index = 0; index < entries.size(); index++) {
            CompoundTag entry = entries.getCompound(index);
            String entryId = entry.getString("id");
            double count = OrderNbt.number(entry, "count", 0.0D);
            int minQuality = OrderNbt.intValue(entry, "minQuality", 0);
            OrderTypeData property = OrderDataManager.orderType(entryId).orElse(null);
            if (shift) {
                double baseCount = property == null ? 0.0D : property.baseCount();
                double denominatorBase = Math.max(1.0D, property == null ? 1.0D : property.baseCount());
                double rewardWeight = property == null ? 1.0D : property.rewardWeight();
                if (!Double.isFinite(rewardWeight) || rewardWeight == 0.0D) {
                    rewardWeight = 1.0D;
                }
                String valuePercent = formatFixed(Math.max(0.1D, rewardWeight) * 100.0D, 0);
                tooltip.add(tr("tooltip.createdelight.order.require.entry_shift",
                        tr("tooltip.createdelight.order.entries." + entryId),
                        formatNumber(count, 0),
                        tr("tooltip.createdelight.order.tier." + minQuality),
                        literalGray(formatNumber(baseCount, 0)),
                        literalGray(formatNumber(count / denominatorBase, 2)),
                        literalGray(valuePercent)));
            } else {
                tooltip.add(tr("tooltip.createdelight.order.require.entry",
                        tr("tooltip.createdelight.order.entries." + entryId),
                        formatNumber(count, 0),
                        tr("tooltip.createdelight.order.tier." + minQuality)));
            }
        }
        tooltip.add(Component.empty());

        tooltip.add(tr("tooltip.createdelight.order.reward.title"));
        String rewardPath = rewardType.contains(":")
                ? rewardType.substring(rewardType.indexOf(':') + 1) : "undefined";
        tooltip.add(tr("tooltip.createdelight.order.reward.entry",
                formatNumber(rewardAmount, 0),
                tr("tooltip.createdelight.order.reward." + rewardPath)));

        double baseMoney = calculateMoneyReward(info) * rewardMoney;
        tooltip.add(tr("tooltip.createdelight.order.money.base", OrderCoinText.formatBaseValue(baseMoney)));
        if (shift) {
            int clampedGrade = Math.max(1, Math.min(6, OrderNbt.intValue(info, "orderGrade", 1)));
            double gradeBaseMoney = Math.max(0.0D, OrderRules.grade(clampedGrade).baseMoney());
            tooltip.add(tr("tooltip.createdelight.order.money.grade_base",
                    OrderCoinText.formatBaseValue(gradeBaseMoney)).withStyle(ChatFormatting.DARK_GRAY));
        }
        double reputationMultiplier = rewardMultipliers == null ? 1.0D
                : OrderNbt.number(rewardMultipliers, "reputation", 1.0D);
        if (Math.abs(reputationMultiplier - 1.0D) > 0.001D) {
            tooltip.add(tr("tooltip.createdelight.order.reputation_multiplier",
                    formatFixed(reputationMultiplier * 100.0D, 0)).withStyle(ChatFormatting.GRAY));
        }
        if (Math.abs(giftMultiplier - 1.0D) > 0.001D) {
            tooltip.add(tr("tooltip.createdelight.order.gift_multiplier",
                    formatFixed(giftMultiplier * 100.0D, 0)).withStyle(ChatFormatting.GRAY));
        }

        OrderMarketState.MarketResult marketModifier = ClientOrderMarketCache.getMarketModifier(info);
        TimeRewardModifier timeModifier = getTimeRewardModifier(info, Minecraft.getInstance().level);
        if (OrderNbt.optNumber(info, "acceptedGameTime") != null) {
            if (timeModifier.remainingTicks > 0.0D) {
                tooltip.add(tr("tooltip.createdelight.order.money.time_bonus",
                        formatFixed(timeModifier.multiplier * 100.0D, 0),
                        formatFixed(timeModifier.remainingTicks / 24000.0D, 1))
                        .withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.add(tr("tooltip.createdelight.order.money.time_bonus_expired")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        Double marketFloor = generationSpec == null ? null
                : OrderNbt.optNumber(generationSpec, "marketMultiplierFloor");
        if (marketFloor != null && marketFloor > 1.0D) {
            String gap = generationSpec == null ? null
                    : OrderNbt.optString(generationSpec, "marketGapCategory");
            if (gap != null && !gap.isEmpty()) {
                tooltip.add(tr("tooltip.createdelight.order.money.market_gap",
                        tr("tooltip.createdelight.order.entries." + gap),
                        formatFixed(marketFloor * 100.0D, 0)).withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(tr("tooltip.createdelight.order.money.market_floor",
                        formatFixed(marketFloor * 100.0D, 0)).withStyle(ChatFormatting.GOLD));
            }
        }
        if (marketModifier == null) {
            tooltip.add(tr("tooltip.createdelight.order.market_saturation.delivery_time")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            double currentMoney = baseMoney * marketModifier.multiplier * timeModifier.multiplier;
            tooltip.add(tr("tooltip.createdelight.order.money.current_market",
                    OrderCoinText.formatBaseValue(currentMoney),
                    formatFixed(marketModifier.multiplier * 100.0D, 0)).withStyle(ChatFormatting.GRAY));
            if (marketModifier.saturated) {
                tooltip.add(tr("tooltip.createdelight.order.money.market_capped",
                        formatFixed(marketModifier.rawConsumption * 100.0D, 0))
                        .withStyle(ChatFormatting.DARK_GRAY));
                tooltip.add(tr("tooltip.createdelight.order.money.cross_recovery")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            tooltip.add(tr("tooltip.createdelight.order.money.viewer_estimate")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static ChatFormatting rarityColor(String rarity) {
        try {
            return Rarity.valueOf(rarity).color();
        } catch (RuntimeException ignored) {
            return Rarity.COMMON.color();
        }
    }

    private static MutableComponent literalGray(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

    // ---------------------------------------------------------------------
    // 未开封订单草稿 / 印章 / 条款
    // ---------------------------------------------------------------------

    private static void appendUnopenedOrder(CompoundTag root, List<Component> tooltip) {
        tooltip.add(tr("tooltip.createdelight.order_draft.use"));
        if (!root.contains(OrderDraftHelper.DRAFT_TAG, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag draft = root.getCompound(OrderDraftHelper.DRAFT_TAG);
        tooltip.add(Component.empty());
        tooltip.add(tr("tooltip.createdelight.order_draft.title"));
        int draftGrade = (int) Math.max(0.0D, Math.floor(OrderNbt.number(draft, "Grade", 0.0D)));
        if (draftGrade > 0) {
            tooltip.add(tr("tooltip.createdelight.order_draft.grade", String.valueOf(draftGrade)));
        }
        String customerSeal = OrderNbt.optString(draft, "customerSeal");
        if (customerSeal != null) {
            tooltip.add(tr("tooltip.createdelight.order_draft.customer",
                    tr("tooltip.createdelight.order_draft.seal." + customerSeal)));
        }
        String categorySeal = OrderNbt.optString(draft, "categorySeal");
        if (categorySeal != null) {
            tooltip.add(tr("tooltip.createdelight.order_draft.category",
                    tr("tooltip.createdelight.order_draft.seal." + categorySeal)));
        }
        List<String> requiredCategories = new ArrayList<>(OrderNbt.stringList(draft, "requiredCategories"));
        String requiredCategory = OrderNbt.optString(draft, "requiredCategory");
        if (requiredCategory != null && !requiredCategories.contains(requiredCategory)) {
            requiredCategories.add(requiredCategory);
        }
        for (String category : requiredCategories) {
            tooltip.add(tr("tooltip.createdelight.order_draft.required_category",
                    tr("tooltip.createdelight.order.entries." + category)).withStyle(ChatFormatting.GOLD));
        }
        String boardKind = OrderNbt.optString(draft, "BoardKind");
        if ("adapted".equals(boardKind) && !requiredCategories.isEmpty()) {
            tooltip.add(tr("tooltip.createdelight.order_draft.adapted_fixed").withStyle(ChatFormatting.GREEN));
        }
        Double boardMarketMultiplier = OrderNbt.optNumber(draft, "BoardMarketMultiplier");
        if ("opportunity".equals(boardKind) && boardMarketMultiplier != null && boardMarketMultiplier > 1.0D) {
            tooltip.add(tr("tooltip.createdelight.order_draft.market_floor",
                    formatFixed(boardMarketMultiplier * 100.0D, 0)).withStyle(ChatFormatting.GOLD));
        }
        for (String clauseKey : OrderNbt.stringList(draft, "Clauses")) {
            tooltip.add(tr("tooltip.createdelight.order_draft.clause",
                    tr("tooltip.createdelight.order_clause." + clauseKey + ".name")));
        }
    }

    private static void appendSeal(CompoundTag root, List<Component> tooltip) {
        String sealKey = OrderNbt.optString(root, "OrderSeal");
        OrderDraftSealData seal = sealKey == null ? null : OrderDataManager.draftSeal(sealKey).orElse(null);
        if (seal == null) {
            tooltip.add(tr("tooltip.createdelight.order_seal.empty"));
            return;
        }
        tooltip.add(tr("tooltip.createdelight.order_seal.name",
                tr("tooltip.createdelight.order_draft.seal." + seal.key())));
        tooltip.add(tr("tooltip.createdelight.order_seal.use"));
        tooltip.add(tr("tooltip.createdelight.order_seal." + seal.type()));
    }

    private static void appendClause(CompoundTag root, List<Component> tooltip) {
        String clauseKey = OrderDraftHelper.getClauseKeyFromTag(root);
        OrderRules.ClauseDef clause = OrderRules.clause(clauseKey);
        if (clause == null) {
            tooltip.add(tr("tooltip.createdelight.order_clause.empty"));
            return;
        }
        tooltip.add(tr("tooltip.createdelight.order_clause." + clauseKey + ".name")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(tr("tooltip.createdelight.order_clause." + clauseKey + ".effect"));
        tooltip.add(tr("tooltip.createdelight.order_clause.category",
                tr("tooltip.createdelight.order_clause.category." + clause.category()))
                .withStyle(ChatFormatting.GRAY));
        if (clause.minGrade() != null) {
            tooltip.add(tr("tooltip.createdelight.order_clause.min_grade", String.valueOf(clause.minGrade()))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        if (clause.maxGrade() != null) {
            tooltip.add(tr("tooltip.createdelight.order_clause.max_grade", String.valueOf(clause.maxGrade()))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        String returnReason = OrderNbt.optString(root, "ClauseReturnReason");
        if (returnReason != null) {
            tooltip.add(tr("tooltip.createdelight.order_clause.return_reason",
                    tr("tooltip.createdelight.order_clause.return_reason." + returnReason))
                    .withStyle(ChatFormatting.DARK_GREEN));
        } else if (!"newcomer".equals(clauseKey)) {
            tooltip.add(tr("tooltip.createdelight.order_clause.return_source")
                    .withStyle(ChatFormatting.DARK_GREEN));
        }
        tooltip.add(tr("tooltip.createdelight.order_clause.use").withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---------------------------------------------------------------------
    // 声望凭证 / 机器许可
    // ---------------------------------------------------------------------

    private static void appendCertificate(CompoundTag root, List<Component> tooltip) {
        boolean hasLevel = root.contains("OrderReputationLevel");
        int level = hasLevel ? Math.max(0, root.getInt("OrderReputationLevel")) : 0;
        boolean hasPermits = root.contains("OrderMachinePermits");
        CompoundTag permits = hasPermits ? root.getCompound("OrderMachinePermits") : null;
        boolean hasOwner = root.contains("OrderCertificateOwner");
        if (permits != null && !hasLevel && !hasOwner) {
            tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.required_permits")
                    .withStyle(ChatFormatting.GRAY));
            for (OrderRules.MachinePermit permit : OrderRules.MACHINE_PERMITS) {
                if (permits.getBoolean(permit.key())) {
                    tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.permit",
                            tr(permit.nameKey())).withStyle(ChatFormatting.GREEN));
                }
            }
            tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.keep")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        Double reputationLevel = ClientOrderMarketCache.getReputationLevel();
        tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.level", String.valueOf(level))
                .withStyle(ChatFormatting.GOLD));
        if (reputationLevel == null) {
            tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.status_waiting")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.actual_level",
                    String.valueOf((long) Math.max(0.0D, Math.floor(reputationLevel))))
                    .withStyle(ChatFormatting.AQUA));
            if (reputationLevel > level) {
                tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.refresh_needed")
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        if (level < 2 || permits == null) {
            tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.unverified")
                    .withStyle(ChatFormatting.RED));
        } else {
            tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.permits")
                    .withStyle(ChatFormatting.GRAY));
            for (OrderRules.MachinePermit permit : OrderRules.MACHINE_PERMITS) {
                if (permits.getBoolean(permit.key())) {
                    tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.permit",
                            tr(permit.nameKey())).withStyle(ChatFormatting.GREEN));
                }
            }
        }
        if (reputationLevel != null) {
            Integer nextLevel = OrderRules.nextPermitLevel((int) Math.floor(reputationLevel));
            if (nextLevel == null) {
                tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.all_unlocked")
                        .withStyle(ChatFormatting.GREEN));
            } else {
                tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.next_level",
                        String.valueOf(nextLevel)).withStyle(ChatFormatting.AQUA));
                for (OrderRules.MachinePermit permit : OrderRules.MACHINE_PERMITS) {
                    if (permit.level() == nextLevel) {
                        tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.next_permit",
                                tr(permit.nameKey())).withStyle(ChatFormatting.GRAY));
                    }
                }
            }
            if (reputationLevel == 4.0D) {
                tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.level4_guide")
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.keep")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(tr("tooltip.createdelight.order_reputation_certificate.refresh")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void appendMachinePermit(OrderRules.MachinePermit permit, List<Component> tooltip) {
        tooltip.add(tr(permit.roleKey()).withStyle(ChatFormatting.GRAY));
        Double reputationLevel = ClientOrderMarketCache.getReputationLevel();
        if (reputationLevel == null) {
            tooltip.add(tr("tooltip.createdelight.order_machine_certificate.required",
                    String.valueOf(permit.level())).withStyle(ChatFormatting.GOLD));
            tooltip.add(tr("tooltip.createdelight.order_machine_certificate.status_waiting")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            String currentLevel = String.valueOf((long) Math.max(0.0D, Math.floor(reputationLevel)));
            String requiredLevel = String.valueOf(permit.level());
            if (reputationLevel >= permit.level()) {
                tooltip.add(tr("tooltip.createdelight.order_machine_certificate.status",
                        currentLevel, requiredLevel).withStyle(ChatFormatting.GREEN));
                tooltip.add(tr("tooltip.createdelight.order_machine_certificate.unlocked")
                        .withStyle(ChatFormatting.GREEN));
            } else {
                tooltip.add(tr("tooltip.createdelight.order_machine_certificate.status",
                        currentLevel, requiredLevel).withStyle(ChatFormatting.RED));
                tooltip.add(tr("tooltip.createdelight.order_machine_certificate.locked")
                        .withStyle(ChatFormatting.RED));
            }
        }
        if (permit.guideKey() != null) {
            tooltip.add(tr(permit.guideKey()).withStyle(ChatFormatting.YELLOW));
        }
        tooltip.add(tr("tooltip.createdelight.order_machine_certificate.borrow")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(tr("tooltip.createdelight.order_machine_certificate.kept")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---------------------------------------------------------------------
    // 数值与文本计算（global.Order 的客户端部分）
    // ---------------------------------------------------------------------

    public record TimeRewardModifier(double multiplier, double bonus, double elapsedTicks,
                                     double remainingTicks, double configuredBonus,
                                     double decayTicks, boolean customPolicy) {
        public static TimeRewardModifier inactive() {
            return new TimeRewardModifier(1.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, false);
        }
    }

    public static double calculateMoneyReward(CompoundTag order) {
        if (order == null) {
            return 0.0D;
        }
        String type = order.getString("type");
        OrderCustomerData origin = OrderDataManager.customer(type).orElse(null);
        if (origin == null) {
            return 0.0D;
        }
        double rarityBonus = OrderRules.rarityMoneyBonus(origin.rarity());
        double chanceBonus = 1.0D / origin.chance();
        double goodsBonus = 0.0D;
        ListTag entries = order.getList("entries", Tag.TAG_COMPOUND);
        for (int index = 0; index < entries.size(); index++) {
            CompoundTag entry = entries.getCompound(index);
            OrderTypeData property = OrderDataManager.orderType(entry.getString("id")).orElse(null);
            if (property == null) {
                continue;
            }
            double qualityMultiplier = 1.0D + 0.2D * (OrderNbt.number(entry, "minQuality", 0.0D) - 1.0D);
            double rewardWeight = property.rewardWeight();
            if (!Double.isFinite(rewardWeight) || rewardWeight == 0.0D) {
                rewardWeight = 1.0D;
            }
            rewardWeight = Math.max(0.1D, rewardWeight);
            goodsBonus += ((qualityMultiplier * OrderNbt.number(entry, "count", 0.0D))
                    / Math.max(1.0D, property.baseCount())) * rewardWeight;
        }
        CompoundTag generationSpec = order.contains("generationSpec", Tag.TAG_COMPOUND)
                ? order.getCompound("generationSpec") : null;
        double gradeRaw = OrderNbt.number(order, "orderGrade", 0.0D);
        if (gradeRaw == 0.0D && generationSpec != null) {
            gradeRaw = OrderNbt.number(generationSpec, "orderGrade", 1.0D);
        }
        if (gradeRaw == 0.0D) {
            gradeRaw = 1.0D;
        }
        int grade = Math.max(1, Math.min(6, (int) Math.round(gradeRaw)));
        double gradeBaseMoney = Math.max(0.0D, OrderRules.grade(grade).baseMoney());
        double multiplier = 1.0D;
        if (order.contains("rewardMultipliers", Tag.TAG_COMPOUND)) {
            multiplier = OrderNbt.number(order.getCompound("rewardMultipliers"), "money", 1.0D);
        }
        if (order.contains("marketSaturation", Tag.TAG_COMPOUND)) {
            double legacyMarket = OrderNbt.number(order.getCompound("marketSaturation"), "multiplier", 0.0D);
            if (legacyMarket > 0.0D) {
                multiplier /= legacyMarket;
            }
        }
        return gradeBaseMoney / Math.max(1.0D, origin.rewardMoney())
                + rarityBonus * chanceBonus * goodsBonus * multiplier;
    }

    public static TimeRewardModifier getTimeRewardModifier(CompoundTag order, ClientLevel level) {
        CompoundTag generationSpec = order != null && order.contains("generationSpec", Tag.TAG_COMPOUND)
                ? order.getCompound("generationSpec") : null;
        Double customBonus = generationSpec == null ? null : OrderNbt.optNumber(generationSpec, "timeRewardBonus");
        Double customDecayTicks = generationSpec == null ? null
                : OrderNbt.optNumber(generationSpec, "timeRewardDecayTicks");
        boolean hasCustomPolicy = customBonus != null && customBonus >= 0.0D
                && customDecayTicks != null && customDecayTicks > 0.0D;
        double initialBonus = hasCustomPolicy
                ? customBonus : Math.max(0.0D, OrderRules.TIME_REWARD_INITIAL_BONUS);
        double decayTicks = hasCustomPolicy
                ? customDecayTicks : Math.max(1.0D, OrderRules.TIME_REWARD_DECAY_TICKS);
        Double acceptedGameTime = order == null ? null : OrderNbt.optNumber(order, "acceptedGameTime");
        double currentGameTime = level == null ? 0.0D : Math.max(0.0D, level.getGameTime());
        if (acceptedGameTime == null || acceptedGameTime < 0.0D || currentGameTime < acceptedGameTime) {
            return new TimeRewardModifier(1.0D, 0.0D, 0.0D, 0.0D, initialBonus, decayTicks, hasCustomPolicy);
        }
        double elapsedTicks = Math.max(0.0D, currentGameTime - acceptedGameTime);
        double remainingRatio = Math.max(0.0D, 1.0D - elapsedTicks / decayTicks);
        double bonus = initialBonus * remainingRatio;
        return new TimeRewardModifier(1.0D + bonus, bonus, elapsedTicks,
                Math.max(0.0D, decayTicks - elapsedTicks), initialBonus, decayTicks, hasCustomPolicy);
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    public static String formatNumber(double value, int digits) {
        if (!Double.isFinite(value)) {
            value = 0.0D;
        }
        return String.format(Locale.ROOT, "%." + Math.max(0, digits) + "f", value);
    }

    private static String formatFixed(double value, int digits) {
        return formatNumber(value, digits);
    }
}