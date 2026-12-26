package io.github.jasonsimpart.content.order;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** 读取 KJS 生成的订单 / 草稿 CompoundTag 时的容错数值与列表工具。 */
public final class OrderNbt {
    private OrderNbt() {
    }

    public static Double optNumber(CompoundTag tag, String key) {
        if (tag == null) {
            return null;
        }
        Tag value = tag.get(key);
        if (value instanceof NumericTag numeric) {
            double number = numeric.getAsDouble();
            return Double.isFinite(number) ? number : null;
        }
        return null;
    }

    public static double number(CompoundTag tag, String key, double fallback) {
        Double value = optNumber(tag, key);
        return value == null ? fallback : value;
    }

    public static int intValue(CompoundTag tag, String key, int fallback) {
        Double value = optNumber(tag, key);
        return value == null ? fallback : (int) Math.round(value);
    }

    public static String optString(CompoundTag tag, String key) {
        if (tag == null || !tag.contains(key, Tag.TAG_STRING)) {
            return null;
        }
        String value = tag.getString(key);
        return value.isBlank() ? null : value;
    }

    public static String string(CompoundTag tag, String key, String fallback) {
        String value = optString(tag, key);
        return value == null ? fallback : value;
    }

    public static List<String> stringList(CompoundTag tag, String key) {
        List<String> values = new ArrayList<>();
        if (tag == null || !tag.contains(key, Tag.TAG_LIST)) {
            return values;
        }
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        for (int index = 0; index < list.size(); index++) {
            String value = list.getString(index);
            if (!value.isBlank()) {
                values.add(value);
            }
        }
        return values;
    }

    public static ListTag stringListTag(List<String> values) {
        ListTag list = new ListTag();
        if (values != null) {
            for (String value : values) {
                if (value != null) {
                    list.add(StringTag.valueOf(value));
                }
            }
        }
        return list;
    }
}