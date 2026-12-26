package io.github.jasonsimpart.mixin.jei;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.jasonsimpart.compat.jei.anvil.AnvilPage;
import io.github.jasonsimpart.compat.jei.anvil.ArcaneIndex;
import io.github.jasonsimpart.compat.jei.anvil.GridPage;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Pseudo
@Mixin(targets = "mezz.jei.gui.recipes.lookups.FocusedRecipes", remap = false)
public abstract class FocusedRecipesMixin {
    @Shadow @Final private IRecipeCategory<?> recipeCategory;
    @Shadow @Final private IFocusGroup focuses;

    // JEI 19.76 computes the filtered snapshot in the constructor instead of getRecipes().
    @SuppressWarnings("unchecked")
    @ModifyExpressionValue(method = "getRecipes", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;toList()Ljava/util/List;"), require = 1)
    private List<?> createdelightcore$groupAnvil(List<?> recipes) {
        if (GridPage.isArcane(recipeCategory.getRecipeType())) return ArcaneIndex.group(recipes, focuses);
        if (!RecipeTypes.ANVIL.equals(recipeCategory.getRecipeType())) return recipes;
        return AnvilPage.group((List<IJeiAnvilRecipe>) recipes, focuses);
    }
}