package io.github.jasonsimpart.mixin.farmersrespite;

import com.farmersrespite.common.block.TeaBushBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * 农夫暇事旧茶树（{@link TeaBushBlock}）收获时，把绿/黄/红茶生叶统一替换为幽幽茶香的生茶叶（youkaishomecoming:tea_leaves）。
 * <p>
 * 1.21.1 / FR 3.0.1 适配：1.20.1 的目标方法 {@code use} 在 1.21.1 拆成了 {@code useItemOn(ItemStack, BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)}；
 * 该方法内共有 6 处 {@code new ItemStack(ItemLike, int)}（5 处茶叶 + 1 处木棍），@ModifyArg 用 require=6 / allow=6 锁定同一签名的全部调用，
 * 木棍分支因为不是 farmersrespite 的茶叶 id 而原样返回。茶树本体与采摘生命周期不动。
 */
@Mixin(TeaBushBlock.class)
public abstract class TeaBushBlockMixin {
    @Unique
    private static final ResourceLocation createdelightcore$rawTea =
            ResourceLocation.fromNamespaceAndPath("youkaishomecoming", "tea_leaves");

    @ModifyArg(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;<init>(Lnet/minecraft/world/level/ItemLike;I)V"),
            index = 0, require = 6, allow = 6)
    private ItemLike createdelightcore$harvestRawTea(ItemLike original) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(original.asItem());
        if (id != null && "farmersrespite".equals(id.getNamespace())
                && ("green_tea_leaves".equals(id.getPath())
                || "yellow_tea_leaves".equals(id.getPath())
                || "black_tea_leaves".equals(id.getPath()))
                && BuiltInRegistries.ITEM.containsKey(createdelightcore$rawTea)) {
            return BuiltInRegistries.ITEM.get(createdelightcore$rawTea);
        }
        return original;
    }
}