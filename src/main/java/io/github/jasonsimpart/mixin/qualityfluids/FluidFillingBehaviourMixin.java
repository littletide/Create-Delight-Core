package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidTransferContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * [四期 A5 / P1] Create 灌装行为（FluidFillingBehaviour.tryDeposit）：
 * 真正放置液体方块（tryDeposit 中第二个 Level#setBlock 调用，ordinal = 1）时，
 * 把 {@link QualityFluidTransferContext} 里记录的当前流体品质写到该坐标的世界流体品质。
 */
@Mixin(value = FluidFillingBehaviour.class, remap = false)
public abstract class FluidFillingBehaviourMixin {
    @Redirect(method = "tryDeposit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
            ordinal = 1), remap = false)
    private boolean createdelightcore$storeDepositedWorldQuality(Level level, BlockPos pos, BlockState state, int flags) {
        boolean placed = level.setBlock(pos, state, flags);
        if (placed) {
            QualityFluidTransferContext.applyToPlacedFluid(level, pos);
        }
        return placed;
    }
}