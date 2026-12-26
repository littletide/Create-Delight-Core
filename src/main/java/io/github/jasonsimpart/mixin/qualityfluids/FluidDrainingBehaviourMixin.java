package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;
import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import it.unimi.dsi.fastutil.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P1] Create 抽取行为（FluidDrainingBehaviour，软管滑轮等在用）：
 * - getDrainableFluid 返回的 1000mB 样本从队列首个坐标读出世界流体品质；
 * - pullNext 真正抽走液体方块后清除该坐标的世界流体品质，避免残留。
 */
@Mixin(value = FluidDrainingBehaviour.class, remap = false)
public abstract class FluidDrainingBehaviourMixin {
    @Shadow
    PriorityQueue<FluidManipulationBehaviour.BlockPosEntry> queue;

    @Inject(method = "getDrainableFluid", at = @At("RETURN"), remap = false, cancellable = true)
    private void createdelightcore$copyWorldQuality(BlockPos pos, CallbackInfoReturnable<FluidStack> cir) {
        FluidStack stack = cir.getReturnValue();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        Level level = ((BlockEntityBehaviour) (Object) this).getWorld();
        if (level == null) {
            return;
        }
        BlockPos source = queue != null && !queue.isEmpty() ? queue.first().pos() : pos;
        if (source == null) {
            return;
        }
        FluidStack qualified = QualityFluidApi.copyWorldQualityToFluid(level, source, stack);
        if (qualified != stack) {
            cir.setReturnValue(qualified);
        }
    }

    @Redirect(method = "pullNext", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
            remap = false)
    private boolean createdelightcore$clearDrainedWorldQuality(Level level, BlockPos pos, BlockState state, int flags) {
        boolean changed = level.setBlock(pos, state, flags);
        if (changed) {
            QualityFluidApi.clearWorldQuality(level, pos);
        }
        return changed;
    }
}