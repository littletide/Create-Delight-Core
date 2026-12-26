package io.github.jasonsimpart.mixin.bakeries;

import com.renyigesai.bakeries.common.recipe.DoughCraftingRecipe;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.registry.QFComponents;
import de.cadentem.quality_food.util.QualityUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bakeries' one-input forming recipe bypasses Create RecipeApplier.
 * 1.21.1 移植：DoughCraftingRecipe 走 SingleItemRecipe 的 assemble(SingleRecipeInput, HolderLookup.Provider)；
 * 品质改为数据组件，输入带品质时把同一 Quality 赋给产物（普通输入保持普通）。
 */
@Mixin(DoughCraftingRecipe.class)
public abstract class DoughCraftingRecipeQualityMixin {
    @Inject(
            method = "assemble(Lnet/minecraft/world/item/crafting/SingleRecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"),
            cancellable = true,
            require = 1
    )
    private void createdelightcore$inheritDoughQuality(
            SingleRecipeInput input, HolderLookup.Provider registries, CallbackInfoReturnable<ItemStack> cir
    ) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty()) {
            return;
        }
        ItemStack output = result.copy();
        // Never retain a recipe template's quality or mutate that shared template.
        output.remove(QFComponents.QUALITY_DATA_COMPONENT.get());
        if (input.size() > 0) {
            ItemStack ingredient = input.getItem(0);
            Quality quality = QualityUtils.getQuality(ingredient);
            if (!ingredient.isEmpty() && QualityUtils.isValidQuality(quality) && quality.level() > 0) {
                QualityUtils.applyQuality(output, quality);
            }
        }
        cir.setReturnValue(output);
    }
}
