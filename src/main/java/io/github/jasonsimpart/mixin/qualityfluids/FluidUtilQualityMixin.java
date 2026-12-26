package io.github.jasonsimpart.mixin.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * [四期 A5 / P0] NeoForge FluidUtil 桶/容器工具方法：
 * - getFluidContained：容器物品自身带品质时把品质带给返回的流体；
 * - getFilledBucket：装桶时把带品质流体的品质写到桶物品上（无品质时清除旧品质）。
 */
@Mixin(value = FluidUtil.class, remap = false)
public abstract class FluidUtilQualityMixin {
    @Inject(method = "getFluidContained", at = @At("RETURN"), remap = false, cancellable = true)
    private static void createdelightcore$containedFluidQuality(ItemStack stack, CallbackInfoReturnable<Optional<FluidStack>> cir) {
        Optional<FluidStack> contained = cir.getReturnValue();
        if (contained == null || contained.isEmpty() || stack == null || stack.isEmpty()) {
            return;
        }
        FluidStack fluid = contained.get();
        Quality quality = QualityFluidApi.getItemOrContainedFluidQuality(stack);
        if (QualityUtils.isValidQuality(quality)) {
            cir.setReturnValue(Optional.of(QualityFluidApi.withQuality(fluid, quality)));
        }
    }

    @Inject(method = "getFilledBucket", at = @At("RETURN"), remap = false, cancellable = true)
    private static void createdelightcore$filledBucketQuality(FluidStack fluid, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty() || fluid == null || fluid.isEmpty()) {
            return;
        }
        if (!QualityFluidApi.canCarryQuality(fluid)) {
            return;
        }
        Quality quality = QualityFluidApi.getQuality(fluid);
        if (QualityUtils.isValidQuality(quality)) {
            cir.setReturnValue(QualityFluidApi.applyItemQuality(result, quality));
        } else {
            cir.setReturnValue(QualityFluidApi.clearItemQuality(result));
        }
    }
}