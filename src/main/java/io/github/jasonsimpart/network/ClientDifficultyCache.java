package io.github.jasonsimpart.network;

/** 客户端缓存的当前难度值（由服务端 SyncDifficultyPayload 更新）。 */
public final class ClientDifficultyCache {
    private static volatile double value;

    private ClientDifficultyCache() {
    }

    public static void accept(double difficulty) {
        if (Double.isFinite(difficulty)) {
            value = Math.max(0.0, difficulty);
        }
    }

    public static double get() {
        return value;
    }

    public static void clear() {
        value = 0.0;
    }
}