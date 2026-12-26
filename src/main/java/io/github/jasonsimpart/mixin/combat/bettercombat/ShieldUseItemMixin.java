package io.github.jasonsimpart.mixin.combat.bettercombat;

import io.github.jasonsimpart.CreateDelightCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Better Combat 2.4.0 的客户端 mixin（MinecraftClientInject#pre_doItemUse）会在主手持有 BC 武器时，
 * 只要攻击前摇还没结束（upswingTicks &gt; 0）或蓄力不足（攻击蓄力 &lt; 1 - upswingRate），
 * 就直接 cancel 掉整次 Minecraft#doItemUse 调用，把副手举盾/吃食物的右键整下吞掉。
 * <p>
 * 这里在 PlayerAttackHelper#getCurrentAttack 的 HEAD 做判定：
 * 如果调用来自 pre_doItemUse（调用栈里出现 BC 注入进 Minecraft 的 pre_doItemUse 处理器），
 * 而且玩家主手或副手正拿着盾（原版 ShieldItem 子类 或 Tetra 的 {@code tetra:modular_shield}），
 * 就直接返回 null —— 等价于「当前没有 BC 武器动作」，pre_doItemUse 走 ifnonnull 直接 return 不再 cancel，
 * doItemUse 得以继续执行，盾牌就能正常举起。
 * <p>
 * 只影响 pre_doItemUse 这一条调用路径；左键攻击（pre_doAttack）、挖掘（pre_handleBlockBreaking）
 * 等其它调用 getCurrentAttack 的路径完全不受影响。任何异常都只警告一次并放行 BC 原逻辑。
 */
@Pseudo
@Mixin(targets = "net.bettercombat.logic.PlayerAttackHelper", remap = false)
public abstract class ShieldUseItemMixin {
    @Unique
    private static boolean createdelightcore$warned;

    @Inject(method = "getCurrentAttack", at = @At("HEAD"), cancellable = true, require = 1)
    private static void createdelightcore$allowUseItemWithShield(Player player, int comboCount, CallbackInfoReturnable<Object> cir) {
        try {
            if (player == null) {
                return;
            }
            if (!createdelightcore$isHoldingShield(player)) {
                return;
            }
            if (!createdelightcore$isCalledFromDoItemUse()) {
                return;
            }
            cir.setReturnValue(null);
        } catch (Throwable t) {
            if (!createdelightcore$warned) {
                createdelightcore$warned = true;
                CreateDelightCore.LOGGER.warn("[CDC] ShieldUseItemMixin failed, fallback to Better Combat default", t);
            }
        }
    }

    @Unique
    private static boolean createdelightcore$isHoldingShield(Player player) {
        return createdelightcore$isShield(player.getMainHandItem()) || createdelightcore$isShield(player.getOffhandItem());
    }

    @Unique
    private static boolean createdelightcore$isShield(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof ShieldItem) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        // Tetra 的盾是 ModularShieldItem，不继承 ShieldItem，只能按注册名判断
        return id != null && "tetra".equals(id.getNamespace()) && "modular_shield".equals(id.getPath());
    }

    @Unique
    private static boolean createdelightcore$isCalledFromDoItemUse() {
        // Mixin 合并进 Minecraft 的 @Inject 处理器方法名为 handler$<hash>$<modid>$pre_doItemUse，按后缀包含匹配
        for (StackTraceElement element : Thread.currentThread().getStackTrace()) {
            if (element.getMethodName().contains("pre_doItemUse")) {
                return true;
            }
        }
        return false;
    }
}