package io.github.jasonsimpart.mixin.qualityfluids.brewin;

import io.github.jasonsimpart.compat.qualityfluids.QualityFluidComponents;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.PatchedDataComponentMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import umpaz.brewinandchewin.common.crafting.KegFermentingRecipe;
import umpaz.brewinandchewin.common.utility.AbstractedFluidIngredient;
import umpaz.brewinandchewin.common.utility.AbstractedFluidStack;

/**
 * [四期 A5 / P2] 发酵桶配方匹配忽略流体品质：
 * 桶内带品质的流体（如带品质牛奶/蜂蜜）仍然能匹配普通流体原料配方。
 */
@Mixin(value = KegFermentingRecipe.class, remap = false)
public abstract class KegFermentingRecipeQualityMixin {
    @Redirect(method = "matches(Lumpaz/brewinandchewin/common/utility/KegRecipeWrapper;Lnet/minecraft/world/level/Level;)Z",
            at = @At(value = "INVOKE",
                    target = "Lumpaz/brewinandchewin/common/utility/AbstractedFluidIngredient;matches(Lumpaz/brewinandchewin/common/utility/AbstractedFluidStack;)Z"),
            remap = false)
    private boolean createdelightcore$matchIgnoringQuality(AbstractedFluidIngredient ingredient, AbstractedFluidStack stack) {
        return ingredient.matches(createdelightcore$stripQuality(stack));
    }

    private static AbstractedFluidStack createdelightcore$stripQuality(AbstractedFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return stack;
        }
        if (stack.components().get(QualityFluidComponents.FLUID_QUALITY.get()) == null) {
            return stack;
        }
        DataComponentPatch patch = stack.componentPatch();
        PatchedDataComponentMap map = PatchedDataComponentMap.fromPatch(DataComponentMap.EMPTY, patch);
        map.remove(QualityFluidComponents.FLUID_QUALITY.get());
        return new AbstractedFluidStack(stack.fluid(), stack.amount(), map, stack.unit());
    }
}