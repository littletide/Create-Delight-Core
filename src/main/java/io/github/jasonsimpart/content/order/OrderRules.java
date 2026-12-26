package io.github.jasonsimpart.content.order;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1.20.1 KubeJS global.Order 中的静态规则表（等级、条款、声望阈值、机器许可）。
 * 2026-12-26 从 startup_scripts/ported_cdr/custom/system.js 迁入 Java。
 */
public final class OrderRules {
    public static final int[] REPUTATION_THRESHOLDS = {0, 10, 20, 40, 60, 100};
    public static final int GUILD_VOUCHER_COLOR = 14464140;
    public static final int GUILD_VOUCHER_TICKET_ID = -10;
    public static final String REPUTATION_KEY = "order_reputation";
    public static final String CERTIFICATE_ISSUED_KEY = "order_reputation_certificate_issued";
    public static final double TIME_REWARD_INITIAL_BONUS = 0.25D;
    public static final double TIME_REWARD_DECAY_TICKS = 3.0D * 24000.0D;

    public record GradeProfile(String key, double minTotal, double maxTotal, int minEntries, int maxEntries,
                               int qualityBonus, int maxCustomerRarity, double baseMoney) {
    }

    public record ClauseSpec(Double countMultiplier, Double entryCountMultiplier, Integer minQualityBonus,
                             Double moneyMultiplier, Double reputationMultiplier, Double rewardMultiplier,
                             Double timeRewardBonus, Double timeRewardDecayTicks, Double marketMultiplierFloor,
                             Integer minEntries, Integer maxEntries, Integer minGrade, Integer maxGrade,
                             Boolean exclusive) {
    }

    public record ClauseDef(String key, String category, boolean exclusive, Integer minGrade, Integer maxGrade,
                            ClauseSpec spec) {
    }

    public record MachinePermit(String key, int level, String item, String nameKey, String roleKey, String guideKey) {
    }

    public static final GradeProfile[] GRADES = new GradeProfile[7];
    private static final Map<Integer, int[][]> GRADE_WEIGHTS = Map.of(
            1, new int[][]{{1, 1}},
            2, new int[][]{{1, 45}, {2, 55}},
            3, new int[][]{{2, 55}, {3, 45}},
            4, new int[][]{{2, 20}, {3, 50}, {4, 30}},
            5, new int[][]{{3, 20}, {4, 50}, {5, 30}},
            6, new int[][]{{4, 20}, {5, 50}, {6, 30}}
    );
    public static final Map<String, ClauseDef> CLAUSES = new LinkedHashMap<>();
    public static final List<MachinePermit> MACHINE_PERMITS = List.of(
            new MachinePermit("order_board", 2, "createdelightcore:order_board",
                    "block.createdelightcore.order_board",
                    "tooltip.createdelight.order_machine.role.order_board", null),
            new MachinePermit("supply_commission_table", 4, "createdelightcore:supply_commission_table",
                    "block.createdelightcore.supply_commission_table",
                    "tooltip.createdelight.order_machine.role.supply_commission_table",
                    "tooltip.createdelight.order_machine.guide.supply_commission_table"),
            new MachinePermit("order_requester", 5, "createdelightcore:order_requester",
                    "block.createdelightcore.order_requester",
                    "tooltip.createdelight.order_machine.role.order_requester", null),
            new MachinePermit("order_submission_port", 6, "createdelightcore:order_submission_port",
                    "block.createdelightcore.order_submission_port",
                    "tooltip.createdelight.order_machine.role.order_submission_port", null)
    );

    static {
        GRADES[1] = new GradeProfile("trial", 32, 96, 1, 1, -1, 0, 100);
        GRADES[2] = new GradeProfile("regular", 64, 160, 1, 2, 0, 1, 200);
        GRADES[3] = new GradeProfile("guild", 128, 320, 2, 3, 0, 2, 400);
        GRADES[4] = new GradeProfile("professional", 192, 512, 2, 4, 0, 2, 700);
        GRADES[5] = new GradeProfile("major", 320, 768, 3, 4, 1, 3, 1100);
        GRADES[6] = new GradeProfile("festival", 512, 1024, 3, 5, 1, 3, 1700);

        addClause("newcomer", "support", true, null, 2,
                new ClauseSpec(0.25, null, null, 2.0, 0.5, null, null, null, null, null, null, null, null, null));
        addClause("small_trial", "menu", false, null, 3,
                new ClauseSpec(0.7, null, null, 0.93, 0.9, null, null, null, null, null, 1, null, null, null));
        addClause("lenient_acceptance", "inspection", false, null, 3,
                new ClauseSpec(null, null, -1, 0.75, 0.8, null, null, null, null, null, null, null, null, null));
        addClause("specialty_supply", "menu", false, null, null,
                new ClauseSpec(1.6, null, null, 1.05, null, null, null, null, null, null, 1, null, null, null));
        addClause("banquet_assortment", "menu", false, 2, null,
                new ClauseSpec(0.55, 1.5, null, 1.1, 1.15, null, null, null, null, 2, null, null, null, null));
        addClause("small_premium", "scale", false, 2, null,
                new ClauseSpec(0.5, null, 1, 2.2, 1.25, null, null, null, null, null, null, null, null, null));
        addClause("bulk_purchase", "scale", false, 3, null,
                new ClauseSpec(2.0, null, null, 0.9, 1.15, null, null, null, null, null, null, null, null, null));
        addClause("quality_inspection", "inspection", false, 3, null,
                new ClauseSpec(null, null, 1, 1.35, 1.25, null, null, null, null, null, null, null, null, null));
        addClause("reputation_priority", "settlement", false, null, null,
                new ClauseSpec(null, null, null, 0.7, 1.75, null, null, null, null, null, null, null, null, null));
        addClause("cash_settlement", "settlement", false, null, null,
                new ClauseSpec(null, null, null, 1.35, 0.5, 0.25, null, null, null, null, null, null, null, null));
        addClause("urgent_delivery", "time", false, 3, null,
                new ClauseSpec(null, null, null, null, null, null, 0.35, 48000.0, null, null, null, null, null, null));
    }

    private OrderRules() {
    }

    private static void addClause(String key, String category, boolean exclusive, Integer minGrade, Integer maxGrade,
                                  ClauseSpec spec) {
        CLAUSES.put(key, new ClauseDef(key, category, exclusive, minGrade, maxGrade, spec));
    }

    public static ClauseDef clause(String key) {
        return key == null ? null : CLAUSES.get(key);
    }

    public static GradeProfile grade(int grade) {
        return GRADES[Math.max(1, Math.min(6, grade))];
    }

    public static int[][] gradeWeights(int reputationLevel) {
        return GRADE_WEIGHTS.getOrDefault(reputationLevel, GRADE_WEIGHTS.get(1));
    }

    public static int customerUnlockLevel(String rarity) {
        if (rarity == null) {
            return 1;
        }
        return switch (rarity) {
            case "UNCOMMON" -> 2;
            case "RARE" -> 4;
            case "EPIC" -> 6;
            default -> 1;
        };
    }

    public static int customerRarityRank(String rarity) {
        if (rarity == null) {
            return 0;
        }
        return switch (rarity) {
            case "UNCOMMON" -> 1;
            case "RARE" -> 2;
            case "EPIC" -> 3;
            default -> 0;
        };
    }

    public static int reputationLevelByValue(int value) {
        for (int index = REPUTATION_THRESHOLDS.length - 1; index >= 0; index--) {
            if (value >= REPUTATION_THRESHOLDS[index]) {
                return index + 1;
            }
        }
        return 1;
    }

    public static double rarityMoneyBonus(String rarity) {
        if (rarity == null) {
            return 1.0D;
        }
        return switch (rarity) {
            case "UNCOMMON" -> 1.25D;
            case "RARE" -> 1.5D;
            case "EPIC" -> 2.0D;
            default -> 1.0D;
        };
    }

    public static Integer nextPermitLevel(int reputationLevel) {
        Integer next = null;
        for (MachinePermit permit : MACHINE_PERMITS) {
            if (permit.level() > reputationLevel && (next == null || permit.level() < next)) {
                next = permit.level();
            }
        }
        return next;
    }

    public static MachinePermit permitForItem(String itemId) {
        for (MachinePermit permit : MACHINE_PERMITS) {
            if (permit.item().equals(itemId)) {
                return permit;
            }
        }
        return null;
    }
}