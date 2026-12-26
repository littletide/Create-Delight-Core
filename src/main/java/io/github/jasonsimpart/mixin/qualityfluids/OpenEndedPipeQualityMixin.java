package io.github.jasonsimpart.mixin.qualityfluids;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidTransferContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * [四期 A5 / P1] Create 敞口管道（OpenEndedPipe）世界流体品质：
 * - removeFluidFromSpace：抽取世界液体时把输出坐标的世界品质带到返回的流体堆上，
 *   非模拟模式下抽取后清除该坐标品质；
 * - provideFluidToSpace：向世界放置液体且实际放下源方块后，把流体品质写到该坐标（无品质则清除）。
 * <p>
 * 使用 MixinExtras 的 {@code @ModifyReturnValue}，兼容其他 mixin 在 HEAD cancel 提前返回的情况。
 */
@Mixin(value = OpenEndedPipe.class, remap = false)
public abstract class OpenEndedPipeQualityMixin {
    @Shadow
    private Level world;

    @Shadow
    private BlockPos outputPos;

    @ModifyReturnValue(method = "removeFluidFromSpace", at = @At("RETURN"), remap = false)
    private FluidStack createdelightcore$applyRemovedWorldQuality(FluidStack original,
                                                                 @Local(argsOnly = true) boolean simulate) {
        if (original == null || original.isEmpty() || world == null || outputPos == null) {
            return original;
        }
        Quality quality = QualityFluidApi.getWorldQuality(world, outputPos);
        FluidStack result = original;
        if (QualityUtils.isValidQuality(quality)) {
            result = QualityFluidApi.withQuality(original, quality);
        }
        if (!simulate) {
            QualityFluidApi.clearWorldQuality(world, outputPos);
        }
        return result;
    }

    @ModifyReturnValue(method = "provideFluidToSpace", at = @At("RETURN"), remap = false)
    private boolean createdelightcore$storeProvidedWorldQuality(boolean original,
                                                               @Local(argsOnly = true) FluidStack fluid,
                                                               @Local(argsOnly = true) boolean simulate) {
        if (!original || simulate || world == null || outputPos == null || fluid == null || fluid.isEmpty()) {
            return original;
        }
        FluidState state = world.getFluidState(outputPos);
        if (state.isSource() && state.getType().isSame(fluid.getFluid())) {
            QualityFluidTransferContext.applyFluidToWorld(fluid, world, outputPos);
        }
        return true;
    }
}