package io.github.jasonsimpart.content.disabled;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 禁用内容规则的匹配入口。
 * <p>1.20.1 移植版每次查询都对全部规则做 stream + 每条规则重建 EnumSet，而世界生成阶段
 * {@link #replacementFor(BlockState, BlockGetter, BlockPos)} 会在每次 getBlockState 热路径上被调用。
 * 这里改成：规则快照按策略预分组（{@code DisabledRule#hasPolicy} 只做位运算），热路径普通 for 循环；
 * 若所有 REPLACE_BLOCK 规则都不依赖方块实体 NBT，则对 BlockState → 替换结果再做一层缓存。</p>
 */
public final class DisabledContentManager {
    private static final int MAX_REPLACEMENT_CACHE_ENTRIES = 8192;
    private static final Object LOCK = new Object();
    private static final List<DisabledRule> RULES = new ArrayList<>();
    private static volatile Snapshot snapshot = Snapshot.EMPTY;

    private DisabledContentManager() {
    }

    public static void clear() {
        synchronized (LOCK) {
            RULES.clear();
            snapshot = Snapshot.EMPTY;
        }
    }

    public static void add(DisabledRule rule) {
        synchronized (LOCK) {
            RULES.add(rule);
            snapshot = null;
        }
    }

    /** DisabledRuleBuilder 在构造规则之后仍会追加策略/替换方块，这里让快照失效，下次查询时重建。 */
    static void markDirty() {
        snapshot = null;
    }

    public static List<DisabledRule> rules() {
        synchronized (LOCK) {
            return List.copyOf(RULES);
        }
    }

    public static boolean shouldHideFromCreative(ItemStack stack) {
        for (DisabledRule rule : current().hideCreativeRules) {
            if (rule.matches(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldBlockUse(ItemStack stack) {
        for (DisabledRule rule : current().blockUseRules) {
            if (rule.matches(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldBlockAttack(ItemStack stack) {
        for (DisabledRule rule : current().blockAttackRules) {
            if (rule.matches(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldBlockEquip(ItemStack stack) {
        for (DisabledRule rule : current().blockEquipRules) {
            if (rule.matches(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldBlockPlace(BlockState state) {
        for (DisabledRule rule : current().blockPlaceRules) {
            if (rule.matches(state, null, null)) {
                return true;
            }
        }
        return false;
    }

    public static BlockState replacementFor(BlockState state) {
        return replacementFor(state, null, null);
    }

    public static BlockState replacementFor(BlockState state, BlockGetter level, BlockPos pos) {
        Snapshot current = current();
        DisabledRule[] rules = current.replaceRules;
        if (rules.length == 0) {
            return state;
        }
        if (current.positionDependentReplace) {
            return computeReplacement(rules, state, level, pos);
        }
        ConcurrentHashMap<BlockState, BlockState> cache = current.replacementCache;
        BlockState cached = cache.get(state);
        if (cached != null) {
            return cached;
        }
        BlockState computed = computeReplacement(rules, state, null, null);
        if (cache.size() < MAX_REPLACEMENT_CACHE_ENTRIES) {
            cache.putIfAbsent(state, computed);
        }
        return computed;
    }

    public static boolean shouldRemoveRecipe(JsonElement recipe) {
        for (DisabledRule rule : current().recipeRules) {
            if (jsonContains(rule, recipe)) {
                return true;
            }
        }
        return false;
    }

    private static Snapshot current() {
        Snapshot current = snapshot;
        if (current != null) {
            return current;
        }
        synchronized (LOCK) {
            current = snapshot;
            if (current == null) {
                current = Snapshot.build(RULES);
                snapshot = current;
            }
            return current;
        }
    }

    private static BlockState computeReplacement(DisabledRule[] rules, BlockState state, BlockGetter level, BlockPos pos) {
        for (DisabledRule rule : rules) {
            if (!rule.matches(state, level, pos)) {
                continue;
            }
            BlockState replacement = rule.replacement();
            return replacement == null ? Blocks.AIR.defaultBlockState() : replacement;
        }
        return state;
    }

    private static boolean jsonContains(DisabledRule rule, JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return false;
        }

        if (element instanceof JsonPrimitive primitive && primitive.isString()) {
            return rule.matchesRecipeString(primitive.getAsString());
        }

        if (element instanceof JsonArray array) {
            for (JsonElement child : array) {
                if (jsonContains(rule, child)) {
                    return true;
                }
            }
            return false;
        }

        if (element instanceof JsonObject object) {
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                if (rule.matchesRecipeString(entry.getKey()) || jsonContains(rule, entry.getValue())) {
                    return true;
                }
            }
        }

        return false;
    }

    private static final class Snapshot {
        private static final Snapshot EMPTY = new Snapshot(
                new DisabledRule[0], new DisabledRule[0], new DisabledRule[0], new DisabledRule[0],
                new DisabledRule[0], new DisabledRule[0], new DisabledRule[0], false);

        private final DisabledRule[] hideCreativeRules;
        private final DisabledRule[] blockUseRules;
        private final DisabledRule[] blockAttackRules;
        private final DisabledRule[] blockEquipRules;
        private final DisabledRule[] blockPlaceRules;
        private final DisabledRule[] replaceRules;
        private final DisabledRule[] recipeRules;
        private final boolean positionDependentReplace;
        private final ConcurrentHashMap<BlockState, BlockState> replacementCache;

        private Snapshot(DisabledRule[] hideCreativeRules, DisabledRule[] blockUseRules,
                         DisabledRule[] blockAttackRules, DisabledRule[] blockEquipRules,
                         DisabledRule[] blockPlaceRules, DisabledRule[] replaceRules,
                         DisabledRule[] recipeRules, boolean positionDependentReplace) {
            this.hideCreativeRules = hideCreativeRules;
            this.blockUseRules = blockUseRules;
            this.blockAttackRules = blockAttackRules;
            this.blockEquipRules = blockEquipRules;
            this.blockPlaceRules = blockPlaceRules;
            this.replaceRules = replaceRules;
            this.recipeRules = recipeRules;
            this.positionDependentReplace = positionDependentReplace;
            this.replacementCache = new ConcurrentHashMap<>();
        }

        private static Snapshot build(List<DisabledRule> rules) {
            List<DisabledRule> hideCreative = new ArrayList<>();
            List<DisabledRule> blockUse = new ArrayList<>();
            List<DisabledRule> blockAttack = new ArrayList<>();
            List<DisabledRule> blockEquip = new ArrayList<>();
            List<DisabledRule> blockPlace = new ArrayList<>();
            List<DisabledRule> replace = new ArrayList<>();
            List<DisabledRule> recipe = new ArrayList<>();

            for (DisabledRule rule : rules) {
                if (rule.hasPolicy(DisablePolicy.HIDE_CREATIVE)) {
                    hideCreative.add(rule);
                }
                if (rule.hasPolicy(DisablePolicy.BLOCK_USE)) {
                    blockUse.add(rule);
                }
                if (rule.hasPolicy(DisablePolicy.BLOCK_ATTACK)) {
                    blockAttack.add(rule);
                }
                if (rule.hasPolicy(DisablePolicy.BLOCK_EQUIP)) {
                    blockEquip.add(rule);
                }
                if (rule.hasPolicy(DisablePolicy.BLOCK_PLACE)) {
                    blockPlace.add(rule);
                }
                if (rule.hasPolicy(DisablePolicy.REPLACE_BLOCK)) {
                    replace.add(rule);
                }
                if (rule.hasPolicy(DisablePolicy.REMOVE_RECIPES)) {
                    recipe.add(rule);
                }
            }

            boolean positionDependent = false;
            for (DisabledRule rule : replace) {
                if (rule.hasPartialNbt()) {
                    positionDependent = true;
                    break;
                }
            }

            return new Snapshot(
                    hideCreative.toArray(new DisabledRule[0]),
                    blockUse.toArray(new DisabledRule[0]),
                    blockAttack.toArray(new DisabledRule[0]),
                    blockEquip.toArray(new DisabledRule[0]),
                    blockPlace.toArray(new DisabledRule[0]),
                    replace.toArray(new DisabledRule[0]),
                    recipe.toArray(new DisabledRule[0]),
                    positionDependent
            );
        }
    }
}