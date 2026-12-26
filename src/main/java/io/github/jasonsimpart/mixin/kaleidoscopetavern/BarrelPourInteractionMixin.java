package io.github.jasonsimpart.mixin.kaleidoscopetavern;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarrelBlock;
import io.github.jasonsimpart.compat.kaleidoscopetavern.TavernBarrelPour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = BarrelBlock.class, remap = false)
public abstract class BarrelPourInteractionMixin {
    @Inject(method = "useItemOn", remap = true, cancellable = true,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/github/ysbbbbbb/kaleidoscopetavern/blockentity/brew/BarrelBlockEntity;addIngredient(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z"))
    private void createdelightcore$pourBeforeAddingIngredient(ItemStack held, BlockState state, Level level, BlockPos pos,
                                                             Player player, InteractionHand hand, BlockHitResult hit,
                                                             CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (TavernBarrelPour.findRecipe(level, held) == null) return;
        var barrel = BarrelBlock.getBarrelEntity(level, pos, state);
        if (level.isClientSide || barrel != null && barrel.addFluid(player, held)) {
            cir.setReturnValue(ItemInteractionResult.sidedSuccess(level.isClientSide));
        } else {
            cir.setReturnValue(ItemInteractionResult.FAIL);
        }
    }
}