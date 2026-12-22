package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.KeyMapping;

/** Use physical keys, not the text typed by the active keyboard layout. */
public final class PhysicalKeys {
    private PhysicalKeys() {}

    public static String label(KeyMapping binding) {
        InputConstants.Key key = binding.getKey();
        int code = key.m_84873_();
        if (code < 0) return "—";
        String prefix = switch (binding.getKeyModifier()) {
            case ALT -> "Alt + ";
            case CONTROL -> "Ctrl + ";
            case SHIFT -> "Shift + ";
            default -> "";
        };
        if (key.m_84868_() == InputConstants.Type.MOUSE) {
            return prefix + switch (code) {
                case 0 -> "LMB";
                case 1 -> "RMB";
                case 2 -> "MMB";
                default -> "Mouse " + (code + 1);
            };
        }
        if (key.m_84868_() == InputConstants.Type.SCANCODE) return prefix + "Scan " + code;
        return prefix + keyboard(code, key.m_84874_());
    }

    private static String keyboard(int code, String name) {
        if (code >= 65 && code <= 90 || code >= 48 && code <= 57 || "'.,-/;=[\\]\u0060".indexOf(code) >= 0)
            return String.valueOf((char)code);
        if (code >= 290 && code <= 314) return "F" + (code - 289);
        if (code >= 320 && code <= 329) return "Num " + (code - 320);
        return switch (code) {
            case 32 -> "Space";
            case 256 -> "Esc";
            case 257 -> "Enter";
            case 258 -> "Tab";
            case 259 -> "Backspace";
            case 340 -> "Left Shift";
            case 341 -> "Left Ctrl";
            case 342 -> "Left Alt";
            case 343 -> "Left Super";
            case 344 -> "Right Shift";
            case 345 -> "Right Ctrl";
            case 346 -> "Right Alt";
            case 347 -> "Right Super";
            default -> name.replace("key.keyboard.", "").replace('.', ' ').toUpperCase(Locale.ROOT);
        };
    }
}
