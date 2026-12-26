package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import io.github.jasonsimpart.compat.qualityfluids.BasinRecipeQualityContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * [四期 A5 / P1] Create 本体工作盆：在 acceptOutputs 写回产出前，把输入（物品/流体）的最高品质套到产物
 * （物品产出沿 quality_food 物品品质，流体产出带 createdelightcore:fluid_quality 组件）。
 * 与 fluidlogistics 的 CopperBasinQualityMixin 同一接法；simulate 时不改动。
 */
@Mixin(value = BasinBlockEntity.class, remap = false)
public abstract class BasinOutputsQualityMixin {
    @Inject(method = "acceptOutputs", at = @At("HEAD"), remap = false)
    private void createdelightcore$applyInputQualityToOutputs(List<ItemStack> outputItems, List<FluidStack> outputFluids,
                                                               boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        BasinRecipeQualityContext.applyToOutputs((BasinBlockEntity) (Object) this, outputItems, outputFluids, simulate);
    }
}