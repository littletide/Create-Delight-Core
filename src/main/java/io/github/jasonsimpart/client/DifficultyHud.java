package io.github.jasonsimpart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.jasonsimpart.Config;
import io.github.jasonsimpart.network.ClientDifficultyCache;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** 屏幕左侧的难度等级名称与进度条（从 KubeJS render_difficulty_gui.js 迁入 CDC）。 */
public final class DifficultyHud {
    private static final ResourceLocation BAR_BASE =
            ResourceLocation.fromNamespaceAndPath("createdelightcore", "textures/gui/difficulty_progress_bar.png");
    private static final ResourceLocation BAR_UNDER =
            ResourceLocation.fromNamespaceAndPath("createdelightcore", "textures/gui/difficulty_progress_bar_under.png");
    private static final ResourceLocation BAR_OVER =
            ResourceLocation.fromNamespaceAndPath("createdelightcore", "textures/gui/difficulty_progress_bar_over.png");

    private static final double[] TIER_THRESHOLDS = {0.0, 100.0, 200.0, 300.0, 450.0, 600.0};
    private static final int[][] TIER_COLORS = {
            {173, 216, 230},
            {204, 255, 204},
            {255, 204, 77},
            {255, 153, 153},
            {255, 128, 128}
    };
    private static final int[][] TIER_TEXT_COLORS = {
            {200, 200, 200},
            {173, 216, 230},
            {204, 255, 204},
            {255, 204, 77},
            {255, 153, 153},
            {255, 128, 128},
            {200, 70, 70}
    };

    private DifficultyHud() {
    }

    public static void render(GuiGraphics guiGraphics, DeltaTracker partialTick) {
        if (!Config.isDifficultyHudVisible()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;

        int tier = tier();
        float process = process(tier);
        int windowWidth = guiGraphics.guiWidth();
        int windowHeight = guiGraphics.guiHeight();
        int textureWidth = 8;
        int textureHeight = 32;

        int[] textColor = TIER_TEXT_COLORS[Math.min(tier, TIER_TEXT_COLORS.length - 1)];
        int color = (textColor[0] << 16) | (textColor[1] << 8) | textColor[2];
        guiGraphics.drawString(minecraft.font,
                Component.translatable("difficulty.createdelight.tier." + tier),
                (int) (windowWidth * 0.02 + 14), (int) (windowHeight * 0.5 - 10), color, false);

        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        try {
            pose.translate(windowWidth * 0.02, windowHeight * 0.5, 0.0);
            pose.mulPose(Axis.ZP.rotation((float) Math.PI));

            int x = -textureWidth / 2;
            // 与 RenderJS drawTexture 的参数映射保持一致：vOffset 传贴图高度，依赖原版贴图重复采样。
            blit(guiGraphics, BAR_UNDER, x, textureHeight, textureWidth, textureHeight);
            blit(guiGraphics, BAR_OVER, x, textureHeight, textureWidth, textureHeight);

            for (int index = 0; index < tier - 1; index++) {
                setColor(guiGraphics, TIER_COLORS[index]);
                blit(guiGraphics, BAR_BASE, x, textureHeight, textureWidth, textureHeight);
            }
            if (tier > 0 && tier != TIER_THRESHOLDS.length) {
                setColor(guiGraphics, TIER_COLORS[tier - 1]);
                blit(guiGraphics, BAR_BASE, x, textureHeight, textureWidth, (int) (textureHeight * process));
            }
        } finally {
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            pose.popPose();
        }
    }

    private static void blit(GuiGraphics guiGraphics, ResourceLocation texture, int x, int textureHeight,
                             int width, int height) {
        if (width <= 0 || height <= 0) return;
        guiGraphics.blit(texture, x, 0, 0, 0.0F, (float) textureHeight, width, height, width, textureHeight);
    }

    private static void setColor(GuiGraphics guiGraphics, int[] rgb) {
        guiGraphics.setColor(rgb[0] / 255.0F, rgb[1] / 255.0F, rgb[2] / 255.0F, 1.0F);
    }

    private static int tier() {
        double value = ClientDifficultyCache.get();
        for (int index = 0; index < TIER_THRESHOLDS.length; index++) {
            if (value <= TIER_THRESHOLDS[index]) return index;
        }
        return TIER_THRESHOLDS.length;
    }

    private static float process(int tier) {
        double value = ClientDifficultyCache.get();
        if (tier > 0 && tier != TIER_THRESHOLDS.length) {
            return (float) ((value - TIER_THRESHOLDS[tier - 1])
                    / (TIER_THRESHOLDS[tier] - TIER_THRESHOLDS[tier - 1]));
        }
        return tier == TIER_THRESHOLDS.length ? 1.0F : 0.0F;
    }
}