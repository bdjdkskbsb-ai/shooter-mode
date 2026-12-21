package dev.shootermode.survival.device.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class DeviceSkin {
    private static final ResourceLocation ATLAS = new ResourceLocation("shootermode", "textures/gui/pda_bezel.png");
    private static final ResourceLocation RECEIVER = new ResourceLocation("shootermode", "textures/gui/radio_bezel.png");
    static final int INK = -987418;
    static final int MUTED = -3421503;
    static final int AMBER = -799875;
    static final int ICE = -5710593;

    private DeviceSkin() {
    }

    static void panel(GuiGraphics guiGraphics, int i, int j, int k, int l, boolean bl) {
        if (k > 0 && l > 0) {
            guiGraphics.m_280509_(i - 3, j - 1, i + k + 3, j + l + 3, -436207616);
            ResourceLocation resourceLocation = bl ? RECEIVER : ATLAS;
            int m = Math.min(9, k / 3);
            int n = Math.min(9, l / 3);
            int[] o = new int[]{i, i + m, i + k - m, i + k};
            int[] p = new int[]{j, j + n, j + l - n, j + l};
            int[] q = new int[]{0, 17, 239, 256};

            for (int r = 0; r < 3; r++) {
                for (int s = 0; s < 3; s++) {
                    guiGraphics.m_280411_(
                        resourceLocation, o[r], p[s], o[r + 1] - o[r], p[s + 1] - p[s], q[r], q[s], q[r + 1] - q[r], q[s + 1] - q[s], 256, 256
                    );
                }
            }

            guiGraphics.m_280637_(i + 4, j + 4, k - 8, l - 8, -9933719);
            guiGraphics.m_280637_(i + 6, j + 6, k - 12, l - 12, -15592172);
            rivet(guiGraphics, i + 7, j + 7);
            rivet(guiGraphics, i + k - 8, j + 7);
            rivet(guiGraphics, i + 7, j + l - 8);
            rivet(guiGraphics, i + k - 8, j + l - 8);
        }
    }

    private static void rivet(GuiGraphics guiGraphics, int i, int j) {
        guiGraphics.m_280509_(i - 1, j - 1, i + 2, j + 2, -15131621);
        guiGraphics.m_280509_(i - 1, j - 1, i + 1, j, -5130577);
        guiGraphics.m_280509_(i, j + 1, i + 2, j + 2, -10920617);
    }

    static void well(GuiGraphics guiGraphics, int i, int j, int k, int l, boolean bl) {
        if (k > 0 && l > 0) {
            guiGraphics.m_280509_(i - 1, j - 1, i + k + 1, j + l + 1, -16184565);
            guiGraphics.m_280509_(i, j, i + k, j + l, bl ? -15523026 : -15263208);
            guiGraphics.m_280509_(i, j, i + k, j + 1, bl ? -12492424 : -11513012);
            guiGraphics.m_280509_(i, j + l - 1, i + k, j + l, -13354955);
        }
    }

    static void topRail(GuiGraphics guiGraphics, int i, int j, int k, boolean bl) {
        if (k > 0) {
            guiGraphics.m_280509_(i, j, i + k, j + 15, -636086249);
            guiGraphics.m_280509_(i, j + 14, i + k, j + 15, -10131103);
            guiGraphics.m_280509_(i + 1, j + 2, i + 2, j + 13, bl ? -7943699 : -2441075);
        }
    }

    static Button tab(Component component, OnPress onPress, int i, int j, int k, int l) {
        return new DeviceSkin.Key(component, onPress, i, j, k, l, true);
    }

    static Button key(Component component, OnPress onPress, int i, int j, int k, int l) {
        return new DeviceSkin.Key(component, onPress, i, j, k, l, false);
    }

    private static final class Key extends Button {
        private final boolean tab;

        private Key(Component component, OnPress onPress, int i, int j, int k, int l, boolean bl) {
            super(i, j, k, l, component, onPress, f_252438_);
            this.tab = bl;
        }

        @Override
        protected void m_87963_(GuiGraphics guiGraphics, int n, int o, float f) {
            int i = this.m_252754_();
            int j = this.m_252907_();
            int k = this.m_5711_();
            int l = this.m_93694_();
            boolean bl = this.tab && !this.f_93623_;
            boolean bl1 = this.f_93623_ && this.m_198029_();
            guiGraphics.m_280509_(i, j, i + k, j + l, -15657966);
            guiGraphics.m_280509_(i + 1, j + 1, i + k - 1, j + l - 1, bl ? -12500937 : (bl1 ? -12828096 : -14210263));
            guiGraphics.m_280509_(i + 1, j + 1, i + k - 1, j + 2, bl ? -2837128 : (bl1 ? -6375509 : -10919331));
            if (this.tab) {
                guiGraphics.m_280509_(i + 3, j + (l - 4) / 2, i + 5, j + (l + 4) / 2, bl ? -865664 : -9603473);
            }

            Font font = Minecraft.m_91087_().f_91062_;
            String string = font.m_92834_(this.m_6035_().getString(), Math.max(0, k - (this.tab ? 12 : 5)));
            int m = this.tab ? i + 8 : i + (k - font.m_92895_(string)) / 2;
            guiGraphics.m_280056_(font, string, m, j + (l - 9) / 2 + 1, bl ? -799875 : (this.f_93623_ ? -987418 : -8222076), false);
        }
    }
}
