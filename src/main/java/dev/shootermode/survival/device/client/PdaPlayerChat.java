package dev.shootermode.survival.device.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class PdaPlayerChat extends ChatScreen {
    private final PdaMapScreen back;
    private final ClientLevel level;
    private final ClientPacketListener connection;
    private final LocalPlayer player;

    private PdaPlayerChat(PdaMapScreen pdaMapScreen, Minecraft minecraft) {
        super("");
        this.back = pdaMapScreen;
        this.level = minecraft.f_91073_;
        this.connection = minecraft.m_91403_();
        this.player = minecraft.f_91074_;
    }

    static boolean allowed(Minecraft minecraft) {
        return minecraft != null
            && minecraft.f_91073_ != null
            && minecraft.m_91403_() != null
            && minecraft.f_91074_ != null
            && minecraft.f_91074_.m_6084_()
            && minecraft.m_168022_().m_142594_(minecraft.m_91090_());
    }

    static void open(PdaMapScreen pdaMapScreen, Minecraft minecraft) {
        if (minecraft != null && minecraft.f_91080_ == pdaMapScreen && allowed(minecraft)) {
            minecraft.m_91152_(new PdaPlayerChat(pdaMapScreen, minecraft));
        }
    }

    private void returnIfVanillaClosed() {
        Minecraft minecraft = this.f_96541_;
        if (minecraft != null
            && minecraft.f_91080_ == null
            && PdaChatAccess.sameSession(
                this.level,
                minecraft.f_91073_,
                this.connection,
                minecraft.m_91403_(),
                this.player,
                minecraft.f_91074_,
                minecraft.f_91074_ != null && minecraft.f_91074_.m_6084_()
            )) {
            minecraft.m_91152_(this.back);
        }
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        boolean bl = this.f_96541_ != null && this.f_96541_.f_91080_ == this;
        boolean bl1 = super.m_7933_(i, j, k);
        if (bl && bl1) {
            this.returnIfVanillaClosed();
        }

        return bl1;
    }

    @Override
    public void m_7379_() {
        boolean bl = this.f_96541_ != null && this.f_96541_.f_91080_ == this;
        super.m_7379_();
        if (bl) {
            this.returnIfVanillaClosed();
        }
    }

    @Override
    public void m_86600_() {
        super.m_86600_();
        if (this.f_96541_ != null && this.f_96541_.f_91080_ == this && !allowed(this.f_96541_)) {
            this.m_7379_();
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        super.m_88315_(guiGraphics, i, j, f);
        int k = this.f_96543_ / 2;
        byte b = 8;
        MutableComponent mutableComponent = Component.m_237115_("gui.shootermode.pda.player_chat_return");
        int l = this.f_96547_.m_92852_(mutableComponent);
        if (l + 14 <= this.f_96543_) {
            guiGraphics.m_280509_(k - l / 2 - 6, b - 2, k + (l + 1) / 2 + 6, b + 11, -870899687);
            guiGraphics.m_280653_(this.f_96547_, mutableComponent, k, b, -1390195);
        }
    }
}
