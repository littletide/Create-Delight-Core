package io.github.jasonsimpart.mixin.qualityfluids;

import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import io.github.jasonsimpart.compat.qualityfluids.ItemQualityTransferContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * [四期 A5 / P1] 传送带部署器（BeltDeployerCallbacks.activate）：
 * 进入时记录部署器主手物品的品质，返回时清除。供配方产物（RecipeApplier / 序列组装 advance）继承。
 */
@Mixin(value = BeltDeployerCallbacks.class, remap = false)
public abstract class BeltDeployerCallbacksQualityMixin {
    @Inject(method = "activate", at = @At("HEAD"), remap = false)
    private static void createdelightcore$captureDeployingQuality(TransportedItemStack transported,
                                                                  TransportedItemStackHandlerBehaviour handler,
                                                                  DeployerBlockEntity deployer, Recipe<?> recipe,
                                                                  CallbackInfo ci) {
        DeployerFakePlayer player = deployer == null ? null : deployer.getPlayer();
        ItemQualityTransferContext.captureDeployingSource(player == null ? ItemStack.EMPTY : player.getMainHandItem());
    }

    @Inject(method = "activate", at = @At("RETURN"), remap = false)
    private static void createdelightcore$clearDeployingQuality(TransportedItemStack transported,
                                                                TransportedItemStackHandlerBehaviour handler,
                                                                DeployerBlockEntity deployer, Recipe<?> recipe,
                                                                CallbackInfo ci) {
        ItemQualityTransferContext.clearDeployingSource();
    }
}