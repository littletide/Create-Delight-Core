package io.github.jasonsimpart.network;

import io.github.jasonsimpart.content.order.OrderMarketState;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** 客户端缓存：订单市场饱和度数据、服务端下发天数、玩家 ID 与订单声望等级。 */
public final class ClientOrderMarketCache {
    private static volatile OrderMarketState.MarketData data;
    private static volatile long day;
    private static volatile String playerId = "";
    private static volatile int reputationLevel = -1;

    private ClientOrderMarketCache() {
    }

    public static void accept(String raw, long syncedDay, String syncedPlayerId, int syncedReputationLevel) {
        day = syncedDay;
        if (raw == null || raw.isBlank()) {
            data = null;
        } else {
            data = OrderMarketState.MarketData.parse(raw, syncedDay);
        }
        if (syncedReputationLevel >= 1 && syncedPlayerId != null && !syncedPlayerId.isEmpty()) {
            playerId = syncedPlayerId;
            reputationLevel = syncedReputationLevel;
        }
    }

    /** 对应 KJS getClientOrderReputationLevel：玩家 ID 不匹配或无数据时返回 null。 */
    public static Double getReputationLevel() {
        if (playerId.isEmpty() || reputationLevel < 1) {
            return null;
        }
        var player = Minecraft.getInstance().player;
        if (player == null || !player.getUUID().toString().equals(playerId)) {
            return null;
        }
        return (double) Math.max(1, reputationLevel);
    }

    /** 对应 KJS getClientOrderMarketModifier；没有市场数据时返回 null。 */
    public static OrderMarketState.MarketResult getMarketModifier(CompoundTag order) {
        OrderMarketState.MarketData snapshot = data;
        if (snapshot == null) {
            return null;
        }
        if (order == null) {
            return new OrderMarketState.MarketResult();
        }
        ListTag entries = order.getList("entries", Tag.TAG_COMPOUND);
        if (entries.isEmpty()) {
            return new OrderMarketState.MarketResult();
        }
        return OrderMarketState.modifier(snapshot.decayed(day), order);
    }

    public static void clear() {
        data = null;
        day = 0;
        playerId = "";
        reputationLevel = -1;
    }
}