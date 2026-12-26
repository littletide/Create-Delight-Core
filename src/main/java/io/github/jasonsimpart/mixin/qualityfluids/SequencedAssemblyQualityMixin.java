package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.ItemQualityTransferContext;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P1] Create 序列组装（SequencedAssemblyRecipe.advance）：
 * 输入中间物本身带有品质组件（由前一步产物/注液/部署写入）或当前部署器主手物品带品质时，
 * 把取到的最高品质写到下一步的中间物或最终产物上。
 */
@Mixin(value = SequencedAssemblyRecipe.class, remap = false)
public abstract class SequencedAssemblyQualityMixin {
    @Inject(method = "advance", at = @At("RETURN"), remap = false, cancellable = true)
    private void createdelightcore$propagateQuality(ResourceLocation id, ItemStack itemStack, RandomSource randomSource,
                                                    CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty()) {
            return;
        }
        Quality inputQuality = QualityFluidApi.getItemOrContainedFluidQuality(itemStack);
        Quality source = ItemQualityTransferContext.bestOf(inputQuality, ItemQualityTransferContext.getDeployingSource());
        if (!QualityUtils.isValidQuality(source)) {
            return;
        }
        ItemStack qualified = QualityFluidApi.applyItemQuality(result, source);
        if (qualified != result) {
            cir.setReturnValue(qualified);
        }
    }
}