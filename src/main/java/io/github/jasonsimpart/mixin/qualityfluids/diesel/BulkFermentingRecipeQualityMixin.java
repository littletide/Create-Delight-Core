package io.github.jasonsimpart.mixin.qualityfluids.diesel;

import com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterBlockEntity;
import com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermentingRecipe;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.ItemQualityTransferContext;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidRules;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * [四期 A5 / P2] Create: Diesel Generators 大型发酵机（BulkFermentingRecipe.applyOutputs）：
 * 发酵完成输出前，把控制器背包内原料的最高品质写到物品输出与流体输出上。
 */
@Mixin(value = BulkFermentingRecipe.class, remap = false)
public abstract class BulkFermentingRecipeQualityMixin {
    @Inject(method = "applyOutputs", at = @At("HEAD"), remap = false)
    private void createdelightcore$applyInputQuality(BulkFermenterBlockEntity be, List<ItemStack> items,
                                                     List<FluidStack> fluids, boolean simulate,
                                                     CallbackInfoReturnable<Boolean> cir) {
        if (simulate || be == null) {
            return;
        }
        Quality best = Quality.NONE;
        ItemStackHandler inventory = be.inventory;
        if (inventory != null) {
            for (int i = 0; i < inventory.getSlots(); i++) {
                best = ItemQualityTransferContext.bestOf(best, QualityFluidApi.getItemQuality(inventory.getStackInSlot(i)));
            }
        }
        if (!QualityUtils.isValidQuality(best)) {
            return;
        }
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                ItemStack output = items.get(i);
                if (output != null && !output.isEmpty()) {
                    items.set(i, QualityFluidRules.applyItemOutputQuality(best, output));
                }
            }
        }
        if (fluids != null) {
            for (int i = 0; i < fluids.size(); i++) {
                FluidStack output = fluids.get(i);
                if (output != null && !output.isEmpty() && QualityFluidApi.canCarryQuality(output)) {
                    fluids.set(i, QualityFluidRules.applyFluidOutputQuality(best, output));
                }
            }
        }
    }
}