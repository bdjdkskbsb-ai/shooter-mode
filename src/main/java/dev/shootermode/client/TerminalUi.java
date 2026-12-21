package dev.shootermode.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class TerminalUi {
    static final int TEXT = -987416;
    static final int MUTED = -4274505;
    static final int ACCENT = -614066;
    static final int LINE = -11050922;
    static final int PANEL = -14472668;
    static final int DARK = -15196389;
    static final int ERROR = -24179;
    private static final int HOT = -12110293;
    private static final int INK = -14410472;

    private TerminalUi() {
    }

    static void panel(GuiGraphics guiGraphics, int i, int j, int k, int l, int m, int n) {
        if (k >= 3 && l >= 3) {
            int o = Math.min(8, Math.min(k, l) / 3);
            chamfer(guiGraphics, i, j, k, l, o, n);
            chamfer(guiGraphics, i + 1, j + 1, k - 2, l - 2, Math.max(0, o - 1), m);
        }
    }

    private static void chamfer(GuiGraphics guiGraphics, int i, int j, int k, int l, int m, int n) {
        guiGraphics.m_280509_(i, j + m, i + k, j + l, n);

        for (int o = 0; o < m; o++) {
            guiGraphics.m_280509_(i, j + o, i + k - m + o, j + o + 1, n);
        }
    }

    static void label(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k, int l) {
        if (k > 0) {
            String string1 = font.m_92834_(string, k);
            if (!string1.equals(string) && k > font.m_92895_("…")) {
                string1 = font.m_92834_(string, k - font.m_92895_("…")) + "…";
            }

            guiGraphics.m_280056_(font, string1, i, j, l, false);
        }
    }

    static Button button(int i, int j, int k, int l, String string, final boolean bl, final boolean bl1, Runnable runnable) {
        return new Button(i, j, k, l, Component.m_237113_(string), button -> runnable.run(), supplier -> supplier.get()) {
            @Override
            public void m_87963_(GuiGraphics guiGraphics, int s, int t, float f) {
                int m = this.m_252754_();
                int n = this.m_252907_();
                int o = this.m_5711_();
                int p = this.m_93694_();
                boolean bl2 = this.m_198029_();
                int q = !this.f_93623_ ? -15196389 : (bl1 ? (bl2 ? -17288 : -614066) : (!bl && !bl2 ? -14472668 : -12110293));
                int r = !this.f_93623_ || !bl2 && !bl && !bl1 ? -11050922 : -614066;
                TerminalUi.panel(guiGraphics, m, n, o, p, q, r);
                if (bl && this.f_93623_) {
                    guiGraphics.m_280509_(m + 1, n + 1, m + 3, n + p - 1, -614066);
                }

                if (bl2 && this.f_93623_) {
                    guiGraphics.m_280509_(m + 4, n + p - 2, m + o - 3, n + p - 1, bl1 ? -14410472 : -614066);
                }

                TerminalUi.label(
                    guiGraphics,
                    Minecraft.m_91087_().f_91062_,
                    this.m_6035_().getString(),
                    m + 7,
                    n + (p - 8) / 2,
                    o - 14,
                    !this.f_93623_ ? -4274505 : (bl1 ? -14410472 : (bl ? -614066 : -987416))
                );
            }
        };
    }
}
