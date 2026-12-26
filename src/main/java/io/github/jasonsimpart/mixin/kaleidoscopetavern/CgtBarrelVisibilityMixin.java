package io.github.jasonsimpart.mixin.kaleidoscopetavern;

import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import io.github.jasonsimpart.compat.kaleidoscopetavern.TavernBarrelAccess;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CGT 1.2.0 的 {@code BarrelFluidHandler#visibleFluid(BlockEntity)} 决定管道/容器看到、
 * 抽到的酒桶液体。当 CDC 的 {@code TavernBarrelFluidOutput} 副产物存在时返回副产物的可见液体；
 * 否则在酿造中隐藏显示液体（与原 CDC 设计一致）。
 */
@Pseudo
@Mixin(targets = "com.yision.creategearsandtavern.compat.kaleidoscope.CGTKaleidoscopeBarrelFluids$BarrelFluidHandler", remap = false)
public abstract class CgtBarrelVisibilityMixin {
    @Inject(method = "visibleFluid(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lnet/neoforged/neoforge/fluids/FluidStack;",
            at = @At("HEAD"), cancellable = true)
    private void createdelightcore$showProductTank(BlockEntity barrel, CallbackInfoReturnable<FluidStack> cir) {
        if (!(barrel instanceof TavernBarrelAccess access)) return;
        var output = access.createdelightcore$getFluidOutput();
        if (output != null) {
            cir.setReturnValue(output.visibleFluid());
        } else if (barrel instanceof BarrelBlockEntity tavernBarrel && tavernBarrel.isBrewing()) {
            cir.setReturnValue(FluidStack.EMPTY);
        }
    }
}