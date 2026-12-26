package io.github.jasonsimpart.compat.kaleidoscopetavern;

import com.github.ysbbbbbb.kaleidoscopetavern.crafting.recipe.BarrelRecipe;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModRecipes;
import com.github.ysbbbbbb.kaleidoscopetavern.util.ItemUtils;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** Lets Create emptying recipes pour directly into a Tavern barrel, inheriting the held item's QF quality. */
public final class TavernBarrelPour {
    private TavernBarrelPour() {}

    @Nullable
    public static EmptyingRecipe findRecipe(Level level, ItemStack held) {
        if (held.isEmpty()) return null;

        RecipeHolder<EmptyingRecipe> holder = AllRecipeTypes.EMPTYING
                .<SingleRecipeInput, EmptyingRecipe>find(new SingleRecipeInput(held.copyWithCount(1)), level)
                .orElse(null);
        EmptyingRecipe recipe = holder == null ? null : holder.value();
        if (recipe == null || recipe.getFluidResults().size() != 1 || recipe.getRollableResults().size() != 1) return null;

        FluidStack fluid = recipe.getResultingFluid();
        ProcessingOutput remainder = recipe.getRollableResults().get(0);
        if (fluid.isEmpty() || fluid.getFluid().getBucket() != Items.AIR
                || remainder.getChance() != 1 || remainder.getStack().isEmpty() || remainder.getStack().getCount() != 1) {
            return null;
        }

        for (RecipeHolder<BarrelRecipe> barrel : level.getRecipeManager().getAllRecipesFor(ModRecipes.BARREL_RECIPE)) {
            if (barrel.value().fluid() == fluid.getFluid()) return recipe;
        }
        return null;
    }

    public static boolean pour(ServerPlayer player, ItemStack held, IFluidHandler tank) {
        EmptyingRecipe recipe = findRecipe(player.level(), held);
        if (recipe == null) return false;

        FluidStack fluid = QualityFluidRules.applyEmptyingQuality(held, recipe.getResultingFluid().copy());
        if (tank.fill(fluid, IFluidHandler.FluidAction.SIMULATE) != fluid.getAmount()) return false;

        tank.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        if (!player.isCreative()) held.shrink(1);
        ItemUtils.getItemToLivingEntity(player, recipe.getRollableResults().get(0).rollOutput(player.level().getRandom()));
        var sound = fluid.getFluid().getFluidType().getSound(fluid, SoundActions.BUCKET_EMPTY);
        if (sound != null) player.playSound(sound, 1.0F, 1.0F);
        return true;
    }
}