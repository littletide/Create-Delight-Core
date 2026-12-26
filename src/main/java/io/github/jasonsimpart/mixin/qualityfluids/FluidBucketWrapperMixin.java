package io.github.jasonsimpart.mixin.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P0] 原版桶（FluidBucketWrapper）品质链路：
 * - 装桶：有品质的流体灌进空桶后，把品质写到桶物品上（quality_food 物品品质组件）；
 * - 读取：getFluid() 返回的流体带上桶物品上的品质；
 * - 倒桶：比较时忽略品质组件（否则带品质的流体永远匹配不上同种流体）；
 * - 倒空后容器被重置成空桶，品质自然清除。
 */
@Mixin(value = FluidBucketWrapper.class, remap = false)
public abstract class FluidBucketWrapperMixin {
    @Shadow
    protected ItemStack container;

    @Inject(method = "fill", at = @At("RETURN"), remap = false)
    private void createdelightcore$keepQualityOnFill(FluidStack resource, IFluidHandler.FluidAction action,
                                                     CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValue() <= 0 || resource == null || resource.isEmpty()) {
            return;
        }
        if (action != null && action.execute()) {
            Quality quality = QualityFluidApi.getQuality(resource);
            if (QualityUtils.isValidQuality(quality)) {
                container = QualityFluidApi.applyItemQuality(container, quality);
            }
        }
    }

    @Inject(method = "getFluid", at = @At("RETURN"), remap = false, cancellable = true)
    private void createdelightcore$qualityFromContainer(CallbackInfoReturnable<FluidStack> cir) {
        FluidStack fluid = cir.getReturnValue();
        if (fluid == null || fluid.isEmpty() || container == null || container.isEmpty()) {
            return;
        }
        Quality quality = QualityFluidApi.getItemQuality(container);
        if (QualityUtils.isValidQuality(quality) && QualityFluidApi.canCarryQuality(fluid)) {
            cir.setReturnValue(QualityFluidApi.withQuality(fluid, quality));
        }
    }

    @Redirect(method = "drain(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/fluids/FluidStack;isSameFluidSameComponents(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/FluidStack;)Z"),
            remap = false)
    private boolean createdelightcore$compareIgnoringQuality(FluidStack first, FluidStack second) {
        return QualityFluidApi.isFluidEqualIgnoringQuality(first, second);
    }
}