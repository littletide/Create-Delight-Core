package io.github.jasonsimpart.content.order;

import io.github.jasonsimpart.content.order.data.OrderCustomerData;
import io.github.jasonsimpart.content.order.data.OrderDataManager;
import io.github.jasonsimpart.content.order.data.OrderMarketSaturationData;
import io.github.jasonsimpart.content.order.data.OrderTypeData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** global.Order.create / chooseGrade / pickUnderSuppliedCategory 的 Java 移植。 */
public final class OrderGenerator {
    private OrderGenerator() {
    }

    /** KJS createSeededRandom：LCG，state*1664525+1013904223 mod 2^32。 */
    public static final class SeededRandom {
        private long state;

        public SeededRandom(long seed) {
            this.state = seed & 0xFFFFFFFFL;
        }

        public double nextFloat() {
            state = (state * 1664525L + 1013904223L) & 0xFFFFFFFFL;
            return (double) state / 4294967296.0D;
        }

        public double nextFloat(double minimum, double maximum) {
            return minimum + (maximum - minimum) * nextFloat();
        }
    }

    public static CompoundTag create(ServerPlayer player, OrderDraftSpec spec, SeededRandom rng) {
        SeededRandom random = rng == null ? new SeededRandom(System.nanoTime()) : rng;
        int reputationLevel = OrderPlayerData.getReputationLevel(player);
        int grade = chooseGrade(reputationLevel, spec, random);
        OrderRules.GradeProfile gradeProfile = OrderRules.grade(grade);

        CompoundTag order = new CompoundTag();
        ListTag entries = new ListTag();
        order.put("entries", entries);
        order.putInt("orderGrade", grade);
        List<String> modifiers = spec == null ? List.of() : new ArrayList<>(spec.modifiers);
        order.put("modifiers", OrderNbt.stringListTag(modifiers));
        order.putInt("generatedReputationLevel", reputationLevel);
        order.putDouble("acceptedGameTime", OrderDraftHelper.getTimeRewardGameTime(player));
        order.putString("ownerName", player.getGameProfile().getName());
        order.putString("ownerUUID", player.getUUID().toString());

        OrderCustomerData selected = null;
        String selectedKey = null;
        List<String> requiredCategories = new ArrayList<>();
        if (spec != null) {
            for (String category : spec.requiredCategories) {
                if (!requiredCategories.contains(category)) {
                    requiredCategories.add(category);
                }
            }
        }
        String marketGapCategory = null;
        if (spec != null && spec.marketGapSelection) {
            marketGapCategory = pickUnderSuppliedCategory(player, grade, spec, requiredCategories, random);
            if (marketGapCategory != null && !requiredCategories.contains(marketGapCategory)) {
                requiredCategories.add(marketGapCategory);
            }
        }
        for (String category : requiredCategories) {
            if (!OrderDataManager.hasOrderType(category)) {
                return order;
            }
        }

        // 按 chance 加权随机选择客户类型
        List<String> weightedKeys = new ArrayList<>();
        List<OrderCustomerData> weightedCustomers = new ArrayList<>();
        List<Double> weightedWeights = new ArrayList<>();
        double totalWeight = 0.0D;
        for (Map.Entry<String, OrderCustomerData> entry : OrderDataManager.customers().entrySet()) {
            String key = entry.getKey();
            OrderCustomerData customer = entry.getValue();
            if (customer.maxCount() < requiredCategories.size()) {
                continue;
            }
            if (requiredCategories.stream().anyMatch(category -> !customer.entries().containsKey(category))) {
                continue;
            }
            int unlockLevel = OrderRules.customerUnlockLevel(customer.rarity());
            if (reputationLevel < unlockLevel) {
                continue;
            }
            if (OrderRules.customerRarityRank(customer.rarity()) > gradeProfile.maxCustomerRarity()) {
                continue;
            }
            double weight = customer.chance()
                    * (1.0D + Math.max(0, reputationLevel - unlockLevel) * 0.15D);
            weight *= getCustomerWeightMultiplier(key, spec);
            if (weight > 0.0D) {
                weightedKeys.add(key);
                weightedCustomers.add(customer);
                weightedWeights.add(weight);
                totalWeight += weight;
            }
        }

        if (!weightedCustomers.isEmpty()) {
            double roll = random.nextFloat() * totalWeight;
            for (int index = 0; index < weightedCustomers.size(); index++) {
                roll -= weightedWeights.get(index);
                if (roll <= 0.0D) {
                    selected = weightedCustomers.get(index);
                    selectedKey = weightedKeys.get(index);
                    order.putString("type", selectedKey);
                    break;
                }
            }
        }
        if (selected == null) {
            return order;
        }

        // 准备条目权重列表
        List<EntryChoice> entryPool = new ArrayList<>();
        for (Map.Entry<String, OrderCustomerData.EntryData> entry : selected.entries().entrySet()) {
            String key = entry.getKey();
            OrderCustomerData.EntryData value = entry.getValue();
            double weight = value.weight() * getEntryWeightMultiplier(key, spec);
            entryPool.add(new EntryChoice(key, weight, value.minQuality()));
        }

        double countMultiplier = spec != null && spec.countMultiplier != null ? spec.countMultiplier : 1.0D;
        int minQualityBonus = spec != null && spec.minQualityBonus != null ? spec.minQualityBonus : 0;
        double entryCountMultiplier = spec != null && spec.entryCountMultiplier != null ? spec.entryCountMultiplier : 1.0D;
        int profileMinEntries = gradeProfile.minEntries();
        int profileMaxEntries = Math.min(Math.min(gradeProfile.maxEntries(), selected.maxCount()), entryPool.size());
        int targetEntryCount;
        if (spec != null && spec.fixedEntries && !requiredCategories.isEmpty()) {
            targetEntryCount = requiredCategories.size();
        } else {
            int baseEntryCount = (int) Math.floor(random.nextFloat(profileMinEntries, profileMaxEntries + 1.0D));
            targetEntryCount = Math.max(1, (int) Math.round(baseEntryCount * entryCountMultiplier));
            if (spec != null && spec.minEntries != null) {
                targetEntryCount = Math.max(targetEntryCount, Math.round(spec.minEntries));
            }
            if (spec != null && spec.maxEntries != null) {
                targetEntryCount = Math.min(targetEntryCount, Math.round(spec.maxEntries));
            }
            targetEntryCount = Math.max(1, Math.min(targetEntryCount,
                    Math.min(selected.maxCount(), entryPool.size())));
        }

        List<EntryChoice> selectedEntries = new ArrayList<>();
        boolean missingRequiredCategory = false;
        for (String category : requiredCategories) {
            EntryChoice requiredEntry = null;
            for (EntryChoice choice : entryPool) {
                if (choice.key.equals(category)) {
                    requiredEntry = choice;
                    break;
                }
            }
            if (requiredEntry != null) {
                selectedEntries.add(requiredEntry);
            } else {
                missingRequiredCategory = true;
            }
        }
        if (missingRequiredCategory) {
            return order;
        }
        List<EntryChoice> availableEntries = new ArrayList<>();
        for (EntryChoice choice : entryPool) {
            if (!requiredCategories.contains(choice.key)) {
                availableEntries.add(choice);
            }
        }
        targetEntryCount = Math.max(targetEntryCount, selectedEntries.size());
        targetEntryCount = Math.min(targetEntryCount, Math.min(selected.maxCount(), entryPool.size()));
        while (selectedEntries.size() < targetEntryCount && !availableEntries.isEmpty()) {
            double availableWeight = 0.0D;
            for (EntryChoice choice : availableEntries) {
                availableWeight += Math.max(0.0D, choice.weight);
            }
            if (availableWeight <= 0.0D) {
                break;
            }
            double roll = random.nextFloat() * availableWeight;
            EntryChoice chosenEntry = null;
            int chosenIndex = -1;
            for (int index = 0; index < availableEntries.size(); index++) {
                roll -= availableEntries.get(index).weight;
                if (roll <= 0.0D) {
                    chosenEntry = availableEntries.get(index);
                    chosenIndex = index;
                    break;
                }
            }
            if (chosenEntry == null) {
                break;
            }
            selectedEntries.add(chosenEntry);
            availableEntries.remove(chosenIndex);
        }

        double targetTotal = random.nextFloat(gradeProfile.minTotal(), gradeProfile.maxTotal()) * countMultiplier;
        int targetUnits = Math.max(selectedEntries.size(), (int) Math.round(targetTotal / 4.0D));
        double[] allocationWeights = new double[selectedEntries.size()];
        double allocationWeightTotal = 0.0D;
        for (int index = 0; index < selectedEntries.size(); index++) {
            EntryChoice choice = selectedEntries.get(index);
            OrderTypeData property = OrderDataManager.orderType(choice.key).orElse(null);
            int baseCount = property == null ? 16 : property.baseCount();
            double weight = Math.max(1, baseCount) * random.nextFloat(0.8D, 1.2D);
            allocationWeights[index] = weight;
            allocationWeightTotal += weight;
        }

        int remainingUnits = targetUnits;
        for (int index = 0; index < selectedEntries.size(); index++) {
            EntryChoice choice = selectedEntries.get(index);
            int remainingEntries = selectedEntries.size() - index - 1;
            int units = remainingUnits;
            if (remainingEntries > 0) {
                units = Math.max(1, (int) Math.round((targetUnits * allocationWeights[index]) / allocationWeightTotal));
                units = Math.min(units, remainingUnits - remainingEntries);
            }
            remainingUnits -= units;
            CompoundTag entryTag = new CompoundTag();
            entryTag.putString("id", choice.key);
            entryTag.putInt("count", units * 4);
            entryTag.putInt("minQuality", Math.min(3,
                    Math.max(choice.minQuality + gradeProfile.qualityBonus() + minQualityBonus, 1)));
            entries.add(entryTag);
        }

        double moneyMultiplier = spec != null && spec.moneyMultiplier != null ? spec.moneyMultiplier : 1.0D;
        double reputationMultiplier = spec != null && spec.reputationMultiplier != null ? spec.reputationMultiplier : 1.0D;
        double rewardMultiplier = spec != null && spec.rewardMultiplier != null ? spec.rewardMultiplier : 1.0D;

        if (spec != null) {
            CompoundTag generationSpec = new CompoundTag();
            generationSpec.putString("source", spec.source == null ? "direct" : spec.source);
            generationSpec.put("customerGroups", OrderNbt.stringListTag(spec.customerGroups));
            generationSpec.put("categoryGroups", OrderNbt.stringListTag(spec.categoryGroups));
            generationSpec.put("requiredCategories", OrderNbt.stringListTag(requiredCategories));
            generationSpec.putBoolean("fixedEntries", spec.fixedEntries);
            generationSpec.putInt("selectionPrecision", spec.selectionPrecision);
            generationSpec.put("modifiers", OrderNbt.stringListTag(spec.modifiers));
            generationSpec.putInt("orderGrade", grade);
            if (marketGapCategory != null) {
                generationSpec.putString("marketGapCategory", marketGapCategory);
            }
            if (spec.timeRewardBonus != null && Double.isFinite(spec.timeRewardBonus)) {
                generationSpec.putDouble("timeRewardBonus", Math.max(0.0D, spec.timeRewardBonus));
            }
            if (spec.timeRewardDecayTicks != null && Double.isFinite(spec.timeRewardDecayTicks)) {
                generationSpec.putInt("timeRewardDecayTicks",
                        (int) Math.max(1L, Math.round(spec.timeRewardDecayTicks)));
            }
            if (spec.marketMultiplierFloor != null && Double.isFinite(spec.marketMultiplierFloor)) {
                generationSpec.putDouble("marketMultiplierFloor",
                        Math.max(1.0D, Math.min(2.0D, spec.marketMultiplierFloor)));
            }
            order.put("generationSpec", generationSpec);
        }

        if (spec != null || moneyMultiplier != 1.0D || reputationMultiplier != 1.0D || rewardMultiplier != 1.0D) {
            CompoundTag rewardMultipliers = new CompoundTag();
            rewardMultipliers.putDouble("money", moneyMultiplier);
            rewardMultipliers.putDouble("reputation", reputationMultiplier);
            rewardMultipliers.putDouble("gifts", rewardMultiplier);
            order.put("rewardMultipliers", rewardMultipliers);
        }
        return order;
    }

    public static int chooseGrade(int reputationLevel, OrderDraftSpec spec, SeededRandom rng) {
        int minGrade = spec != null && spec.minGrade != null ? Math.max(1, Math.round(spec.minGrade)) : 1;
        int maxGrade = spec != null && spec.maxGrade != null ? Math.min(6, Math.round(spec.maxGrade)) : 6;
        if (spec != null && spec.grade != null) {
            return Math.max(minGrade, Math.min(maxGrade, Math.round(spec.grade)));
        }
        int[][] weights = OrderRules.gradeWeights(reputationLevel);
        List<int[]> filtered = new ArrayList<>();
        int total = 0;
        for (int[] weight : weights) {
            if (weight[0] >= minGrade && weight[0] <= maxGrade) {
                filtered.add(weight);
                total += weight[1];
            }
        }
        if (filtered.isEmpty()) {
            return Math.max(minGrade, Math.min(maxGrade, reputationLevel));
        }
        double random = rng.nextFloat() * total;
        for (int[] weight : filtered) {
            random -= weight[1];
            if (random <= 0.0D) {
                return weight[0];
            }
        }
        return filtered.get(filtered.size() - 1)[0];
    }

    private static double getCustomerWeightMultiplier(String customerKey, OrderDraftSpec spec) {
        if (spec == null) {
            return 1.0D;
        }
        double multiplier = 1.0D;
        List<String> groups = spec.customerGroups;
        if (groups != null && !groups.isEmpty()) {
            boolean matched = false;
            for (String group : groups) {
                String prefix = OrderDataManager.customerGroupPrefix(group);
                if (prefix != null && customerKey.startsWith(prefix)) {
                    matched = true;
                    break;
                }
            }
            multiplier *= matched ? 4.0D : 0.35D;
        }
        Double directBonus = spec.customerWeightBonus.get(customerKey);
        if (directBonus != null) {
            multiplier *= directBonus;
        }
        return multiplier;
    }

    private static double getEntryWeightMultiplier(String entryKey, OrderDraftSpec spec) {
        if (spec == null) {
            return 1.0D;
        }
        double multiplier = 1.0D;
        List<String> groups = spec.categoryGroups;
        if (groups != null && !groups.isEmpty()) {
            double matchedWeight = 0.0D;
            for (String group : groups) {
                Map<String, Double> groupMap = OrderDataManager.categoryGroup(group);
                if (groupMap != null && groupMap.containsKey(entryKey)) {
                    matchedWeight = Math.max(matchedWeight, groupMap.get(entryKey));
                }
            }
            multiplier *= matchedWeight > 0.0D ? matchedWeight : 0.35D;
        }
        Double directBonus = spec.categoryWeightBonus.get(entryKey);
        if (directBonus != null) {
            multiplier *= directBonus;
        }
        return multiplier;
    }

    private static String pickUnderSuppliedCategory(ServerPlayer player, int grade, OrderDraftSpec spec,
                                                    List<String> requiredCategories, SeededRandom rng) {
        int reputationLevel = OrderPlayerData.getReputationLevel(player);
        OrderRules.GradeProfile gradeProfile = OrderRules.grade(grade);
        List<String> required = new ArrayList<>(requiredCategories);
        OrderMarketState.MarketData data = OrderMarketState.read(player).decayed(OrderMarketState.getDay(player));
        Map<String, Candidate> candidates = new LinkedHashMap<>();

        for (Map.Entry<String, OrderCustomerData> entry : OrderDataManager.customers().entrySet()) {
            String customerKey = entry.getKey();
            OrderCustomerData customer = entry.getValue();
            if (customer.maxCount() < required.size() + 1) {
                continue;
            }
            if (required.stream().anyMatch(category -> !customer.entries().containsKey(category))) {
                continue;
            }
            int unlockLevel = OrderRules.customerUnlockLevel(customer.rarity());
            if (reputationLevel < unlockLevel) {
                continue;
            }
            if (OrderRules.customerRarityRank(customer.rarity()) > gradeProfile.maxCustomerRarity()) {
                continue;
            }
            double customerWeight = Math.max(0.0D, customer.chance());
            customerWeight *= 1.0D + Math.max(0, reputationLevel - unlockLevel) * 0.15D;
            customerWeight *= getCustomerWeightMultiplier(customerKey, spec);
            if (customerWeight <= 0.0D) {
                continue;
            }
            for (Map.Entry<String, OrderCustomerData.EntryData> categoryEntry : customer.entries().entrySet()) {
                String category = categoryEntry.getKey();
                if (required.contains(category) || !OrderDataManager.hasOrderType(category)) {
                    continue;
                }
                double entryWeight = Math.max(0.0D, categoryEntry.getValue().weight())
                        * getEntryWeightMultiplier(category, spec);
                if (entryWeight <= 0.0D) {
                    continue;
                }
                Candidate candidate = candidates.computeIfAbsent(category, key -> new Candidate(
                        key, Math.max(0.0D, data.categories().getOrDefault(key, 0.0D))));
                candidate.weight += customerWeight * entryWeight;
            }
        }

        List<Candidate> values = new ArrayList<>(candidates.values());
        if (values.isEmpty()) {
            return null;
        }
        double minimumPressure = Double.POSITIVE_INFINITY;
        for (Candidate candidate : values) {
            minimumPressure = Math.min(minimumPressure, candidate.pressure);
        }
        List<Candidate> scarce = new ArrayList<>();
        for (Candidate candidate : values) {
            if (candidate.pressure <= minimumPressure + 0.05D) {
                scarce.add(candidate);
            }
        }
        double totalWeight = 0.0D;
        for (Candidate candidate : scarce) {
            totalWeight += Math.max(0.0D, candidate.weight);
        }
        if (totalWeight <= 0.0D) {
            return scarce.get(0).key;
        }
        double roll = rng.nextFloat() * totalWeight;
        for (Candidate candidate : scarce) {
            roll -= Math.max(0.0D, candidate.weight);
            if (roll <= 0.0D) {
                return candidate.key;
            }
        }
        return scarce.get(scarce.size() - 1).key;
    }

    private static final class Candidate {
        private final String key;
        private final double pressure;
        private double weight;

        private Candidate(String key, double pressure) {
            this.key = key;
            this.pressure = pressure;
        }
    }

    private static final class EntryChoice {
        private final String key;
        private final double weight;
        private final int minQuality;

        private EntryChoice(String key, double weight, int minQuality) {
            this.key = key;
            this.weight = weight;
            this.minQuality = minQuality;
        }
    }
}