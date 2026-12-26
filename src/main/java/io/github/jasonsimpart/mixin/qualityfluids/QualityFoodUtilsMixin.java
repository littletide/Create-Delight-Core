package io.github.jasonsimpart.mixin.qualityfluids;

import de.cadentem.quality_food.data.QFItemTags;
import de.cadentem.quality_food.util.Utils;
import io.github.jasonsimpart.compat.qualityfluids.QualityFluidApi;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [四期 A5 / P3] quality_food 物品合法性桥接：
 * 品质容器（{@code quality_fluid_containers} 标签）默认不是食物，quality_food 的
 * {@code Utils.isValidItem} 会拒绝让它们携带物品品质；这里放行（黑名单除外），
 * 使装桶/灌装时写入桶物品品质能够生效。
 */
@Mixin(value = Utils.class, remap = false)
public abstract class QualityFoodUtilsMixin {
    @Inject(method = "isValidItem(Lnet/minecraft/world/item/ItemStack;Z)Z", at = @At("RETURN"), cancellable = true, remap = false)
    private static void createdelightcore$allowQualityFluidContainers(ItemStack stack, boolean allowFluidContainer,
                                                                     CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue()) {
            return;
        }
        if (stack == null || stack.isEmpty() || stack.is(QFItemTags.BLACKLIST)) {
            return;
        }
        if (QualityFluidApi.isAutomaticallyQualityCapableItem(stack)) {
            cir.setReturnValue(true);
        }
    }
}