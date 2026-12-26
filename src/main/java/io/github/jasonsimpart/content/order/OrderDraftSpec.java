package io.github.jasonsimpart.content.order;

import io.github.jasonsimpart.content.order.data.OrderSpecData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** createSpecFromDraft / mergeSpec 的可变规格对象（对应 KJS spec 普通对象）。 */
public final class OrderDraftSpec {
    public List<String> customerGroups = new ArrayList<>();
    public List<String> categoryGroups = new ArrayList<>();
    public List<String> requiredCategories = new ArrayList<>();
    public Map<String, Double> customerWeightBonus = new HashMap<>();
    public Map<String, Double> categoryWeightBonus = new HashMap<>();
    public Double countMultiplier;
    public Double entryCountMultiplier;
    public Double moneyMultiplier;
    public Double reputationMultiplier;
    public Double rewardMultiplier;
    public Double timeRewardBonus;
    public Double timeRewardDecayTicks;
    public Double marketMultiplierFloor;
    public Integer minQualityBonus;
    public Integer minGrade;
    public Integer maxGrade;
    public Integer minEntries;
    public Integer maxEntries;
    public Integer grade;
    public boolean marketGapSelection;
    public boolean fixedEntries;
    public int selectionPrecision;
    public List<String> modifiers = new ArrayList<>();
    public String source = "direct";

    public void merge(OrderSpecData addition) {
        if (addition == null) {
            return;
        }
        if (addition.customerGroups() != null) {
            customerGroups.addAll(addition.customerGroups());
        }
        if (addition.categoryGroups() != null) {
            categoryGroups.addAll(addition.categoryGroups());
        }
        if (addition.requiredCategories() != null) {
            for (String category : addition.requiredCategories()) {
                if (!requiredCategories.contains(category)) {
                    requiredCategories.add(category);
                }
            }
        }
        if (addition.customerWeightBonus() != null) {
            customerWeightBonus.putAll(addition.customerWeightBonus());
        }
        if (addition.categoryWeightBonus() != null) {
            categoryWeightBonus.putAll(addition.categoryWeightBonus());
        }
        if (addition.countMultiplier() != null) {
            countMultiplier = (countMultiplier == null ? 1.0D : countMultiplier) * addition.countMultiplier();
        }
        if (addition.entryCountMultiplier() != null) {
            entryCountMultiplier = (entryCountMultiplier == null ? 1.0D : entryCountMultiplier)
                    * addition.entryCountMultiplier();
        }
        if (addition.minQualityBonus() != null) {
            minQualityBonus = (minQualityBonus == null ? 0 : minQualityBonus) + addition.minQualityBonus();
        }
        if (addition.moneyMultiplier() != null) {
            moneyMultiplier = (moneyMultiplier == null ? 1.0D : moneyMultiplier) * addition.moneyMultiplier();
        }
        if (addition.reputationMultiplier() != null) {
            reputationMultiplier = (reputationMultiplier == null ? 1.0D : reputationMultiplier)
                    * addition.reputationMultiplier();
        }
    }

    public void merge(OrderRules.ClauseSpec addition) {
        if (addition == null) {
            return;
        }
        if (addition.countMultiplier() != null) {
            countMultiplier = (countMultiplier == null ? 1.0D : countMultiplier) * addition.countMultiplier();
        }
        if (addition.entryCountMultiplier() != null) {
            entryCountMultiplier = (entryCountMultiplier == null ? 1.0D : entryCountMultiplier)
                    * addition.entryCountMultiplier();
        }
        if (addition.minQualityBonus() != null) {
            minQualityBonus = (minQualityBonus == null ? 0 : minQualityBonus) + addition.minQualityBonus();
        }
        if (addition.moneyMultiplier() != null) {
            moneyMultiplier = (moneyMultiplier == null ? 1.0D : moneyMultiplier) * addition.moneyMultiplier();
        }
        if (addition.reputationMultiplier() != null) {
            reputationMultiplier = (reputationMultiplier == null ? 1.0D : reputationMultiplier)
                    * addition.reputationMultiplier();
        }
        if (addition.rewardMultiplier() != null) {
            rewardMultiplier = (rewardMultiplier == null ? 1.0D : rewardMultiplier) * addition.rewardMultiplier();
        }
        if (addition.timeRewardBonus() != null) {
            double value = Double.isFinite(addition.timeRewardBonus()) ? Math.max(0.0D, addition.timeRewardBonus()) : 0.0D;
            timeRewardBonus = value;
        }
        if (addition.timeRewardDecayTicks() != null) {
            double value = Double.isFinite(addition.timeRewardDecayTicks()) ? addition.timeRewardDecayTicks() : 1.0D;
            timeRewardDecayTicks = Math.max(1.0D, Math.round(value));
        }
        if (addition.marketMultiplierFloor() != null) {
            double value = Double.isFinite(addition.marketMultiplierFloor()) ? addition.marketMultiplierFloor() : 1.0D;
            marketMultiplierFloor = Math.max(1.0D, Math.min(2.0D, value));
        }
        if (Boolean.TRUE.equals(addition.exclusive())) {
            // exclusive 由 validateDraftClause 处理，规格里不产生额外字段
        }
        if (addition.minGrade() != null) {
            minGrade = Math.max(minGrade == null ? 1 : minGrade, addition.minGrade());
        }
        if (addition.maxGrade() != null) {
            maxGrade = Math.min(maxGrade == null ? 6 : maxGrade, addition.maxGrade());
        }
        if (addition.minEntries() != null) {
            minEntries = Math.max(minEntries == null ? 1 : minEntries, addition.minEntries());
        }
        if (addition.maxEntries() != null) {
            maxEntries = Math.min(maxEntries == null ? 99 : maxEntries, addition.maxEntries());
        }
    }
}