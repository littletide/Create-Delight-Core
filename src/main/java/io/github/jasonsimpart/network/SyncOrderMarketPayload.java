package io.github.jasonsimpart.network;

import io.github.jasonsimpart.CreateDelightCore;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 订单市场饱和度 + 客户端声望状态同步（替代原 server_scripts/ported_cdr/custom/system.js 的
 * createdelight_order_market_saturation 数据包）。
 */
public record SyncOrderMarketPayload(String data, long day, String playerId, int reputationLevel)
        implements CustomPacketPayload {
    public static final Type<SyncOrderMarketPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CreateDelightCore.MODID, "sync_order_market"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncOrderMarketPayload> STREAM_CODEC =
            StreamCodec.of((buffer, payload) -> {
                        buffer.writeUtf(payload.data == null ? "" : payload.data);
                        buffer.writeLong(payload.day);
                        buffer.writeUtf(payload.playerId == null ? "" : payload.playerId, 64);
                        buffer.writeVarInt(payload.reputationLevel);
                    },
                    buffer -> new SyncOrderMarketPayload(buffer.readUtf(), buffer.readLong(),
                            buffer.readUtf(64), buffer.readVarInt()));

    @Override
    public Type<SyncOrderMarketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncOrderMarketPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientOrderMarketCache.accept(
                payload.data(), payload.day(), payload.playerId(), payload.reputationLevel()));
    }
}