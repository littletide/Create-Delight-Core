package io.github.jasonsimpart.client.tetra;

import io.github.jasonsimpart.CreateDelightCore;
import net.neoforged.fml.ModList;
import se.mickelus.tetra.blocks.workbench.gui.WorkbenchStatsGui;
import se.mickelus.tetra.effect.ItemEffect;
import se.mickelus.tetra.gui.stats.StatsHelper;
import se.mickelus.tetra.gui.stats.bar.GuiStatBar;
import se.mickelus.tetra.gui.stats.getter.LabelGetterBasic;
import se.mickelus.tetra.gui.stats.getter.StatFormat;
import se.mickelus.tetra.gui.stats.getter.StatGetterEffectEfficiency;
import se.mickelus.tetra.gui.stats.getter.StatGetterEffectLevel;
import se.mickelus.tetra.gui.stats.getter.TooltipGetterMultiValue;
import se.mickelus.tetra.items.modular.impl.holo.gui.craft.HoloStatsGui;

/**
 * 黑骑士 6 个 Tetra 效果在工作台 / 全息界面的属性条（对应 CDR 的 effectInWorkbench.js 写法，Java 版）。
 * 条会加进 WorkbenchStatsGui / HoloStatsGui 的 staticBars 列表，只在装了 Tetra 时调用。
 */
public final class TetraBlackKnightStatsBars {
    private static final String TETRA_MOD_ID = "tetra";

    private TetraBlackKnightStatsBars() {
    }

    public static void register() {
        if (!ModList.get().isLoaded(TETRA_MOD_ID)) {
            return;
        }
        registerBar("dark_flame", 4);
        registerBar("rage_soul", 4);
        registerBar("frost_tooth", 6);
        registerBar("dragon_fire", 6);
        registerBar("solar_guard", 6);
        registerBar("ghoststeel", 4);
    }

    private static void registerBar(String name, double max) {
        ItemEffect effect = ItemEffect.get(CreateDelightCore.MODID + ":" + name);
        StatGetterEffectLevel levelGetter = new StatGetterEffectLevel(effect, 1);
        StatGetterEffectEfficiency efficiencyGetter = new StatGetterEffectEfficiency(effect, 1.0D);
        String key = CreateDelightCore.MODID + ".effect." + name;
        GuiStatBar bar = new GuiStatBar(
                0, 0, StatsHelper.barLength,
                key + ".name", 0, max, false,
                levelGetter, LabelGetterBasic.integerLabel,
                new TooltipGetterMultiValue(key + ".tooltip",
                        StatsHelper.withStats(levelGetter, efficiencyGetter),
                        StatsHelper.withFormat(StatFormat.noDecimal, StatFormat.noDecimal)));
        WorkbenchStatsGui.addBar(bar);
        HoloStatsGui.addBar(bar);
    }
}