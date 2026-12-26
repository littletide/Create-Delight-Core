package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.fluids.spout.FillingBySpout;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P1] Create 注液器/注液口（FillingBySpout.fillItem）：
 * 用带品质流体灌装模具/物品时，把流体品质写到灌好的物品上（模具中间态 → 后续烘烤/冷冻/脱模链路可继承）。
 */
@Mixin(value = FillingBySpout.class, remap = false)
public abstract class FillingBySpoutMixin {
    @Inject(method = "fillItem", at = @At("RETURN"), remap = false, cancellable = true)
    private static void createdelightcore$applyFluidQuality(Level level, int amount, ItemStack stack, FluidStack fluid,
                                                           CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty() || fluid == null || fluid.isEmpty()) {
            return;
        }
        Quality quality = QualityFluidApi.getQuality(fluid);
        if (QualityUtils.isValidQuality(quality)) {
            cir.setReturnValue(QualityFluidApi.applyItemQuality(result, quality));
        }
    }
}