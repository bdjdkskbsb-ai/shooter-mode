package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.LogicalHand;
import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.device.client.OffhandDeviceOpen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.minecraftforge.client.event.InputEvent.Key;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.EventPriority;

final class FieldDeviceHud {
    private static LocalPlayer owner;
    private static int stored;
    private static int wait;
    private static int pendingLegacySlots;

    private FieldDeviceHud() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(FieldDeviceHud::tick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, FieldDeviceHud::legacyKey);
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
            pendingLegacySlots = 0;
            wait = 0;
            stored = 0;
        }
    }

    private static void tick(ClientTickEvent event) {
        if (event.phase != Phase.START) return;
        Minecraft mc = Minecraft.m_91087_();
        track(mc);
        if (pendingLegacySlots!=0 && mc.f_91074_!=null) {
            for (int i = 0; i < 2; i++) {
                if ((pendingLegacySlots & (1 << i)) != 0) drainLegacySlot(mc, GLFW.GLFW_KEY_1 + i);
            }
        }
        pendingLegacySlots = 0;
        if (FieldUiState.handInput(mc)) {
            boolean swap=false;
            while(mc.f_91066_.f_92093_.m_90859_())swap=true;
            if(swap && !mc.f_91074_.m_6117_()
                    && mc.f_91074_.f_36095_.m_142621_().m_41619_())Net.toServer("fieldDevices","hand0");
        }
        FieldActions.tick(mc);
        if (!active(mc)) {
            wait = 0;
        } else if (wait-- <= 0) {
            Net.toServer("fieldDevices", "sync");
            wait = 100;
        }
    }

    /** Preserve Alt+1/2 alongside independent remaps, without stealing a user's Alt binding. */
    static boolean aliasAvailable(Minecraft mc,int kind) {
        int code=GLFW.GLFW_KEY_1+kind-1;
        KeyMapping device=kind==1?FieldActions.PDA:FieldActions.RADIO;
        for(KeyMapping mapping:mc.f_91066_.f_92059_) {
            if(mapping==device) continue;
            if(mapping.getKeyModifier()==KeyModifier.ALT && mapping.getKey().m_84868_()==InputConstants.Type.KEYSYM
                && mapping.getKey().m_84873_()==code) return false;
        }
        // When remapped to this exact Alias, the registered key path owns input.
        return true;
    }
    static boolean registeredAlias(int kind) {
        KeyMapping device=kind==1?FieldActions.PDA:FieldActions.RADIO;
        return device.getKeyModifier()==KeyModifier.ALT && device.getKey().m_84868_()==InputConstants.Type.KEYSYM
            && device.getKey().m_84873_()==GLFW.GLFW_KEY_1+kind-1;
    }
    private static void legacyKey(Key event) {
        Minecraft mc = Minecraft.m_91087_();
        track(mc);
        int code = event.getKey();
        int modifiers = event.getModifiers() & (GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER);
        if ((code != GLFW.GLFW_KEY_1 && code != GLFW.GLFW_KEY_2) || modifiers != GLFW.GLFW_MOD_ALT
                || (event.getAction() != GLFW.GLFW_PRESS && event.getAction() != GLFW.GLFW_REPEAT)
                || !FieldUiState.handInput(mc) || mc.f_91074_.m_6117_()
                || !mc.f_91074_.f_36095_.m_142621_().m_41619_()) return;
        int kind = code - GLFW.GLFW_KEY_1 + 1;
        if (!aliasAvailable(mc,kind)) return;
        // Forge's event arrives in the keyboard callback; drain again at START for mappings queued afterward.
        pendingLegacySlots |= 1 << (kind - 1);
        drainLegacySlot(mc, code);
        if (event.getAction() == GLFW.GLFW_PRESS) {
            Net.toServer("fieldDevices", "hand"+kind);
            wait = 100;
        }
    }

    private static boolean vanillaHotbar(Minecraft mc, KeyMapping mapping) {
        for (KeyMapping key : mc.f_91066_.f_92056_) if (key == mapping) return true;
        return false;
    }

    private static void drainLegacySlot(Minecraft mc, int code) {
        int kind=code-GLFW.GLFW_KEY_1+1;
        if(registeredAlias(kind)){
            KeyMapping device=kind==1?FieldActions.PDA:FieldActions.RADIO;
            while(device.m_90859_()) { }
        }
        for (KeyMapping mapping : mc.f_91066_.f_92059_) {
            if (mapping.getKeyModifier() != KeyModifier.NONE || mapping.getKey().m_84868_() != InputConstants.Type.KEYSYM
                    || mapping.getKey().m_84873_() != code) continue;
            String name = mapping.m_90860_();
            if (name.startsWith("key.shootermode.weapon_") || name.startsWith("key.shootermode.pocket_")
                    || vanillaHotbar(mc, mapping)) {
                while (mapping.m_90859_()) { }
            }
        }
    }

    private static void use(InteractionKeyMappingTriggered interactionKeyMappingTriggered) {
        Minecraft minecraft = Minecraft.m_91087_();
        routeUse(minecraft, interactionKeyMappingTriggered, InputConstants.m_84830_(minecraft.m_91268_().m_85439_(), 342));
    }

    static void routeUse(Minecraft minecraft, InteractionKeyMappingTriggered interactionKeyMappingTriggered, boolean bl) {
        if (FieldUiState.handInput(minecraft) && interactionKeyMappingTriggered.isUseItem()) {
            LogicalHand hand=LogicalHand.current(minecraft.f_91074_.m_150109_());
            ItemStack itemStack = hand==null?minecraft.f_91074_.m_21206_():hand.active();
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
        if ("fieldHand".equals(string)) {
            LocalPlayer player=Minecraft.m_91087_().f_91074_;
            if(player!=null)LogicalHand.accept(player.m_150109_(),string1);
            return true;
        }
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
            LogicalHand hand=LogicalHand.current(minecraft.f_91074_.m_150109_());
            ItemStack itemStack = hand==null?minecraft.f_91074_.m_21206_():hand.active();
            int k = FieldDeviceSlots.kind(itemStack);
            int l = j - 93;

            int x=7;
            for (int m=1;m<=2;m++) {
                boolean equipped=k==m;
                if (!equipped && (stored & (1<<(m-1)))==0) continue;
                int ink=equipped?FieldInk.GOLD:FieldInk.OLIVE;
                FieldInk.rect(guiGraphics,x,l,61,17,0xc9161e18);
                FieldInk.icon(guiGraphics,m==1?FieldAtlas.PDA:FieldAtlas.RADIO,x+3,l+2,13,ink);
                String primary=FieldActions.deviceUiPrimary(m-1), secondary=FieldActions.deviceUiSecondary(m-1);
                if(secondary.isEmpty()) {
                    float cap=Math.min(5.7f,5.7f*37/Math.max(1f,FieldInk.width(primary,5.7f,true)));
                    FieldInk.center(guiGraphics,primary,x+39,l+(17-cap)/2,38,cap,ink,true);
                } else {
                    FieldInk.type(guiGraphics,primary,x+20,l+2,38,5.7f,ink,true);
                    FieldInk.type(guiGraphics,secondary,x+20,l+9,38,5.1f,ink,false);
                }
                x+=65;
            }
        }
    }
}
