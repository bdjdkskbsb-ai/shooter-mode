package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.shootermode.net.Net;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.Files;
import java.nio.file.Path;

/** One action per press. Never dispatch a vanilla slot change. */
final class FieldActions {
    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.shootermode." + name, KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, code, "key.categories.shootermode");
    }

    static final KeyMapping PDA = key("select_pda", 91);
    static final KeyMapping RADIO = key("select_radio", 93);
    private static final KeyMapping[] ACTIONS = {PDA, RADIO,
        key("pocket_1", 52), key("pocket_2", 53), key("pocket_3", 54),
        key("pocket_4", 55), key("pocket_5", 56), key("pocket_6", 57),
        key("weapon_1", 49), key("weapon_2", 50), key("weapon_3", 51)};
    private static final boolean[] held = new boolean[ACTIONS.length];
    private static boolean migrationChecked;

    static void register(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : ACTIONS) event.register(key);
    }

    static String label(int index) {
        return PhysicalKeys.label(ACTIONS[index]);
    }

    static String devicePrimary(int index) {
        return FieldDeviceHud.aliasAvailable(Minecraft.m_91087_(),index+1) ? "Alt+"+(index+1) : label(index);
    }
    static String deviceSecondary(int index) {
        if(!FieldDeviceHud.aliasAvailable(Minecraft.m_91087_(),index+1)||FieldDeviceHud.registeredAlias(index+1)) return "";
        return ACTIONS[index].m_90862_() ? "" : label(index);
    }
    /** Display the legacy alias first, omitting only the unchanged default bracket shortcut.
     * Keep genuine remaps visible; if another mapping owns the alias, show the actual key. */
    static String deviceUiPrimary(int index) {
        return FieldDeviceHud.aliasAvailable(Minecraft.m_91087_(),index+1) ? "Alt+"+(index+1) : deviceUiKey(index);
    }
    static String deviceUiSecondary(int index) {
        if(deviceSecondary(index).isEmpty()) return "";
        KeyMapping key=ACTIONS[index];
        if(key.getKeyModifier()==KeyModifier.NONE && key.getKey().m_84868_()==InputConstants.Type.KEYSYM
                && key.getKey().m_84873_()==(index==0?91:93)) return "";
        return deviceUiKey(index);
    }
    private static String deviceUiKey(int index) {
        // Spell out bracket remaps or fallback labels instead of displaying ambiguous punctuation.
        String current=label(index);
        return current.replace("[","Left bracket").replace("]","Right bracket");
    }
    static String deviceHint(int index) {
        String secondary=deviceUiSecondary(index);
        return deviceUiPrimary(index)+(secondary.isEmpty()?"":" / "+secondary);
    }

    static boolean vanillaHotbar(Minecraft mc, KeyMapping other) {
        for (KeyMapping vanilla : mc.f_91066_.f_92056_) if (vanilla == other) return true;
        return false;
    }

    /** Migrate the former exact Num defaults once per options profile, without overriding other user bindings. */
    private static void migrate(Minecraft mc) {
        if (migrationChecked) return;
        migrationChecked = true;
        Path marker = FMLPaths.CONFIGDIR.get().resolve("shootermode").resolve("numeric-pockets-v79");
        if (Files.exists(marker)) return;
        boolean changed = false;
        for (int i = 2; i < ACTIONS.length; i++) {
            KeyMapping key = ACTIONS[i];
            if (key.getKeyModifier() == KeyModifier.NONE && key.getKey().m_84868_() == InputConstants.Type.KEYSYM
                    && key.getKey().m_84873_() == 321 + i - 2) {
                int target = i < 8 ? 52 + i - 2 : 49 + i - 8;
                key.m_90848_(InputConstants.m_84827_(target, 0));
                changed = true;
            }
        }
        if (changed) {
            KeyMapping.m_90854_();
            mc.f_91066_.m_92169_();
        }
        try {
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "Migrated numeric defaults once.\n");
        } catch (java.io.IOException ignored) {
            // A read-only profile still retains current-session key mappings.
        }
    }

    private static boolean available(Minecraft mc, KeyMapping key, boolean slot) {
        if (key.getKey().m_84873_() < 0 || !key.isConflictContextAndModifierActive()) return false;
        for (KeyMapping other : mc.f_91066_.f_92059_) {
            if (key != other && !(slot && vanillaHotbar(mc, other)) && SurvivalControls.same(key, other)
                    && other.isConflictContextAndModifierActive()) return false;
        }
        return true;
    }

    static void tick(Minecraft mc) {
        migrate(mc);
        boolean enabled = SurvivalControls.ready(mc) && !mc.f_91074_.m_6117_()
            && mc.f_91074_.f_36095_.m_142621_().m_41619_();
        for (int i = 0; i < ACTIONS.length; i++) {
            KeyMapping key = ACTIONS[i];
            boolean pressed = false;
            while (key.m_90859_()) pressed = true;
            boolean fire = pressed && !held[i];
            held[i] = key.m_90857_();
            if (!fire || !enabled || !available(mc, key, i >= 2)) continue;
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
