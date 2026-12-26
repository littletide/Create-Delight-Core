package io.github.jasonsimpart.mixin.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P0] 倒桶入世界时，把桶里的流体品质写到放置位置的“世界流体品质”（quality_food LevelData）。
 */
@Mixin(BucketItem.class)
public abstract class BucketItemMixin {
    @Shadow
    @Final
    public Fluid content;

    @Inject(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("RETURN"))
    private void createdelightcore$storePlacedFluidQuality(Player player, Level level, BlockPos pos, BlockHitResult hitResult,
                                                          ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || level == null || level.isClientSide()) {
            return;
        }
        FluidStack source = new FluidStack(content, 1000);
        if (stack != null && !stack.isEmpty()) {
            source = QualityFluidApi.copyContainerQualityToFluid(stack, source);
        }
        if (!QualityUtils.isValidQuality(QualityFluidApi.getQuality(source))) {
            return;
        }
        BlockPos placed = createdelightcore$findPlacedPos(level, pos, hitResult);
        if (placed != null) {
            QualityFluidApi.copyFluidQualityToWorld(source, level, placed);
        }
    }

    @Unique
    private BlockPos createdelightcore$findPlacedPos(Level level, BlockPos origin, BlockHitResult hit) {
        if (origin == null || hit == null) {
            return null;
        }
        BlockPos[] candidates = new BlockPos[]{origin, origin.relative(hit.getDirection())};
        for (BlockPos candidate : candidates) {
            BlockState state = level.getBlockState(candidate);
            if (state.getBlock() instanceof LiquidBlock liquid && createdelightcore$isSameFluid(liquid.fluid, content)) {
                return candidate;
            }
        }
        return null;
    }

    @Unique
    private static boolean createdelightcore$isSameFluid(Fluid blockFluid, Fluid content) {
        if (blockFluid == content) {
            return true;
        }
        if (blockFluid instanceof FlowingFluid a && content instanceof FlowingFluid b) {
            return a.getSource() == b.getSource();
        }
        return false;
    }
}