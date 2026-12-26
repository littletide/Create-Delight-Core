package io.github.jasonsimpart.mixin.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P0] 用桶从世界舀起液体方块时，把该位置记录的“世界流体品质”转写到桶物品上并清除原记录。
 */
@Mixin(LiquidBlock.class)
public abstract class LiquidBlockMixin {
    @Inject(method = "pickupBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"),
            cancellable = true
    )
    private void createdelightcore$carryWorldQuality(Player player, LevelAccessor level, BlockPos pos, BlockState state,
                                                     CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty() || level == null || pos == null) {
            return;
        }
        Quality quality = QualityFluidApi.getWorldQuality(level, pos);
        if (QualityUtils.isValidQuality(quality)) {
            cir.setReturnValue(QualityFluidApi.applyItemQuality(result, quality));
        }
        QualityFluidApi.clearWorldQuality(level, pos);
    }
}