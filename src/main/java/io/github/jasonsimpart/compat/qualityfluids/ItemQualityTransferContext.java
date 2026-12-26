package io.github.jasonsimpart.compat.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * [四期 A5 / P1] 部署器 / 序列组装 / 部署配方等“输入品质 → 产物品质”传播的临时上下文。
 * <p>
 * 对应 1.20.1 的 {@code SequencedAssemblyQualityContext}，1.21.1 简化为“取输入里等级最高的品质”。
 */
public final class ItemQualityTransferContext {
    private static final ThreadLocal<Quality> DEPLOYING_SOURCE = new ThreadLocal<>();

    private ItemQualityTransferContext() {
    }

    /** 记录当前部署器主手物品的品质（没有品质时清除旧记录）。 */
    public static void captureDeployingSource(ItemStack stack) {
        Quality quality = QualityFluidApi.getItemOrContainedFluidQuality(stack);
        if (QualityUtils.isValidQuality(quality)) {
            DEPLOYING_SOURCE.set(quality);
        } else {
            DEPLOYING_SOURCE.remove();
        }
    }

    public static void clearDeployingSource() {
        DEPLOYING_SOURCE.remove();
    }

    public static Quality getDeployingSource() {
        Quality quality = DEPLOYING_SOURCE.get();
        return quality == null ? Quality.NONE : quality;
    }

    /** 两个品质中取等级更高的有效品质。 */
    public static Quality bestOf(Quality first, Quality second) {
        boolean firstValid = QualityUtils.isValidQuality(first);
        boolean secondValid = QualityUtils.isValidQuality(second);
        if (!firstValid) {
            return secondValid ? second : Quality.NONE;
        }
        if (!secondValid) {
            return first;
        }
        return second.level() > first.level() ? second : first;
    }
}