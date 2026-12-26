package io.github.jasonsimpart.mixin.qualityfluids.respite;

import com.llamalad7.mixinextras.sugar.Local;
import com.farmersrespite.common.block.entity.KettleBlockEntity;
import com.farmersrespite.common.crafting.KettleRecipe;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.ItemQualityTransferContext;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P2] Farmers' Respite 茶壶（KettleBlockEntity）：
 * - 酿造完成当刻记录原料（输入槽 0/1 + 壶内输入流体）的最高品质；
 * - processBrewing 往壶里灌成品流体时把品质写进 FluidStack；
 * - fluidExtract 把成品流体灌进瓶子/容器时把壶内流体品质写到容器物品上。
 */
@Mixin(value = KettleBlockEntity.class, remap = false)
public abstract class KettleBlockEntityQualityMixin {
    @Shadow
    private int brewTime;

    @Shadow
    public abstract FluidTank getFluidTank();

    @Shadow
    public abstract ItemStackHandler getInventory();

    @Unique
    private Quality createdelightcore$brewingQuality = Quality.NONE;

    @Unique
    private Quality createdelightcore$extractFluidQuality = Quality.NONE;

    @Inject(method = "processBrewing", at = @At("HEAD"), remap = false)
    private void createdelightcore$captureBrewingQuality(RecipeHolder<KettleRecipe> holder,
                                                         CallbackInfoReturnable<Boolean> cir) {
        createdelightcore$brewingQuality = Quality.NONE;
        KettleRecipe recipe = holder == null ? null : holder.value();
        if (recipe == null || brewTime + 1 < recipe.getBrewTime()) {
            return;
        }
        Quality best = Quality.NONE;
        ItemStackHandler inventory = getInventory();
        if (inventory != null) {
            int slots = Math.min(2, inventory.getSlots());
            for (int i = 0; i < slots; i++) {
                best = ItemQualityTransferContext.bestOf(best, QualityFluidApi.getItemQuality(inventory.getStackInSlot(i)));
            }
        }
        FluidTank tank = getFluidTank();
        if (tank != null) {
            FluidStack fluid = tank.getFluid();
            if (!fluid.isEmpty()) {
                best = ItemQualityTransferContext.bestOf(best, QualityFluidApi.getQuality(fluid));
            }
        }
        createdelightcore$brewingQuality = best;
    }

    @Redirect(method = "processBrewing", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/capability/templates/FluidTank;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"),
            remap = false)
    private int createdelightcore$fillResultWithQuality(FluidTank tank, FluidStack fluid, IFluidHandler.FluidAction action) {
        Quality quality = createdelightcore$brewingQuality;
        createdelightcore$brewingQuality = Quality.NONE;
        FluidStack qualified = quality != null && QualityUtils.isValidQuality(quality)
                ? QualityFluidRules.applyFluidOutputQuality(quality, fluid)
                : fluid;
        int filled = tank.fill(qualified, action);
        // 灌装成功且流体品质未能写入（例如被容量截断）不额外处理；组件随 FluidStack 保存在储罐里。
        return filled;
    }

    @Inject(method = "fluidExtract", at = @At("HEAD"), remap = false)
    private void createdelightcore$captureExtractQuality(KettleBlockEntity kettle, ItemStack stack, boolean simulate,
                                                         CallbackInfoReturnable<ItemStack> cir) {
        KettleBlockEntity source = kettle == null ? (KettleBlockEntity) (Object) this : kettle;
        FluidStack fluid = source == null || source.getFluidTank() == null ? FluidStack.EMPTY : source.getFluidTank().getFluid();
        Quality quality = QualityFluidApi.getQuality(fluid);
        createdelightcore$extractFluidQuality = QualityUtils.isValidQuality(quality) ? quality : Quality.NONE;
    }

    @Inject(method = "fluidExtract", at = @At("RETURN"), remap = false, cancellable = true)
    private void createdelightcore$applyExtractQuality(KettleBlockEntity kettle, ItemStack stack, boolean simulate,
                                                       CallbackInfoReturnable<ItemStack> cir) {
        Quality quality = createdelightcore$extractFluidQuality;
        createdelightcore$extractFluidQuality = Quality.NONE;
        if (simulate || !QualityUtils.isValidQuality(quality)) {
            return;
        }
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty()) {
            return;
        }
        ItemStack qualified = QualityFluidApi.applyItemQuality(result, quality);
        if (qualified != result) {
            cir.setReturnValue(qualified);
        }
    }
}