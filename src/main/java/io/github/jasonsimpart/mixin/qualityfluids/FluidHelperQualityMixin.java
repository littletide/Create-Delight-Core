package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.foundation.fluid.FluidHelper;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * [四期 A5 / P1] Create 容器-储罐交换（FluidHelper.exchange）：
 * 从容器物品倒出流体时，把容器物品上的品质转写到倒出的流体上（桶由 FluidBucketWrapperMixin 处理，
 * 这里覆盖其他带物品品质的容器）。
 */
@Mixin(value = FluidHelper.class, remap = false)
public abstract class FluidHelperQualityMixin {
    @Redirect(method = "exchange(Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/capability/IFluidHandlerItem;Lcom/simibubi/create/foundation/fluid/FluidHelper$FluidExchange;ZI)Lcom/simibubi/create/foundation/fluid/FluidHelper$FluidExchange;",
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/fluids/capability/IFluidHandlerItem;drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;"),
            remap = false)
    private static FluidStack createdelightcore$applyContainerQuality(IFluidHandlerItem itemFluidHandler, int amount,
                                                                      IFluidHandler.FluidAction action) {
        FluidStack drained = itemFluidHandler.drain(amount, action);
        if (drained == null || drained.isEmpty()) {
            return drained;
        }
        return QualityFluidApi.copyContainerQualityToFluid(itemFluidHandler, drained);
    }
}