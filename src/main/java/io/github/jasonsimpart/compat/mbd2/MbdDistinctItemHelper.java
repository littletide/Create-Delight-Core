package io.github.jasonsimpart.compat.mbd2;

import com.lowdragmc.lowdraglib2.misc.ItemStackTransfer;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 合金电炉输入槽的「独占容量」：同种物品（按组件精确比较）最多只占一个槽位。
 *
 * <p>MBD2 自带的能力包装 {@code ItemHandlerWrapper} 只在 {@code allowSameItems=true} 时对
 * 管道/漏斗的 {@code IItemHandler#insertItem} 做了独占判断；但 GUI 槽位（{@code ItemHandlerSlot} 绑的是原始
 * {@code storage}）、AutoIO（{@code ItemHandlerHelper.insertItemStacked}）和地面拾取都直接走
 * {@code storage.insertItem}，所以会出现「a 槽 58 个铁，Shift 补 64 时 b 槽一起吃下 58 个」。
 *
 * <p>NeoForge 的 {@code ItemStackHandler#insertItem} 在写入前会调用 {@code isItemValid(slot, stack)}，
 * 因此只要在 {@link ItemStackTransfer#isItemValid(int, ItemStack)} 的返回值上叠加本规则
 * （见 {@code ItemStackTransferDistinctMixin}），所有写入路径一次性统一，且只对 {@link #enable} 标记过的库存生效。
 */
public final class MbdDistinctItemHelper {
    /** 身份语义的弱引用集合：机器损坏后库存可被回收，不阻止 GC，也不会和别的库存混淆。 */
    private static final Set<ItemStackTransfer> DISTINCT_STORAGES =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private MbdDistinctItemHelper() {}

    public static void enable(ItemStackTransfer storage) {
        if (storage != null) DISTINCT_STORAGES.add(storage);
    }

    public static boolean isDistinct(ItemStackTransfer storage) {
        return DISTINCT_STORAGES.contains(storage);
    }

    /**
     * 独占规则下的可插入性：
     * <ul>
     *   <li>目标槽已有同类组件物品 → 允许（继续叠加到槽上限）；</li>
     *   <li>目标槽已有不同物品 → 拒绝；</li>
     *   <li>目标槽为空但其它槽已有同类组件物品 → 拒绝（不能另起一槽）。</li>
     * </ul>
     */
    public static boolean canInsert(ItemStackTransfer storage, int slot, ItemStack stack) {
        if (stack.isEmpty() || slot < 0 || slot >= storage.getSlots()) return false;
        ItemStack existing = storage.getStackInSlot(slot);
        if (!existing.isEmpty()) {
            return ItemStack.isSameItemSameComponents(existing, stack);
        }
        for (int i = 0; i < storage.getSlots(); i++) {
            if (i == slot) continue;
            ItemStack other = storage.getStackInSlot(i);
            if (!other.isEmpty() && ItemStack.isSameItemSameComponents(other, stack)) {
                return false;
            }
        }
        return true;
    }
}