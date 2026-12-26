package io.github.jasonsimpart.content.order;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.jasonsimpart.content.order.data.OrderDataManager;
import io.github.jasonsimpart.content.order.data.OrderMarketSaturationData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

/** 订单市场饱和度的服务端读取与客户端/服务端共用的倍率计算。 */
public final class OrderMarketState {
    private OrderMarketState() {
    }

    public record MarketData(long lastDay, Map<String, Double> categories, Map<String, Double> customers) {
        public static MarketData create(long day) {
            return new MarketData(day, Map.of(), Map.of());
        }

        public MarketData decayed(long day) {
            long elapsed = Math.max(0L, day - lastDay);
            if (elapsed <= 0L) {
                return new MarketData(day, new HashMap<>(categories), new HashMap<>(customers));
            }
            OrderMarketSaturationData config = OrderDataManager.marketSaturation();
            double factor = Math.pow(config.decayPerDay(), elapsed);
            Map<String, Double> nextCategories = decayMap(categories, factor);
            Map<String, Double> nextCustomers = decayMap(customers, factor);
            return new MarketData(day, nextCategories, nextCustomers);
        }

        private static Map<String, Double> decayMap(Map<String, Double> source, double factor) {
            Map<String, Double> result = new HashMap<>();
            source.forEach((key, value) -> {
                double scaled = value * factor;
                if (scaled >= 0.01D) {
                    result.put(key, scaled);
                }
            });
            return result;
        }

        public static MarketData parse(String raw, long fallbackDay) {
            if (raw == null || raw.isBlank()) {
                return create(fallbackDay);
            }
            try {
                JsonElement element = JsonParser.parseString(raw);
                if (!element.isJsonObject()) {
                    return create(fallbackDay);
                }
                JsonObject object = element.getAsJsonObject();
                long lastDay = fallbackDay;
                if (object.has("lastDay") && object.get("lastDay").isJsonPrimitive()) {
                    try {
                        lastDay = (long) Math.floor(object.get("lastDay").getAsDouble());
                    } catch (RuntimeException ignored) {
                        lastDay = fallbackDay;
                    }
                }
                return new MarketData(lastDay, readMap(object, "categories"), readMap(object, "customers"));
            } catch (RuntimeException ignored) {
                return create(fallbackDay);
            }
        }

        private static Map<String, Double> readMap(JsonObject object, String key) {
            Map<String, Double> result = new HashMap<>();
            if (!object.has(key) || !object.get(key).isJsonObject()) {
                return result;
            }
            for (Map.Entry<String, JsonElement> entry : object.getAsJsonObject(key).entrySet()) {
                try {
                    double value = entry.getValue().getAsDouble();
                    if (Double.isFinite(value)) {
                        result.put(entry.getKey(), value);
                    }
                } catch (RuntimeException ignored) {
                }
            }
            return result;
        }
    }

    public static final class MarketResult {
        public double multiplier = 1.0D;
        public double bonus;
        public double consumedBonus;
        public double rawConsumption;
        public boolean saturated;
        public double categoryPressure;
        public double customerPressure;
        public Double marketMultiplierFloor;
        public boolean floorApplied;

        public MarketResult copy() {
            MarketResult copy = new MarketResult();
            copy.multiplier = multiplier;
            copy.bonus = bonus;
            copy.consumedBonus = consumedBonus;
            copy.rawConsumption = rawConsumption;
            copy.saturated = saturated;
            copy.categoryPressure = categoryPressure;
            copy.customerPressure = customerPressure;
            copy.marketMultiplierFloor = marketMultiplierFloor;
            copy.floorApplied = floorApplied;
            return copy;
        }
    }

    public static long getDay(ServerPlayer player) {
        return Math.floorDiv(player.level().getDayTime(), 24000L);
    }

    public static MarketData read(ServerPlayer player) {
        long day = getDay(player);
        String raw = OrderPlayerData.getMarketSaturationRaw(player);
        if (raw == null || raw.isEmpty()) {
            return MarketData.create(day);
        }
        return MarketData.parse(raw, day);
    }

    /** 对应 KJS Order.marketSaturation.getModifier（传入已经 decayed 的数据）。 */
    public static MarketResult modifier(MarketData decayed, CompoundTag order) {
        ListTag entries = order == null ? new ListTag() : order.getList("entries", Tag.TAG_COMPOUND);
        if (order == null || entries.isEmpty()) {
            return applyPolicy(order, new MarketResult());
        }
        double categoryPressure = 0.0D;
        for (int index = 0; index < entries.size(); index++) {
            String id = entries.getCompound(index).getString("id");
            categoryPressure += decayed.categories().getOrDefault(id, 0.0D);
        }
        categoryPressure /= Math.max(1, entries.size());
        double customerPressure = decayed.customers().getOrDefault(order.getString("type"), 0.0D);

        OrderMarketSaturationData config = OrderDataManager.marketSaturation();
        double maxBonus = Math.max(0.0D, config.maxBonus());
        double rawConsumption = categoryPressure * config.categoryPenalty()
                + customerPressure * config.customerPenalty();
        double consumedBonus = Math.min(maxBonus, Math.max(0.0D, rawConsumption));
        double availableBonus = Math.max(0.0D, maxBonus - consumedBonus);

        MarketResult result = new MarketResult();
        result.multiplier = 1.0D + availableBonus;
        result.bonus = availableBonus;
        result.consumedBonus = consumedBonus;
        result.rawConsumption = rawConsumption;
        result.saturated = rawConsumption >= maxBonus - 0.0001D;
        result.categoryPressure = categoryPressure;
        result.customerPressure = customerPressure;
        return applyPolicy(order, result);
    }

    public static MarketResult applyPolicy(CompoundTag order, MarketResult result) {
        if (result == null) {
            return null;
        }
        Double floor = null;
        if (order != null && order.contains("generationSpec", Tag.TAG_COMPOUND)) {
            floor = OrderNbt.optNumber(order.getCompound("generationSpec"), "marketMultiplierFloor");
        }
        if (floor == null || !Double.isFinite(floor) || floor <= 1.0D) {
            return result;
        }
        floor = Math.max(1.0D, Math.min(2.0D, floor));
        result.marketMultiplierFloor = floor;
        if (result.multiplier + 0.0001D < floor) {
            result.multiplier = floor;
            result.bonus = floor - 1.0D;
            result.floorApplied = true;
        }
        return result;
    }
}