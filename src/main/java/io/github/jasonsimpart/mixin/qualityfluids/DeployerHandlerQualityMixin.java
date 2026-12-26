package io.github.jasonsimpart.mixin.qualityfluids;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.content.kinetics.deployer.DeployerHandler;
import io.github.jasonsimpart.compat.qualityfluids.ItemQualityTransferContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * [四期 A5 / P1] 世界内部署器（DeployerHandler.activate）：
 * 进入时记录假玩家主手物品的品质，返回时清除，供 RecipeApplier 产出的物品继承。
 */
@Mixin(value = DeployerHandler.class, remap = false)
public abstract class DeployerHandlerQualityMixin {
    @Inject(method = "activate", at = @At("HEAD"), remap = false)
    private static void createdelightcore$captureDeployingQuality(CallbackInfo ci,
            @Local(argsOnly = true) DeployerFakePlayer player) {
        ItemQualityTransferContext.captureDeployingSource(player == null ? ItemStack.EMPTY : player.getMainHandItem());
    }

    @Inject(method = "activate", at = @At("RETURN"), remap = false)
    private static void createdelightcore$clearDeployingQuality(CallbackInfo ci) {
        ItemQualityTransferContext.clearDeployingSource();
    }
}