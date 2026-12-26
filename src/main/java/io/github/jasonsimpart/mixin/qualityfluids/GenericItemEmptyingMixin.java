package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.createmod.catnip.data.Pair;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P0] Create 物品倒空（GenericItemEmptying.emptyItem）：
 * 从容器物品（瓶/桶/罐）倒出流体时，把容器物品上的品质（物品品质或其所装流体品质）转写到倒出的流体上。
 */
@Mixin(value = GenericItemEmptying.class, remap = false)
public abstract class GenericItemEmptyingMixin {
    @Inject(method = "emptyItem", at = @At("RETURN"), remap = false, cancellable = true)
    private static void createdelightcore$applyContainerQuality(Level level, ItemStack stack, boolean simulate,
                                                               CallbackInfoReturnable<Pair<FluidStack, ItemStack>> cir) {
        Pair<FluidStack, ItemStack> result = cir.getReturnValue();
        if (result == null || stack == null || stack.isEmpty()) {
            return;
        }
        FluidStack fluid = result.getFirst();
        if (fluid == null || fluid.isEmpty()) {
            return;
        }
        Quality quality = QualityFluidApi.getItemOrContainedFluidQuality(stack);
        if (QualityUtils.isValidQuality(quality)) {
            cir.setReturnValue(Pair.of(QualityFluidApi.withQuality(fluid, quality), result.getSecond()));
        }
    }
}