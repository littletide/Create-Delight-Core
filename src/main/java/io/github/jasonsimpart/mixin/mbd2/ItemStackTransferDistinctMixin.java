package io.github.jasonsimpart.mixin.mbd2;

import com.lowdragmc.lowdraglib2.misc.ItemStackTransfer;
import io.github.jasonsimpart.compat.mbd2.MbdDistinctItemHelper;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在 LDLib2 的 {@link ItemStackTransfer#isItemValid(int, ItemStack)} 返回值上叠加合金电炉输入槽的独占规则。
 * NeoForge 的 {@code ItemStackHandler#insertItem} 写入前会检查 {@code isItemValid}，因此 GUI 槽位、
 * Shift 快速移动、AutoIO、地面拾取与能力包装都会走同一条判断；未标记的库存行为不变。
 */
@Mixin(value = ItemStackTransfer.class, remap = false)
public abstract class ItemStackTransferDistinctMixin {
    @Inject(method = "isItemValid(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"), cancellable = true, remap = false)
    private void cdc$enforceDistinctCapacity(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        ItemStackTransfer self = (ItemStackTransfer) (Object) this;
        if (MbdDistinctItemHelper.isDistinct(self) && !MbdDistinctItemHelper.canInsert(self, slot, stack)) {
            cir.setReturnValue(false);
        }
    }
}