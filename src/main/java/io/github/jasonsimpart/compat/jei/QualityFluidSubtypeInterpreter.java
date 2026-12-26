package io.github.jasonsimpart.compat.jei;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * JEI 流体子类型解释器：把品质纳入流体栈的区分键，
 * 让 JEI 中同一流体的不同品质显示为不同条目（与 quality_food_fluids 1.20.1 行为对齐）。
 */
public final class QualityFluidSubtypeInterpreter implements ISubtypeInterpreter<FluidStack> {
    public static final QualityFluidSubtypeInterpreter INSTANCE = new QualityFluidSubtypeInterpreter();

    private QualityFluidSubtypeInterpreter() {
    }

    @Override
    public Object getSubtypeData(FluidStack stack, UidContext context) {
        return getLegacyStringSubtypeInfo(stack, context);
    }

    @Override
    public String getLegacyStringSubtypeInfo(FluidStack stack, UidContext context) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        String components = String.valueOf(stack.getComponentsPatch());
        Quality quality = QualityFluidApi.getQuality(stack);
        if (QualityUtils.isValidQuality(quality)) {
            return components + "|quality=" + quality;
        }
        return components;
    }
}