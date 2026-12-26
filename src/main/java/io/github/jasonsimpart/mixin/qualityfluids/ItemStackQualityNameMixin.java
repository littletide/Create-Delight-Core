package io.github.jasonsimpart.mixin.qualityfluids;

import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.util.QualityUtils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P0] 品质容器物品名称前缀：
 * 属于 {@code quality_food_fluids:quality_containers} 标签且内部装有带品质流体的物品，
 * 悬浮名称显示为「品质名 + 物品名」。
 */
@Mixin(ItemStack.class)
public abstract class ItemStackQualityNameMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void createdelightcore$qualityFluidName(CallbackInfoReturnable<Component> cir) {
        ItemStack self = (ItemStack) (Object) this;
        if (self == null || self.isEmpty() || !QualityFluidApi.isAutomaticallyQualityCapableItem(self)) {
            return;
        }
        Quality quality = QualityFluidApi.getContainedFluidQuality(self);
        if (!QualityUtils.isValidQuality(quality)) {
            return;
        }
        Component original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        cir.setReturnValue(Component.translatable("fluid.quality_food_fluids.with_quality",
                quality.getType().value().name(), original));
    }
}