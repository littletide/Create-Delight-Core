package io.github.jasonsimpart.content.order;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** 读写 KubeJS 的 player.persistentData（声望、市场饱和、凭证发放标记），保证与剩余 KJS 脚本互通。 */
public final class OrderPlayerData {
    private OrderPlayerData() {
    }

    public static CompoundTag kubeJsPersistentData(ServerPlayer player) {
        try {
            Object value = player.getClass().getMethod("kjs$getPersistentData").invoke(player);
            if (value instanceof CompoundTag tag) {
                return tag;
            }
        } catch (ReflectiveOperationException | SecurityException ignored) {
        }
        return player.getPersistentData();
    }

    public static int getReputationRaw(ServerPlayer player) {
        CompoundTag data = kubeJsPersistentData(player);
        int value = data.getInt(OrderRules.REPUTATION_KEY);
        if (value < 0) {
            data.putInt(OrderRules.REPUTATION_KEY, 0);
            return 0;
        }
        return value;
    }

    public static int getReputationLevel(ServerPlayer player) {
        return OrderRules.reputationLevelByValue(getReputationRaw(player));
    }

    public static boolean isCertificateIssued(ServerPlayer player) {
        return kubeJsPersistentData(player).getBoolean(OrderRules.CERTIFICATE_ISSUED_KEY);
    }

    public static void markCertificateIssued(ServerPlayer player) {
        kubeJsPersistentData(player).putBoolean(OrderRules.CERTIFICATE_ISSUED_KEY, true);
    }

    public static String getMarketSaturationRaw(ServerPlayer player) {
        return kubeJsPersistentData(player).getString(OrderDataManagerBridge.storageKey());
    }

    public static void setMarketSaturationRaw(ServerPlayer player, String json) {
        kubeJsPersistentData(player).putString(OrderDataManagerBridge.storageKey(), json);
    }

    /** 独立小桥接，避免本类直接链接数据管理器时出现静态初始化顺序问题。 */
    private static final class OrderDataManagerBridge {
        private static String storageKey() {
            return io.github.jasonsimpart.content.order.data.OrderDataManager.marketSaturation().storageKey();
        }
    }
}