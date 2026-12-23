package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.shootermode.net.Net;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;

/** One action per press. Never dispatch a vanilla slot change. */
final class FieldActions {
    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.shootermode." + name, KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, code, "key.categories.shootermode");
    }

    static final KeyMapping PDA = key("select_pda", 91);
    static final KeyMapping RADIO = key("select_radio", 93);
    private static final KeyMapping[] ACTIONS = {PDA, RADIO,
        key("pocket_1", 321), key("pocket_2", 322), key("pocket_3", 323),
        key("pocket_4", 324), key("pocket_5", 325), key("pocket_6", 326),
        key("weapon_1", 327), key("weapon_2", 328), key("weapon_3", 329)};
    private static final boolean[] held = new boolean[ACTIONS.length];

    static void register(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : ACTIONS) event.register(key);
    }

    static String label(int index) {
        return PhysicalKeys.label(ACTIONS[index]);
    }

    private static boolean available(Minecraft mc, KeyMapping key) {
        if (key.getKey().m_84873_() < 0 || !key.isConflictContextAndModifierActive()) return false;
        for (KeyMapping other : mc.f_91066_.f_92059_) {
            if (key != other && SurvivalControls.same(key, other)
                    && other.isConflictContextAndModifierActive()) return false;
        }
        return true;
    }

    static void tick(Minecraft mc) {
        boolean enabled = SurvivalControls.ready(mc) && !mc.f_91074_.m_6117_()
            && mc.f_91074_.f_36095_.m_142621_().m_41619_();
        for (int i = 0; i < ACTIONS.length; i++) {
            KeyMapping key = ACTIONS[i];
            boolean pressed = false;
            while (key.m_90859_()) pressed = true;
            boolean fire = pressed && !held[i];
            held[i] = key.m_90857_();
            if (!fire || !enabled || !available(mc, key)) continue;
            if (i < 2) {
                Net.toServer("fieldDevices", Integer.toString(i + 1));
            } else {
                PocketInput.select(i - 2);
            }
            enabled = false;
        }
    }

    private FieldActions() {}
}
