package io.github.jasonsimpart.mixin.tetra;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tetra 的斗盾/加热盾属于「限时格挡」：ItemModularHandheld#getUseDuration 对 blocking &lt; 16 的盾
 * 只给 blocking * 20 tick 的使用时长；到点收盾后 releaseUsing 还会按格挡效率挂上冷却，
 * 右键按住时冷却一结束又自动重新举盾，表现就是「举一下 → 掉 → 再举」的循环（抽搐）。
 * <p>
 * 这里在 CDC 侧（Tetra 模组 jar 只读，不改它的文件）做两件事，让非塔盾与塔盾一样「无限格挡、无冷却」：
 * 1. getUseDuration 返回的正的有限值（blocking &gt; 0 且 blocking &lt; 16 时的 blocking * 20）统一拉平到
 *    Tetra 自己的无限档 72000（blocking &gt;= 16 本来就返回 72000）；
 * 2. releaseUsing 里对格挡盾的 ItemCooldowns#addCooldown 调用直接跳过，不再在收盾时挂冷却。
 */
@Pseudo
@Mixin(targets = "se.mickelus.tetra.items.modular.ItemModularHandheld", remap = false)
public abstract class ShieldBlockDurationMixin {

    @Inject(
            method = "getUseDuration(Lnet/minecraft/world/item/ItemStack;)I",
            at = @At("RETURN"),
            cancellable = true,
            require = 1
    )
    private void createdelightcore$unlimitedShieldBlocking(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int duration = cir.getReturnValueI();
        // blocking > 0 且 blocking < 16 时 Tetra 返回 blocking * 20 tick；统一拉成与塔盾一致的 72000（无限格挡）
        if (duration > 0 && duration < 72000) {
            cir.setReturnValue(72000);
        }
    }

    @Redirect(
            method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V"),
            require = 1
    )
    private void createdelightcore$skipBlockingReleaseCooldown(ItemCooldowns cooldowns, Item item, int ticks) {
        // 无限格挡后收盾不再挂冷却（与塔盾一致）；破盾（onShieldDisabled）冷却逻辑不受影响
    }
}