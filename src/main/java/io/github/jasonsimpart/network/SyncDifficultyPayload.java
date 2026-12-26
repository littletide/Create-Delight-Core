package io.github.jasonsimpart.network;

import io.github.jasonsimpart.CreateDelightCore;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 服务端向客户端同步当前难度值，供 CDC 内置难度 HUD 渲染。 */
public record SyncDifficultyPayload(double value) implements CustomPacketPayload {
    public static final Type<SyncDifficultyPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CreateDelightCore.MODID, "sync_difficulty"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncDifficultyPayload> STREAM_CODEC =
            StreamCodec.of((buffer, payload) -> buffer.writeDouble(payload.value()),
                    buffer -> new SyncDifficultyPayload(buffer.readDouble()));

    @Override
    public Type<SyncDifficultyPayload> type() {
        return TYPE;
    }

    public static void handle(SyncDifficultyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientDifficultyCache.accept(payload.value()));
    }
}