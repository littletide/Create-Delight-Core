package io.github.jasonsimpart.compat.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * [四期 A5 / P1] 软管滑轮 / 敞口管道等“把流体灌进世界”的临时上下文。
 * <p>
 * 灌装行为（{@code FluidFillingBehaviour.tryDeposit}）只拿得到 {@code Fluid} 而拿不到带品质的
 * {@code FluidStack}，因此在进入 {@code HosePulleyFluidHandler.fill} 时把当前流体堆放进
 * ThreadLocal，实际放置液体方块时再把品质写到该坐标的世界流体品质（quality_food {@code LevelData}）。
 */
public final class QualityFluidTransferContext {
    private static final ThreadLocal<FluidStack> WORLD_DEPOSIT = new ThreadLocal<>();

    private QualityFluidTransferContext() {
    }

    public static void beginWorldDeposit(FluidStack stack) {
        WORLD_DEPOSIT.set(stack == null ? FluidStack.EMPTY : stack);
    }

    public static void endWorldDeposit() {
        WORLD_DEPOSIT.remove();
    }

    /** 在刚放置了液体方块的位置写入（或清除）世界流体品质。 */
    public static void applyToPlacedFluid(LevelAccessor level, BlockPos pos) {
        applyFluidToWorld(WORLD_DEPOSIT.get(), level, pos);
    }

    /** 把指定流体堆的品质写入（或清除）世界坐标品质。只对允许世界品质的流体生效。 */
    public static void applyFluidToWorld(FluidStack stack, LevelAccessor level, BlockPos pos) {
        if (stack == null || stack.isEmpty() || level == null || pos == null) {
            return;
        }
        if (!QualityFluidApi.canHaveWorldQuality(stack)) {
            return;
        }
        Quality quality = QualityFluidApi.getQuality(stack);
        if (QualityUtils.isValidQuality(quality)) {
            QualityFluidApi.setWorldQuality(level, pos, quality);
        } else {
            QualityFluidApi.clearWorldQuality(level, pos);
        }
    }
}