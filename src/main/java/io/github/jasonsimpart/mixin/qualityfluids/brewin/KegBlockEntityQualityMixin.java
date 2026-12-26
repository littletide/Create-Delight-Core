package io.github.jasonsimpart.mixin.qualityfluids.brewin;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.ItemQualityTransferContext;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidComponents;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidRules;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import umpaz.brewinandchewin.common.block.entity.KegBlockEntity;
import umpaz.brewinandchewin.common.container.AbstractedFluidTank;
import umpaz.brewinandchewin.common.container.AbstractedItemHandler;
import umpaz.brewinandchewin.common.utility.AbstractedFluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * [四期 A5 / P2] Brewin' And Chewin' 发酵桶（KegBlockEntity）：
 * - processFermenting 完成时：物品产出与流体产出继承原料（槽位 0-3 物品 + 桶内输入流体）的最高品质；
 * - fluidExtract 倒出成品流体到容器时：把桶内流体的品质写到容器物品上。
 */
@Mixin(value = KegBlockEntity.class, remap = false)
public abstract class KegBlockEntityQualityMixin {
    @Shadow
    public abstract AbstractedItemHandler getInventory();

    @Shadow
    public abstract AbstractedFluidTank getFluidTank();

    @Unique
    private Quality createdelightcore$extractFluidQuality = Quality.NONE;

    @Unique
    private static Quality createdelightcore$collectQuality(KegBlockEntity keg) {
        if (keg == null) {
            return Quality.NONE;
        }
        Quality best = Quality.NONE;
        AbstractedItemHandler inventory = keg.getInventory();
        if (inventory != null) {
            int slots = Math.min(4, inventory.getSlotCount());
            for (int i = 0; i < slots; i++) {
                best = ItemQualityTransferContext.bestOf(best, QualityFluidApi.getItemQuality(inventory.getStackInSlot(i)));
            }
        }
        AbstractedFluidTank tank = keg.getFluidTank();
        if (tank != null) {
            AbstractedFluidStack fluid = tank.getAbstractedFluid();
            if (fluid != null && !fluid.isEmpty()) {
                Quality quality = fluid.components().get(QualityFluidComponents.FLUID_QUALITY.get());
                best = ItemQualityTransferContext.bestOf(best, quality == null ? Quality.NONE : quality);
            }
        }
        return best;
    }

    @Unique
    private static AbstractedFluidStack createdelightcore$withQuality(AbstractedFluidStack stack, Quality quality) {
        if (stack == null || stack.isEmpty() || !QualityUtils.isValidQuality(quality)) {
            return stack;
        }
        PatchedDataComponentMap map = PatchedDataComponentMap.fromPatch(DataComponentMap.EMPTY, stack.componentPatch());
        map.set(QualityFluidComponents.FLUID_QUALITY.get(), quality);
        return new AbstractedFluidStack(stack.fluid(), stack.amount(), map, stack.unit());
    }

    @Redirect(method = "processFermenting", at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/common/container/AbstractedFluidTank;setAbstractedFluid(Lumpaz/brewinandchewin/common/utility/AbstractedFluidStack;)V"),
            remap = false)
    private void createdelightcore$applyFluidOutputQuality(AbstractedFluidTank tank, AbstractedFluidStack result,
                                                           @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) KegBlockEntity keg) {
        tank.setAbstractedFluid(createdelightcore$withQuality(result, createdelightcore$collectQuality(keg)));
    }

    @Redirect(method = "processFermenting", at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/common/container/AbstractedItemHandler;insertItem(ILnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"),
            remap = false)
    private ItemStack createdelightcore$applyItemOutputQuality(AbstractedItemHandler handler, int slot, ItemStack stack,
                                                               boolean simulate,
                                                               @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) KegBlockEntity keg) {
        Quality quality = createdelightcore$collectQuality(keg);
        return handler.insertItem(slot, QualityFluidRules.applyItemOutputQuality(quality, stack), simulate);
    }

    @Inject(method = "fluidExtract", at = @At("HEAD"), remap = false)
    private void createdelightcore$captureExtractQuality(ItemStack stack, int amount, boolean simulate, boolean inGui,
                                                         CallbackInfoReturnable<List<ItemStack>> cir) {
        AbstractedFluidStack fluid = getFluidTank() == null ? null : getFluidTank().getAbstractedFluid();
        Quality quality = fluid == null || fluid.isEmpty()
                ? Quality.NONE
                : fluid.components().get(QualityFluidComponents.FLUID_QUALITY.get());
        createdelightcore$extractFluidQuality = quality == null ? Quality.NONE : quality;
    }

    @Inject(method = "fluidExtract", at = @At("RETURN"), remap = false, cancellable = true)
    private void createdelightcore$applyExtractQuality(ItemStack stack, int amount, boolean simulate, boolean inGui,
                                                       CallbackInfoReturnable<List<ItemStack>> cir) {
        Quality quality = createdelightcore$extractFluidQuality;
        createdelightcore$extractFluidQuality = Quality.NONE;
        if (simulate || !QualityUtils.isValidQuality(quality)) {
            return;
        }
        List<ItemStack> results = cir.getReturnValue();
        if (results == null || results.isEmpty()) {
            return;
        }
        List<ItemStack> updated = new ArrayList<>(results.size());
        for (ItemStack result : results) {
            updated.add(QualityFluidRules.applyItemOutputQuality(quality, result));
        }
        cir.setReturnValue(updated);
    }
}