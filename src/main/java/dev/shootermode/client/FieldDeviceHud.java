package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.device.client.OffhandDeviceOpen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.EventPriority;

final class FieldDeviceHud {
    private static LocalPlayer owner;
    private static int stored;
    private static int wait;

    private FieldDeviceHud() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(FieldDeviceHud::tick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FieldDeviceHud::use);
    }

    private static boolean active(Minecraft minecraft) {
        return minecraft.f_91074_ != null
            && minecraft.f_91073_ != null
            && minecraft.m_91403_() != null
            && minecraft.f_91080_ == null
            && minecraft.m_91302_()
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
            wait = 0;
            stored = 0;
        }
    }

    private static void tick(ClientTickEvent event) {
        if (event.phase != Phase.START) return;
        Minecraft mc = Minecraft.m_91087_();
        track(mc);
        FieldActions.tick(mc);
        if (!active(mc)) {
            wait = 0;
        } else if (wait-- <= 0) {
            Net.toServer("fieldDevices", "sync");
            wait = 100;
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

            int x=7;
            for (int m=1;m<=2;m++) {
                boolean equipped=k==m;
                if (!equipped && (stored & (1<<(m-1)))==0) continue;
                int ink=equipped?FieldInk.GOLD:FieldInk.OLIVE;
                FieldInk.rect(guiGraphics,x,l,61,17,0xc9161e18);
                FieldInk.icon(guiGraphics,m==1?FieldAtlas.PDA:FieldAtlas.RADIO,x+3,l+2,13,ink);
                FieldInk.type(guiGraphics,FieldActions.label(m - 1),x+20,l+5,38,6.5f,ink,true);
                x+=65;
            }
        }
    }
}
