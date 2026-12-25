package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/** Ephemeral ordinary keyboard state owned by a single open radial screen. */
final class RadialMovement {
    private final Binding[] bindings;
    private int modifiers;

    RadialMovement(Options options) {
        bindings = new Binding[]{new Binding(options.f_92085_, false), new Binding(options.f_92087_, false),
            new Binding(options.f_92086_, false), new Binding(options.f_92088_, false),
            new Binding(options.f_92090_, options.m_231831_().m_231551_()),
            new Binding(options.f_92091_, options.m_231832_().m_231551_())};
        for (KeyModifier modifier : new KeyModifier[]{KeyModifier.CONTROL, KeyModifier.SHIFT, KeyModifier.ALT}) {
            if (modifier.isActive(KeyConflictContext.IN_GAME)) modifiers |= mask(modifier);
        }
    }

    boolean contains(KeyMapping mapping) {
        for (Binding binding : bindings) if (binding.mapping == mapping) return true;
        return false;
    }

    boolean down(KeyMapping mapping) {
        for (Binding binding : bindings) if (binding.mapping == mapping) {
            return binding.current() && binding.down && modifierActive(binding.modifier);
        }
        return false;
    }

    void observe(int key, int scan, int action, int mods) {
        modifiers = mods;
        for (Binding binding : bindings) {
            if (!binding.current() || !binding.mapping.m_90832_(key, scan)) continue;
            if (action == GLFW.GLFW_RELEASE) {
                binding.pressed = false;
                if (!binding.toggle) binding.down = false;
            } else if (action == GLFW.GLFW_PRESS && !binding.pressed && modifierActive(binding.modifier)) {
                binding.pressed = true;
                binding.down = !binding.toggle || !binding.down;
            }
        }
    }

    private boolean modifierActive(KeyModifier modifier) {
        return modifier == KeyModifier.NONE || (modifiers & mask(modifier)) != 0;
    }

    private static int mask(KeyModifier modifier) {
        return switch (modifier) {
            case CONTROL -> Minecraft.f_91002_ ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL;
            case SHIFT -> GLFW.GLFW_MOD_SHIFT;
            case ALT -> GLFW.GLFW_MOD_ALT;
            default -> 0;
        };
    }

    private static final class Binding {
        private final KeyMapping mapping;
        private final InputConstants.Key key;
        private final KeyModifier modifier;
        private final boolean toggle;
        private boolean pressed, down;

        private Binding(KeyMapping mapping, boolean toggle) {
            this.mapping = mapping;
            key = mapping.getKey();
            modifier = mapping.getKeyModifier();
            this.toggle = toggle;
            // Screen opening releases the game's key mappings immediately afterward.
            down = current() && mapping.m_90857_();
            pressed = !toggle && down;
        }

        private boolean current() {
            return (key.m_84868_() == InputConstants.Type.KEYSYM || key.m_84868_() == InputConstants.Type.SCANCODE)
                && !mapping.m_90862_() && key.equals(mapping.getKey()) && modifier == mapping.getKeyModifier();
        }
    }
}
