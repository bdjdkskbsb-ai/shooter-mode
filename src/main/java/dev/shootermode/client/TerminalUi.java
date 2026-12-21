package dev.shootermode.client;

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
        FieldInk.panel(guiGraphics, i, j, k, l, m, n);
}

    static void label(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k, int l) {
        FieldInk.text(guiGraphics, string, i, j+0.45f, k, l);
}

    static Button button(int i, int j, int k, int l, String string, final boolean bl, final boolean bl1, Runnable runnable) {
        return new Button(i, j, k, l, Component.m_237113_(string), button -> runnable.run(), supplier -> supplier.get()) {
            @Override
            public void m_87963_(GuiGraphics guiGraphics, int s, int t, float f) {
                FieldInk.action(guiGraphics, this.m_252754_(), this.m_252907_(), this.m_5711_(), this.m_93694_(),
                    this.m_6035_().getString(), this.f_93623_, this.m_198029_(), bl, bl1);
}
        };
    }
}
