package io.github.jasonsimpart.mixin.ironsspellbooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jasonsimpart.compat.alcohol.AlcoholDrinks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BiConsumer;

@Mixin(value = io.redspace.ironsspellbooks.item.consumables.DrinkableItem.class, remap = false)
public abstract class FireAleEffectMixin {
    @Unique
    private static final ResourceLocation CREATEDELIGHTCORE_FIRE_ALE = ResourceLocation.parse("irons_spellbooks:fire_ale");

    // Native haste III would win over the managed low-quality dose. Keep the rest of finishUsingItem intact.
    @WrapOperation(method = "finishUsingItem", remap = true, at = @At(value = "INVOKE",
            target = "Ljava/util/function/BiConsumer;accept(Ljava/lang/Object;Ljava/lang/Object;)V", remap = false),
            require = 0, allow = 1)
    private void createdelightcore$applyDrinkAction(BiConsumer<?, ?> action, Object input, Object consumer,
                                                     Operation<Void> original) {
        if (input instanceof ItemStack stack && CREATEDELIGHTCORE_FIRE_ALE.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                && AlcoholDrinks.hasQualityBonus(stack)) return;
        original.call(action, input, consumer);
    }
}
