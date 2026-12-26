package io.github.jasonsimpart.mixin.refurbished_furniture;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mrcrayfish.furniture.refurbished.blockentity.FreezerBlockEntity;
import com.mrcrayfish.furniture.refurbished.blockentity.ProcessingContainerBlockEntity;
import de.cadentem.quality_food.core.codecs.Quality;
import de.cadentem.quality_food.registry.QFComponents;
import de.cadentem.quality_food.util.QualityUtils;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Refurbished Furniture's FreezerBlockEntity inherits ProcessingContainerBlockEntity,
 * whose canProcessInput/onCompleteProcess copy the recipe result directly without Quality Food.
 * 1.21.1 移植：品质在 Quality Food J 里改为数据组件 {@link QFComponents#QUALITY_DATA_COMPONENT}，
 * 继承品质用确定的 {@code QualityUtils.applyQuality(stack, quality)}（对应 1.20.1 的 applyQuality(stack, list, null)）。
 */
@Mixin(value = ProcessingContainerBlockEntity.class, remap = false)
public abstract class FreezerQualityMixin {
    @ModifyArg(
            method = "canProcessInput",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mrcrayfish/furniture/refurbished/blockentity/ProcessingContainerBlockEntity;canOutput(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z",
                    remap = false
            ),
            index = 1,
            require = 1
    )
    private ItemStack createdelightcore$applyQualityForOutputCheck(
            ItemStack output,
            @Local(ordinal = 0) ItemStack input
    ) {
        if (!((Object) this instanceof FreezerBlockEntity)) {
            return output;
        }
        return createdelightcore$copyWithInheritedQuality(output, QualityUtils.getQuality(input));
    }

    @Inject(
            method = "onCompleteProcess",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V",
                    remap = true
            ),
            require = 1
    )
    private void createdelightcore$storeFreezerInputQuality(
            CallbackInfo ci,
            @Local(ordinal = 0) ItemStack input,
            @Share("freezerInputQuality") LocalRef<Quality> inputQuality
    ) {
        if (!((Object) this instanceof FreezerBlockEntity) || input == null || input.isEmpty()) {
            inputQuality.set(Quality.NONE);
            return;
        }
        inputQuality.set(QualityUtils.getQuality(input));
    }

    @ModifyArg(
            method = "onCompleteProcess",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mrcrayfish/furniture/refurbished/blockentity/ProcessingContainerBlockEntity;pushOutput(Lnet/minecraft/world/item/ItemStack;)V",
                    remap = false
            ),
            index = 0,
            require = 1
    )
    private ItemStack createdelightcore$applyFreezerOutputQuality(
            ItemStack output,
            @Share("freezerInputQuality") LocalRef<Quality> inputQuality
    ) {
        if (!((Object) this instanceof FreezerBlockEntity)) {
            return output;
        }
        return createdelightcore$copyWithInheritedQuality(output, inputQuality.get());
    }

    @Unique
    private static ItemStack createdelightcore$copyWithInheritedQuality(ItemStack stack, Quality quality) {
        if (stack == null || stack.isEmpty()) {
            return stack;
        }
        ItemStack copy = stack.copy();
        copy.remove(QFComponents.QUALITY_DATA_COMPONENT.get());
        if (quality != null && QualityUtils.isValidQuality(quality) && quality.level() > 0) {
            QualityUtils.applyQuality(copy, quality);
        }
        return copy;
    }
}
