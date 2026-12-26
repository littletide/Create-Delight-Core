package io.github.jasonsimpart.mixin.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P3] 带品质流体的显示名：{@code FluidStack.getHoverName} 追加品质名前缀。
 * Jade 的流体储罐读数走客户端 {@code FluidStack.getHoverName()}（JadeFluidObject 已带组件），
 * 因此储罐/世界中带品质流体在 Jade 提示里也会显示品质。
 */
@Mixin(value = FluidStack.class, remap = false)
public abstract class FluidStackQualityNameMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true, remap = false)
    private void createdelightcore$qualityFluidName(CallbackInfoReturnable<Component> cir) {
        FluidStack self = (FluidStack) (Object) this;
        if (self == null || self.isEmpty() || !QualityFluidApi.canCarryQuality(self)) {
            return;
        }
        Quality quality = QualityFluidApi.getQuality(self);
        if (!QualityUtils.isValidQuality(quality)) {
            return;
        }
        Component original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        cir.setReturnValue(Component.translatable("fluid.quality_food_fluids.with_quality",
                quality.getType().value().name(), original));
    }
}