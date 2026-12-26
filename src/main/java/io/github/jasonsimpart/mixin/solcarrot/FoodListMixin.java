package io.github.jasonsimpart.mixin.solcarrot;

import com.cazsius.solcarrot.tracking.FoodList;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 保留 1.20.1 的 SOL Carrot 死亡兜底：原版 {@code FoodList.get} 在能力/附件缺失时可能返回 null，
 * 导致 Death 事件等后续调用 NPE。这里只兜底 null，不再反向调用
 * {@code SOLCarrotAPI.getFoodCapability}（它内部又调用 {@code FoodList.get}，会无限递归）。
 */
@Mixin(value = FoodList.class, remap = false)
public class FoodListMixin {
    @Inject(method = "get", at = @At("RETURN"), cancellable = true, require = 1)
    private static void getMixin(Player player, CallbackInfoReturnable<FoodList> cir) {
        if (cir.getReturnValue() == null) {
            cir.setReturnValue(new FoodList());
        }
    }
}