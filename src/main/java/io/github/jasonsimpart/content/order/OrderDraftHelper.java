package io.github.jasonsimpart.content.order;

import io.github.jasonsimpart.content.order.data.OrderDataManager;
import io.github.jasonsimpart.content.order.data.OrderDraftSealData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;

import java.util.ArrayList;
import java.util.List;

/** 订单草稿（unopened_order）的印章/条款/种子与开单逻辑，移植自 global.Order。 */
public final class OrderDraftHelper {
    public static final String DRAFT_TAG = "OrderDraft";
    public static final String UNOPENED_ORDER_ID = "createdelightcore:unopened_order";
    public static final String ORDER_SEAL_ID = "createdelightcore:order_seal";
    public static final String ORDER_CLAUSE_ID = "createdelightcore:order_clause";
    public static final String ORDER_ID = "createdelightcore:order";
    private static final long SEED_MODULUS = 4294967296L;

    private OrderDraftHelper() {
    }

    public static boolean isItem(ItemStack stack, String itemId) {
        return stack != null && !stack.isEmpty()
                && itemId.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    public static CompoundTag getDraftTag(ItemStack stack) {
        CompoundTag root = OrderInfo.customTagOf(stack);
        return root.contains(DRAFT_TAG, Tag.TAG_COMPOUND)
                ? root.getCompound(DRAFT_TAG).copy() : new CompoundTag();
    }

    public static void writeDraftTag(ItemStack stack, CompoundTag draft) {
        OrderInfo.updateCustomTag(stack, root -> {
            root.put(DRAFT_TAG, draft.copy());
            // 保留 CUSTOM_DATA 组件（即使原组件为空，put 后也会生成）
        });
    }

    public static String getClauseKey(ItemStack stack) {
        if (!isItem(stack, ORDER_CLAUSE_ID)) {
            return null;
        }
        return OrderNbt.optString(OrderInfo.customTagOf(stack), "OrderClause");
    }

    public static String getClauseKeyFromTag(CompoundTag customTag) {
        return OrderNbt.optString(customTag, "OrderClause");
    }

    public static boolean validateDraftClause(CompoundTag draft, String clauseKey) {
        OrderRules.ClauseDef clause = OrderRules.clause(clauseKey);
        if (clause == null) {
            return false; // 调用方通过 validateDraftClauseReason 获取具体原因
        }
        return validateDraftClauseReason(draft, clauseKey) == null;
    }

    /** 返回 null 表示通过；否则返回 unknown/duplicate/slots/incompatible/grade。 */
    public static String validateDraftClauseReason(CompoundTag draft, String clauseKey) {
        OrderRules.ClauseDef clause = OrderRules.clause(clauseKey);
        if (clause == null) {
            return "unknown";
        }
        List<String> existing = OrderNbt.stringList(draft, "Clauses");
        if (existing.contains(clauseKey)) {
            return "duplicate";
        }
        if (existing.size() >= 2) {
            return "slots";
        }
        if (clause.exclusive() && !existing.isEmpty()) {
            return "incompatible";
        }
        int minGrade = clause.minGrade() == null ? 1 : clause.minGrade();
        int maxGrade = clause.maxGrade() == null ? 6 : clause.maxGrade();
        for (String otherKey : existing) {
            OrderRules.ClauseDef other = OrderRules.clause(otherKey);
            if (other == null) {
                continue;
            }
            if (other.exclusive() || other.category().equals(clause.category())) {
                return "incompatible";
            }
            minGrade = Math.max(minGrade, other.minGrade() == null ? 1 : other.minGrade());
            maxGrade = Math.min(maxGrade, other.maxGrade() == null ? 6 : other.maxGrade());
        }
        if (minGrade > maxGrade) {
            return "grade";
        }
        Double rawGrade = OrderNbt.optNumber(draft, "Grade");
        int draftGrade = rawGrade == null ? 0 : (int) Math.round(rawGrade);
        if (draftGrade > 0 && (draftGrade < minGrade || draftGrade > maxGrade)) {
            return "grade";
        }
        if (existing.size() + 1 > 1 && maxGrade <= 2) {
            return "slots";
        }
        return null;
    }

    public static boolean applyDraftClause(ItemStack orderStack, ItemStack clauseStack) {
        if (!isItem(orderStack, UNOPENED_ORDER_ID)) {
            return false;
        }
        String clauseKey = getClauseKey(clauseStack);
        if (clauseKey == null) {
            return false;
        }
        CompoundTag draft = getDraftTag(orderStack);
        if (validateDraftClauseReason(draft, clauseKey) != null) {
            return false;
        }
        List<String> clauses = new ArrayList<>(OrderNbt.stringList(draft, "Clauses"));
        clauses.add(clauseKey);
        draft.put("Clauses", OrderNbt.stringListTag(clauses));
        clearDraftPreview(draft);
        writeDraftTag(orderStack, draft);
        return true;
    }

    public static boolean applyDraftSeal(ItemStack orderStack, ItemStack sealStack) {
        if (!isItem(orderStack, UNOPENED_ORDER_ID) || !isItem(sealStack, ORDER_SEAL_ID)) {
            return false;
        }
        String sealKey = OrderNbt.optString(OrderInfo.customTagOf(sealStack), "OrderSeal");
        if (sealKey == null) {
            return false;
        }
        OrderDraftSealData seal = OrderDataManager.draftSeal(sealKey).orElse(null);
        if (seal == null) {
            return false;
        }
        CompoundTag draft = getDraftTag(orderStack);
        if ("customer".equals(seal.type())) {
            draft.putString("customerSeal", seal.key());
        } else if ("category".equals(seal.type())) {
            draft.putString("categorySeal", seal.key());
        } else {
            return false;
        }
        clearDraftPreview(draft);
        writeDraftTag(orderStack, draft);
        return true;
    }

    public static OrderDraftSpec createSpecFromDraft(CompoundTag draft) {
        if (draft == null) {
            return null;
        }
        String customerSeal = OrderNbt.optString(draft, "customerSeal");
        String categorySeal = OrderNbt.optString(draft, "categorySeal");
        List<String> clauses = OrderNbt.stringList(draft, "Clauses");
        Double rawGrade = OrderNbt.optNumber(draft, "Grade");
        double draftGrade = rawGrade == null ? 0.0D : rawGrade;
        String boardKind = OrderNbt.optString(draft, "BoardKind");
        List<String> requiredCategories = new ArrayList<>(OrderNbt.stringList(draft, "requiredCategories"));
        String requiredCategory = OrderNbt.optString(draft, "requiredCategory");
        if (requiredCategory != null && !requiredCategories.contains(requiredCategory)) {
            requiredCategories.add(requiredCategory);
        }
        double boardMarketMultiplier = OrderNbt.number(draft, "BoardMarketMultiplier", Double.NaN);
        if (customerSeal == null && categorySeal == null && clauses.isEmpty()
                && requiredCategories.isEmpty() && draftGrade <= 0.0D) {
            return null;
        }

        OrderDraftSpec spec = new OrderDraftSpec();
        for (String category : requiredCategories) {
            if (!spec.requiredCategories.contains(category)) {
                spec.requiredCategories.add(category);
            }
        }

        for (OrderDraftSealData seal : OrderDataManager.draftSeals().values()) {
            if ("customer".equals(seal.type()) && seal.key().equals(customerSeal)) {
                spec.merge(seal.spec());
            }
            if ("category".equals(seal.type()) && seal.key().equals(categorySeal)) {
                spec.merge(seal.spec());
            }
        }

        for (String clauseKey : clauses) {
            OrderRules.ClauseDef clause = OrderRules.clause(clauseKey);
            if (clause == null) {
                continue;
            }
            spec.merge(clause.spec());
            if (clause.minGrade() != null) {
                spec.minGrade = Math.max(spec.minGrade == null ? 1 : spec.minGrade, clause.minGrade());
            }
            if (clause.maxGrade() != null) {
                spec.maxGrade = Math.min(spec.maxGrade == null ? 6 : spec.maxGrade, clause.maxGrade());
            }
        }
        if (clauses.size() >= 2) {
            spec.minGrade = Math.max(spec.minGrade == null ? 1 : spec.minGrade, 3);
        }

        int sealCount = (customerSeal != null ? 1 : 0) + (categorySeal != null ? 1 : 0);
        spec.selectionPrecision = sealCount;
        spec.modifiers = new ArrayList<>(clauses);
        if ("adapted".equals(boardKind) && !requiredCategories.isEmpty()) {
            spec.fixedEntries = true;
        }
        if ("opportunity".equals(boardKind) && Double.isFinite(boardMarketMultiplier) && boardMarketMultiplier > 1.0D) {
            spec.marketMultiplierFloor = Math.max(1.0D, Math.min(2.0D, boardMarketMultiplier));
        }
        if (draftGrade > 0.0D) {
            spec.grade = (int) Math.round(draftGrade);
        }
        spec.source = "draft";
        return spec;
    }

    public static boolean clearDraftPreview(CompoundTag draft) {
        if (draft == null) {
            return false;
        }
        boolean changed = draft.contains("PreviewOrder")
                || draft.contains("PreviewAttempt")
                || draft.contains("PreviewSeed")
                || draft.contains("PreviewDataVersion");
        draft.remove("PreviewOrder");
        draft.remove("PreviewAttempt");
        draft.remove("PreviewSeed");
        draft.remove("PreviewDataVersion");
        if (changed) {
            draft.remove("GenerationSeed");
            draft.remove("GenerationIndex");
        }
        return changed;
    }

    public static boolean resetDraftDirections(ItemStack orderStack) {
        if (!isItem(orderStack, UNOPENED_ORDER_ID)) {
            return false;
        }
        CompoundTag root = OrderInfo.customTagOf(orderStack);
        if (!root.contains(DRAFT_TAG, Tag.TAG_COMPOUND)) {
            return false;
        }
        CompoundTag draft = root.getCompound(DRAFT_TAG).copy();
        boolean hasDirection = draft.contains("customerSeal")
                || draft.contains("categorySeal")
                || draft.contains("requiredCategory")
                || !draft.getList("requiredCategories", Tag.TAG_STRING).isEmpty()
                || draft.contains("BoardKind");
        if (!hasDirection) {
            return false;
        }
        draft.remove("customerSeal");
        draft.remove("categorySeal");
        draft.remove("requiredCategory");
        draft.remove("requiredCategories");
        draft.remove("BoardKind");
        draft.remove("BoardMarketMultiplier");
        clearDraftPreview(draft);
        writeDraftTag(orderStack, draft);
        return true;
    }

    public static long normalizeDraftSeed(double value) {
        if (!Double.isFinite(value)) {
            return 0L;
        }
        double number = Math.floor(value) % SEED_MODULUS;
        if (number < 0) {
            number += SEED_MODULUS;
        }
        return (long) number;
    }

    private static long normalizeDraftSeedLong(long value) {
        return value & 0xFFFFFFFFL;
    }

    public static long createDraftSeed(ServerPlayer player) {
        double entropy = Math.floor(player.getRandom().nextFloat() * SEED_MODULUS);
        long time = normalizeDraftSeed(getTimeRewardGameTime(player));
        String ownerText = player.getUUID().toString();
        long owner = 0L;
        for (int index = 0; index < ownerText.length(); index++) {
            owner = (owner * 65599L + ownerText.charAt(index)) & 0xFFFFFFFFL;
        }
        return normalizeDraftSeedLong(
                normalizeDraftSeed(entropy)
                        + normalizeDraftSeedLong(time * 1664525L)
                        + owner);
    }

    public static long getDraftGenerationSeed(CompoundTag draft, int attempt) {
        long base = normalizeDraftSeed(OrderNbt.number(draft, "GenerationSeed", 0.0D));
        long index = normalizeDraftSeed(OrderNbt.number(draft, "GenerationIndex", 0.0D));
        long retry = normalizeDraftSeedLong(attempt);
        return normalizeDraftSeedLong(
                base
                        + normalizeDraftSeedLong(index * 1664525L)
                        + normalizeDraftSeedLong(retry * 1013904223L));
    }

    public static void ensureDraftSeed(ServerPlayer player, CompoundTag draft) {
        if (!draft.contains("GenerationSeed")) {
            draft.putLong("GenerationSeed", createDraftSeed(player));
        } else {
            draft.putLong("GenerationSeed",
                    normalizeDraftSeed(OrderNbt.number(draft, "GenerationSeed", 0.0D)));
        }
        draft.putInt("GenerationIndex",
                (int) Math.max(0L, (long) Math.floor(OrderNbt.number(draft, "GenerationIndex", 0.0D))));
    }

    public static double getTimeRewardGameTime(ServerPlayer player) {
        if (player == null || player.level() == null) {
            return 0.0D;
        }
        double value = player.level().getGameTime();
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    public static CompoundTag generateDraftOrder(ServerPlayer player, CompoundTag draft) {
        OrderDraftSpec spec = createSpecFromDraft(draft);
        for (int attempt = 0; attempt <= 20; attempt++) {
            long seed = getDraftGenerationSeed(draft, attempt);
            CompoundTag order = OrderGenerator.create(player, spec, new OrderGenerator.SeededRandom(seed));
            if (order != null && !order.getList("entries", Tag.TAG_COMPOUND).isEmpty()) {
                return order;
            }
        }
        return null;
    }

    public static ItemStack openDraft(ServerPlayer player, ItemStack draftStack) {
        if (player == null || !isItem(draftStack, UNOPENED_ORDER_ID)) {
            return ItemStack.EMPTY;
        }
        CompoundTag root = OrderInfo.customTagOf(draftStack);
        CompoundTag draft = root.contains(DRAFT_TAG, Tag.TAG_COMPOUND)
                ? root.getCompound(DRAFT_TAG).copy() : new CompoundTag();
        clearDraftPreview(draft);
        ensureDraftSeed(player, draft);
        writeDraftTag(draftStack, draft);

        CompoundTag generatedOrder = generateDraftOrder(player, draft);
        if (generatedOrder == null || generatedOrder.getList("entries", Tag.TAG_COMPOUND).isEmpty()) {
            return ItemStack.EMPTY;
        }
        generatedOrder.putDouble("acceptedGameTime", getTimeRewardGameTime(player));
        generatedOrder.putString("ownerName", player.getGameProfile().getName());
        generatedOrder.putString("ownerUUID", player.getUUID().toString());

        var orderItem = io.github.jasonsimpart.registry.ModItems.ORDER.get();
        if (orderItem == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack orderStack = new ItemStack(orderItem, 1);
        OrderInfo.updateCustomTag(orderStack, tag -> tag.put(OrderInfo.ORDER_INFO_TAG, generatedOrder.copy()));

        draftStack.shrink(1);
        if (!draftStack.isEmpty()) {
            long nextIndex = Math.max(0L, (long) Math.floor(OrderNbt.number(draft, "GenerationIndex", 0.0D))) + 1L;
            draft.putInt("GenerationIndex", (int) nextIndex);
            writeDraftTag(draftStack, draft);
        }
        if (!player.getInventory().add(orderStack)) {
            player.drop(orderStack, false);
        }
        player.containerMenu.broadcastChanges();
        return orderStack;
    }
}