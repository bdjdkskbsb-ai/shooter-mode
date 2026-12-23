package dev.shootermode.client;

import dev.shootermode.survival.pack.FieldLoadout;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Entry points shared with controls. One selected index references the original stack. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PocketActions {
    private static final KeyMapping[] KEYS = new KeyMapping[FieldLoadout.POCKETS + FieldLoadout.WEAPONS];
    private static final boolean[] OWN = new boolean[KEYS.length];
    private static final boolean[] HELD = new boolean[KEYS.length];

    private PocketActions() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void register(RegisterKeyMappingsEvent event) {
        var options = Minecraft.m_91087_().f_91066_;
        for (int i = 0; i < KEYS.length; i++) {
            String name = "key.shootermode." + (i < FieldLoadout.POCKETS ? "pocket_" + (i + 1)
                : "weapon_" + (i - FieldLoadout.POCKETS + 1));
            // controls registers these first. The standalone Alpha77 build supplies only missing keys.
            for (KeyMapping key : options.f_92059_) {
                if (name.equals(key.m_90860_())) {
                    KEYS[i] = key;
                    break;
                }
            }
            if (KEYS[i] == null) {
                KeyMapping key = new KeyMapping(name, i < FieldLoadout.POCKETS ? GLFW.GLFW_KEY_4 + i : GLFW.GLFW_KEY_1 + i - FieldLoadout.POCKETS, "key.categories.shootermode");
                key.setKeyConflictContext(KeyConflictContext.IN_GAME);
                event.register(KEYS[i] = key);
                OWN[i] = true;
            }
        }
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, PocketActions::actions);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, PocketActions::numbers);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, PocketActions::wheel);
    }

    private static boolean field(Minecraft mc) {
        var player = mc.f_91074_;
        return player != null && mc.f_91080_ == null && mc.m_91302_() && mc.m_91288_() == player
            && player.f_36096_ == player.f_36095_ && player.f_36095_.m_142621_().m_41619_()
            && FieldUiState.enabled(mc);
    }

    private static boolean select(int raw) {
        Minecraft mc = Minecraft.m_91087_();
        if (!field(mc) || mc.f_91074_.m_6117_() || QuickField.visible(mc)
                || ClientState.inMatch() && (!"ALIVE".equals(ClientState.status()) || "ENDING".equals(ClientState.str("st")))) return false;
        var inventory = mc.f_91074_.m_150109_();
        var stack = inventory.m_8020_(raw);
        if (stack.m_41619_() || !FieldLoadout.accepts(raw, stack)) return false;
        // Even a reselect of the same original slot must leave device presentation.
        // Send idempotent stow also during fast pending device selection.
        if (!ClientState.inMatch()) dev.shootermode.net.Net.toServer("fieldDevices","stow");
        inventory.f_35977_ = raw;
        return true;
    }

    public static boolean selectPocket(int index) {
        return index >= 0 && index < FieldLoadout.POCKETS && select(index + FieldLoadout.WEAPONS);
    }

    public static boolean selectWeapon(int index) {
        return index >= 0 && index < FieldLoadout.WEAPONS && select(index);
    }

    static String label(int raw) {
        if (raw < 0 || raw >= KEYS.length) return "";
        KeyMapping key = KEYS[FieldLoadout.pocket(raw) ? raw - FieldLoadout.WEAPONS : FieldLoadout.POCKETS + raw];
        if (key == null || key.m_90862_()) return "–";
        return PhysicalKeys.label(key);
    }

    private static boolean available(Minecraft mc, KeyMapping key) {
        if (key.m_90862_() || !key.isConflictContextAndModifierActive()) return false;
        for (KeyMapping other : mc.f_91066_.f_92059_) {
            if (other != key && !FieldActions.vanillaHotbar(mc, other) && SurvivalControls.same(key, other) && other.isConflictContextAndModifierActive()) return false;
        }
        return true;
    }

    private static void actions(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.m_91087_();
        boolean active = field(mc) && !Screen.m_96639_();
        for (int i = 0; i < KEYS.length; i++) {
            // FieldActions owns Survival. During matches its Survival-only handler drains unhandled clicks.
            if (!OWN[i] && !ClientState.inMatch()) {
                HELD[i] = false;
                continue;
            }
            KeyMapping key = KEYS[i];
            boolean pressed = false;
            while (key.m_90859_()) pressed = true;
            boolean fire = pressed && !HELD[i];
            HELD[i] = key.m_90857_();
            if (!active || !fire || !available(mc, key)) continue;
            if (i < FieldLoadout.POCKETS) selectPocket(i);
            else selectWeapon(i - FieldLoadout.POCKETS);
            active = false;
        }
    }

    private static void numbers(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.m_91087_();
        if (!field(mc)) return;
        // The field inventory never chooses a slot via vanilla hotbar shortcuts.
        for (KeyMapping key : mc.f_91066_.f_92056_) while (key.m_90859_()) { }
    }

    private static void wheel(InputEvent.MouseScrollingEvent event) {
        if (field(Minecraft.m_91087_())) event.setCanceled(true);
    }
}
