package io.github.jasonsimpart.mixin.quark;

import de.cadentem.quality_food.core.attachments.LevelData;
import de.cadentem.quality_food.util.DropData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.violetmoon.quark.content.tweaks.module.SimpleHarvestModule;

/**
 * 夸克「简单收获」（右键收割）的品质上下文。
 * <p>
 * 夸克自己走 {@code Block.getDrops} 收集掉落，再用
 * {@code Block.popResource(Level, BlockPos, ItemStack)} 逐个丢出。品质食物的
 * {@code BlockMixin} 只在那条 popResource 上补上下文，且补的是「玩家为 null」的版本，
 * 于是右键收割的产物永远拿不到品质。
 * <p>
 * 这里在收割入口先压入带玩家、土壤和坐标的 {@link DropData}，让后续 popResource
 * 走玩家收获的掷骰；退出时还原上一层上下文，避免影响外层掉落。
 */
@Mixin(value = SimpleHarvestModule.class, remap = false)
public abstract class SimpleHarvestModuleMixin {
    @Unique
    private static final ThreadLocal<DropData> createdelightcore$previous = new ThreadLocal<>();

    @Inject(method = "harvestAndReplant", at = @At("HEAD"))
    private static void create_Delight_Core$pushDropData(Level level, BlockPos position, BlockState state,
            LivingEntity entity, InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
        if (level.isClientSide()) {
            return;
        }

        createdelightcore$previous.set(DropData.CURRENT.get());
        DropData.CURRENT.set(new DropData(
                LevelData.get(level, position, true),
                state,
                entity instanceof Player player ? player : null,
                level.getBlockState(position.below()),
                level,
                position.immutable()));
    }

    @Inject(method = "harvestAndReplant", at = @At("RETURN"))
    private static void create_Delight_Core$popDropData(Level level, BlockPos position, BlockState state,
            LivingEntity entity, InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
        if (level.isClientSide()) {
            return;
        }

        DropData previous = createdelightcore$previous.get();
        if (previous == null) {
            DropData.CURRENT.remove();
        } else {
            DropData.CURRENT.set(previous);
        }
        createdelightcore$previous.remove();
    }
}
