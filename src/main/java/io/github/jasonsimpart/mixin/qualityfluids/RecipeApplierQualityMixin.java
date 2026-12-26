package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.foundation.recipe.RecipeApplier;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.ItemQualityTransferContext;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * [四期 A5 / P1] Create 部署配方应用（RecipeApplier.applyRecipeOn(Level, ItemStack, Recipe, boolean)）：
 * 输入物品带品质或部署器主手物品带品质时，把最高品质写到所有产物上。
 */
@Mixin(value = RecipeApplier.class, remap = false)
public abstract class RecipeApplierQualityMixin {
    @Inject(method = "applyRecipeOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/Recipe;Z)Ljava/util/List;",
            at = @At("RETURN"), remap = false,
            cancellable = true
    )
    private static void createdelightcore$applyInputQuality(Level level, ItemStack stack, Recipe<?> recipe, boolean simulate,
                                                           CallbackInfoReturnable<List<ItemStack>> cir) {
        if (simulate) {
            return;
        }
        List<ItemStack> outputs = cir.getReturnValue();
        if (outputs == null || outputs.isEmpty()) {
            return;
        }
        Quality inputQuality = QualityFluidApi.getItemOrContainedFluidQuality(stack);
        Quality quality = ItemQualityTransferContext.bestOf(inputQuality, ItemQualityTransferContext.getDeployingSource());
        if (!QualityUtils.isValidQuality(quality)) {
            return;
        }
        List<ItemStack> updated = new ArrayList<>(outputs.size());
        for (ItemStack output : outputs) {
            updated.add(QualityFluidApi.applyItemQuality(output, quality));
        }
        cir.setReturnValue(updated);
    }
}