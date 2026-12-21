package dev.shootermode.survival.device.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class PdaSwitch {
    final PdaMapScreen screen;
    final Button chat;
    final Button intercepts;

    private PdaSwitch(PdaMapScreen pdaMapScreen, int i) {
        this.screen = pdaMapScreen;
        int j = pdaMapScreen.viewX + pdaMapScreen.viewW - i;
        int k = pdaMapScreen.viewY + pdaMapScreen.viewH + 8;
        int l = (i - 2) * 4 / 9;
        this.chat = DeviceSkin.key(Component.m_237113_("Чат"), button -> this.select(true), j, k, l, 18);
        this.intercepts = DeviceSkin.key(Component.m_237113_(i >= 96 ? "Перехват" : "Эфир"), button -> this.select(false), j + l + 2, k, i - l - 2, 18);
        pdaMapScreen.pdaAddWidget(this.chat);
        pdaMapScreen.pdaAddWidget(this.intercepts);
    }

    private void select(boolean bl) {
        if (this.screen.pdaComms() && this.screen.pdaChat.showChat() != bl) {
            PdaChatPanel.toggle(this.screen, Minecraft.m_91087_());
        }
    }

    static PdaSwitch install(PdaMapScreen pdaMapScreen) {
        int i = PdaChatAccess.footer(pdaMapScreen.viewW).chat();
        if (i < 60) {
            return null;
        } else {
            PdaSwitch pdaSwitch = new PdaSwitch(pdaMapScreen, i);
            refresh(pdaSwitch);
            return pdaSwitch;
        }
    }

    static void refresh(PdaSwitch pdaSwitch) {
        if (pdaSwitch != null) {
            boolean bl = pdaSwitch.screen.pdaComms();
            boolean bl1 = pdaSwitch.screen.pdaChat.showChat();
            if (pdaSwitch.screen.playerChat != null) {
                pdaSwitch.screen.playerChat.f_93624_ = false;
            }

            pdaSwitch.chat.f_93624_ = pdaSwitch.intercepts.f_93624_ = bl;
            pdaSwitch.chat.f_93623_ = bl && !bl1;
            pdaSwitch.intercepts.f_93623_ = bl && bl1;
        }
    }
}
