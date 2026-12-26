package io.github.jasonsimpart.mixin.minecraft;

import io.github.jasonsimpart.registry.ModMobEffects;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 熔岩行者：带 createdelightcore:magma_walking 的实体可以站在岩浆表面（同炽足兽的 canStandOnFluid 判定）。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMagmaWalkingMixin {
    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void createdelightcore$magmaWalking(FluidState fluidState, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (fluidState.is(FluidTags.LAVA) && self.hasEffect(ModMobEffects.MAGMA_WALKING)) {
            cir.setReturnValue(true);
        }
    }
}