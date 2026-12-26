package io.github.jasonsimpart.mixin.kaleidoscopetavern;

import io.github.jasonsimpart.compat.kaleidoscopetavern.TavernBarrelAccess;
import io.github.jasonsimpart.compat.kaleidoscopetavern.TavernBarrelFluidOutput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CGT 1.2.0 的 {@code BarrelFluidHandler}（内部类）负责把 Kaleidoscope Tavern 酒桶暴露成流体能力。
 * 原版实现把酒桶当作普通流体罐；当 CDC 的 {@code TavernBarrelFluidOutput} 副产物存在时，
 * 这里改为提供 CDC 副产物的容量并在 drain 时从副产物抽取、抽空后通知酒桶刷新。
 */
@Pseudo
@Mixin(targets = "com.yision.creategearsandtavern.compat.kaleidoscope.CGTKaleidoscopeBarrelFluids$BarrelFluidHandler", remap = false)
public abstract class CgtBarrelDrainMixin {
    @Shadow
    private BlockEntity controller() {
        throw new AssertionError();
    }

    @Inject(method = "getTankCapacity", at = @At("HEAD"), cancellable = true)
    private void createdelightcore$capacity(int tank, CallbackInfoReturnable<Integer> cir) {
        if (controller() instanceof TavernBarrelAccess access && access.createdelightcore$getFluidOutput() != null) {
            cir.setReturnValue(tank == 0 ? TavernBarrelFluidOutput.CAPACITY : 0);
        }
    }

    @Inject(method = "drain(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
            at = @At("HEAD"), cancellable = true)
    private void createdelightcore$drainMatching(FluidStack request, FluidAction action, CallbackInfoReturnable<FluidStack> cir) {
        if (controller() instanceof TavernBarrelAccess access && access.createdelightcore$getFluidOutput() != null) {
            var drained = access.createdelightcore$getFluidOutput().drain(request, action);
            if (!drained.isEmpty() && action.execute()) access.createdelightcore$fluidDrained();
            cir.setReturnValue(drained);
        }
    }

    @Inject(method = "drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
            at = @At("HEAD"), cancellable = true)
    private void createdelightcore$drainAmount(int amount, FluidAction action, CallbackInfoReturnable<FluidStack> cir) {
        if (controller() instanceof TavernBarrelAccess access && access.createdelightcore$getFluidOutput() != null) {
            var drained = access.createdelightcore$getFluidOutput().drain(amount, action);
            if (!drained.isEmpty() && action.execute()) access.createdelightcore$fluidDrained();
            cir.setReturnValue(drained);
        }
    }
}