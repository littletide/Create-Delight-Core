package io.github.jasonsimpart.mixin.jei;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jasonsimpart.compat.jei.anvil.AnvilLayouts;
import io.github.jasonsimpart.compat.jei.anvil.GridPage;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.common.config.RecipeSorterStage;
import mezz.jei.common.transfer.RecipeTransferService;
import mezz.jei.gui.bookmarks.BookmarkList;
import mezz.jei.gui.recipes.RecipesGui;
import mezz.jei.gui.recipes.layouts.IRecipeLayoutList;
import mezz.jei.gui.recipes.lookups.IFocusedRecipes;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Pseudo
@Mixin(targets = "mezz.jei.gui.recipes.RecipeGuiLogic", remap = false)
public abstract class RecipeGuiLogicMixin {
    @WrapOperation(method = "getVisibleRecipeLayoutsWithButtons", require = 1, at = @At(value = "INVOKE",
            target = "Lmezz/jei/gui/recipes/layouts/IRecipeLayoutList;create(Ljava/util/Set;Lnet/minecraft/world/inventory/AbstractContainerMenu;Lmezz/jei/gui/recipes/lookups/IFocusedRecipes;Lmezz/jei/api/recipe/IFocusGroup;Lmezz/jei/gui/bookmarks/BookmarkList;Lmezz/jei/api/recipe/IRecipeManager;Lmezz/jei/common/transfer/RecipeTransferService;Lmezz/jei/gui/recipes/RecipesGui;)Lmezz/jei/gui/recipes/layouts/IRecipeLayoutList;"))
    private static IRecipeLayoutList createdelightcore$lazyAnvil(Set<RecipeSorterStage> stages, AbstractContainerMenu menu,
            IFocusedRecipes<?> focused, IFocusGroup focuses, BookmarkList bookmarks, IRecipeManager manager,
            RecipeTransferService transfer, RecipesGui gui, Operation<IRecipeLayoutList> original) {
        var type = focused.getRecipeCategory().getRecipeType();
        if ((RecipeTypes.ANVIL.equals(type) || GridPage.isArcane(type))
                && !focused.getRecipes().isEmpty() && focused.getRecipes().get(0) instanceof GridPage) {
            return new AnvilLayouts(focused,
                    single -> original.call(Set.of(), menu, single, focuses, bookmarks, manager, transfer, gui));
        }
        return original.call(stages, menu, focused, focuses, bookmarks, manager, transfer, gui);
    }
}