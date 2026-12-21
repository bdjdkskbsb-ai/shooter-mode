package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.device.client.OffhandDeviceOpen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.EventPriority;

final class FieldDeviceHud {
    private static LocalPlayer owner;
    private static int stored;
    private static int wait;
    private static int pending;

    private FieldDeviceHud() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(FieldDeviceHud::handleKey);
        MinecraftForge.EVENT_BUS.addListener(FieldDeviceHud::tick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FieldDeviceHud::use);
    }

    private static boolean active(Minecraft minecraft) {
        return minecraft.f_91074_ != null
            && minecraft.f_91073_ != null
            && minecraft.m_91403_() != null
            && minecraft.f_91080_ == null
            && minecraft.m_91294_()
            && minecraft.m_91288_() == minecraft.f_91074_
            && minecraft.f_91074_.m_6084_()
            && !minecraft.f_91074_.m_5833_()
            && !minecraft.f_91074_.m_7500_()
            && !ClientState.inMatch()
            && FieldUiState.enabled(minecraft);
    }

    private static void track(Minecraft minecraft) {
        if (owner != minecraft.f_91074_) {
            owner = minecraft.f_91074_;
            pending = 0;
            wait = 0;
            stored = 0;
        }
    }

    private static void drain(Minecraft minecraft, int i) {
        Key key = Type.KEYSYM.m_84895_(48 + i);

        for (KeyMapping keyMapping : minecraft.f_91066_.f_92056_) {
            if (keyMapping.getKeyModifier() == KeyModifier.NONE && key.equals(keyMapping.getKey())) {
                while (keyMapping.m_90859_()) {
                }
            }
        }
    }

    private static void tick(ClientTickEvent clientTickEvent) {
        Minecraft minecraft = Minecraft.m_91087_();
        track(minecraft);
        if (clientTickEvent.phase == Phase.START) {
            if (!active(minecraft)) {
                pending = 0;
            } else {
                if ((pending & 1) != 0) {
                    drain(minecraft, 1);
                }

                if ((pending & 2) != 0) {
                    drain(minecraft, 2);
                }

                pending = 0;
                if (wait > 0) {
                    wait--;
                } else {
                    Net.toServer("fieldDevices", "sync");
                    wait = 100;
                }
            }
        }
    }

    static int chord(int i, int j, int k, boolean bl) {
        return bl && (k == 4 || k == 5) && j == 1 && i >= 49 && i <= 50 ? i - 48 : 0;
    }

    private static void handleKey(net.minecraftforge.client.event.InputEvent.Key key) {
        Minecraft minecraft = Minecraft.m_91087_();
        track(minecraft);
        if (active(minecraft)) {
            int i = chord(key.getKey(), key.getAction(), key.getModifiers(), InputConstants.m_84830_(minecraft.m_91268_().m_85439_(), 342));
            if (i != 0) {
                drain(minecraft, i);
                pending |= 1 << i - 1;
                if (!minecraft.f_91074_.m_6117_()) {
                    Net.toServer("fieldDevices", (key.getModifiers() == 5 ? "return" : "") + i);
                    wait = 100;
                }
            }
        }
    }

    private static void use(InteractionKeyMappingTriggered interactionKeyMappingTriggered) {
        Minecraft minecraft = Minecraft.m_91087_();
        routeUse(minecraft, interactionKeyMappingTriggered, InputConstants.m_84830_(minecraft.m_91268_().m_85439_(), 342));
    }

    static void routeUse(Minecraft minecraft, InteractionKeyMappingTriggered interactionKeyMappingTriggered, boolean bl) {
        if (bl && active(minecraft) && interactionKeyMappingTriggered.isUseItem()) {
            ItemStack itemStack = minecraft.f_91074_.m_21206_();
            if (FieldDeviceSlots.kind(itemStack) != 0) {
                interactionKeyMappingTriggered.setSwingHand(false);
                interactionKeyMappingTriggered.setCanceled(true);
                if (interactionKeyMappingTriggered.getHand() == InteractionHand.MAIN_HAND) {
                    OffhandDeviceOpen.open(minecraft, itemStack);
                }
            }
        }
    }

    static boolean receive(String string, String string1) {
        if (!"fieldDevices".equals(string)) {
            return false;
        } else {
            Minecraft minecraft = Minecraft.m_91087_();
            track(minecraft);
            if (owner != null && string1.length() == 1 && string1.charAt(0) >= '0' && string1.charAt(0) <= '3') {
                stored = string1.charAt(0) - '0';
            }

            return true;
        }
    }

    static void render(Minecraft minecraft, GuiGraphics guiGraphics, Font font, int i, int j) {
        if (active(minecraft) && !minecraft.f_91066_.f_92062_ && i >= 220 && j >= 125) {
            track(minecraft);
            ItemStack itemStack = minecraft.f_91074_.m_21206_();
            int k = FieldDeviceSlots.kind(itemStack);
            int l = j - 93;

            for (int m = 1; m <= 2; m++) {
                int n = 7 + (m - 1) * 65;
                boolean bl = (stored & 1 << m - 1) != 0;
                boolean bl1 = k == m;
                int o = bl1 ? -614066 : (bl ? -11050922 : -12892612);
                TerminalUi.panel(guiGraphics, n, l, 61, 17, -15196389, o);
                if (bl1 || bl) {
                    guiGraphics.m_280509_(n + 3, l + 3, n + 5, l + 14, o);
                }

                String string = Component.m_237115_("gui.shootermode.device." + (m == 1 ? "atlas_slot" : "radio_slot"))
                    .getString()
                    .replace("%s", Integer.toString(m));
                TerminalUi.label(guiGraphics, font, string, n + 7, l + 5, 51, bl1 ? -614066 : (bl ? -987416 : -4274505));
            }
        }
    }
}
