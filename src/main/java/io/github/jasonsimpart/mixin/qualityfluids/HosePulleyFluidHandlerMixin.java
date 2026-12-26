package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.fluids.hosePulley.HosePulleyFluidHandler;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidTransferContext;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P1] Create 软管滑轮（HosePulleyFluidHandler.fill）：
 * 在整次 fill 期间把传入的带品质流体堆放进 {@link QualityFluidTransferContext}，
 * 供 {@code FluidFillingBehaviour.tryDeposit} 落方块时写入世界品质。
 */
@Mixin(value = HosePulleyFluidHandler.class, remap = false)
public abstract class HosePulleyFluidHandlerMixin {
    @Inject(method = "fill", at = @At("HEAD"), remap = false)
    private void createdelightcore$beginWorldDeposit(FluidStack resource, IFluidHandler.FluidAction action,
                                                     CallbackInfoReturnable<Integer> cir) {
        QualityFluidTransferContext.beginWorldDeposit(resource);
    }

    @Inject(method = "fill", at = @At("RETURN"), remap = false)
    private void createdelightcore$endWorldDeposit(FluidStack resource, IFluidHandler.FluidAction action,
                                                   CallbackInfoReturnable<Integer> cir) {
        QualityFluidTransferContext.endWorldDeposit();
    }
}