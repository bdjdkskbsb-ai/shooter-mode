package dev.shootermode.client;

import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ToastAddEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import static net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.*;

/** Input ownership is scoped to a live local character. Never unbind another mod's keys. */
final class FieldFlow {
    private static boolean held;
    private static final Set<ResourceLocation> PANEL = Set.of(
        HOTBAR.id(), ARMOR_LEVEL.id(), FOOD_LEVEL.id(), PLAYER_HEALTH.id(), EXPERIENCE_BAR.id(),
        ITEM_NAME.id(), TITLE_TEXT.id(), RECORD_OVERLAY.id(), AIR_LEVEL.id(), POTION_ICONS.id(),
        MOUNT_HEALTH.id(), JUMP_BAR.id(), BOSS_EVENT_PROGRESS.id());
    private static final Set<String> WEAPON = Set.of("superbwarfare_ammo_bar", "superbwarfare_ammo_count",
        "superbwarfare_cross_hair", "superbwarfare_armor_plate");

    private FieldFlow() {}

    static void install() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGHEST, FieldFlow::key);
        bus.addListener(EventPriority.HIGHEST, FieldFlow::screenKey);
        bus.addListener(EventPriority.HIGHEST, FieldFlow::opening);
        bus.addListener(EventPriority.HIGHEST, FieldFlow::release);
        bus.addListener(EventPriority.HIGH, FieldFlow::overlay);
        bus.addListener(FieldFlow::toast);
        bus.addListener(FieldPause::render);
        bus.addListener(FieldFlow::logout);
    }

    static boolean quickScheme(Minecraft mc) {
        return SurvivalControls.scheme(mc) || (ClientState.inMatch() &&
            SurvivalControls.same(QuickField.KEY, SurvivalControls.BAG));
    }

    private static boolean bag(Screen s) {
        return s instanceof BoardScreen || s instanceof FieldInventoryScreen ||
            s instanceof FieldLootScreen || s instanceof GridPackScreen;
    }

    private static boolean menu(Screen s) {
        return bag(s) || s instanceof AdminScreen || s instanceof SurvivalSetupScreen ||
            s instanceof SurvivalSetupScreen.Transition || s instanceof SurvivalShopScreen ||
            s instanceof SelectScreen || s instanceof WarehouseScreen || s instanceof NpcDialogueScreen ||
            s instanceof MapScreen;
    }

    private static void drain(KeyMapping key) {
        while (key.m_90859_()) { /* consume this binding's queued clicks, never the keystate */ }
    }

    private static void key(InputEvent.Key event) {
        KeyMapping bag = SurvivalControls.BAG;
        if (!bag.m_90832_(event.getKey(), event.getScanCode())) return;
        if (event.getAction() == 0) { held = false; return; }
        Minecraft mc = Minecraft.m_91087_();
        var player = mc.f_91074_;
        if (mc.f_91080_ != null || !mc.m_91302_() || player == null || mc.m_91288_() != player ||
            !FieldUiState.enabled(mc) || player.f_36096_ != player.f_36095_ ||
            !bag.isConflictContextAndModifierActive()) return;
        boolean match = ClientState.inMatch();
        if (match ? (!"ALIVE".equals(ClientState.status()) || "ENDING".equals(ClientState.str("st"))) :
            !SurvivalControls.ready(mc)) return;
        for (KeyMapping other : mc.f_91066_.f_92059_) {
            if (("key.curios.open.desc".equals(other.m_90860_()) || "key.superbwarfare.edit_mode".equals(other.m_90860_()))
                && SurvivalControls.same(bag, other)
                && other.isConflictContextAndModifierActive()) drain(other);
        }
        if (event.getAction() != 1) return;
        held = true;
        // SurvivalControls already opens the authoritative board on the next START tick.
        if (!match) return;
        KeyMapping inventory = mc.f_91066_.f_92092_;
        if (SurvivalControls.same(bag, inventory)) drain(inventory);
        if (FieldInventoryScreen.fits(mc.m_91268_().m_85445_(), mc.m_91268_().m_85446_())) {
            mc.m_91152_(new FieldInventoryScreen(player));
        } else {
            player.m_5661_(Component.m_237115_("gui.shootermode.more_space"), true);
        }
    }

    // Some weapon editors react to the key state directly, before consuming a click.
    private static void opening(ScreenEvent.Opening event) {
        Screen next=event.getNewScreen();
        if (next==null || !"com.atsuishio.superbwarfare.client.screens.WeaponEditScreen".equals(next.getClass().getName())) return;
        Minecraft mc=Minecraft.m_91087_();
        if (!field(mc) || !mc.m_91302_() || !SurvivalControls.BAG.isConflictContextAndModifierActive()) return;
        if (event.getCurrentScreen()!=null && !bag(event.getCurrentScreen())) return;
        for (KeyMapping other:mc.f_91066_.f_92059_) {
            if ("key.superbwarfare.edit_mode".equals(other.m_90860_()) &&
                SurvivalControls.same(SurvivalControls.BAG,other) &&
                (held || other.m_90857_() || SurvivalControls.BAG.m_90857_())) {
                event.setCanceled(true);
                return;
            }
        }
    }

    private static void release(ScreenEvent.KeyReleased.Pre event) {
        if (SurvivalControls.BAG.m_90832_(event.getKeyCode(),event.getScanCode())) held = false;
    }

    private static void screenKey(ScreenEvent.KeyPressed.Pre event) {
        var binding = SurvivalControls.BAG;
        if (event.getKeyCode() == 256 || !bag(event.getScreen()) ||
            !binding.m_90832_(event.getKeyCode(), event.getScanCode()) ||
            !binding.isConflictContextAndModifierActive() || !FieldUiState.enabled(Minecraft.m_91087_())) return;
        // Esc first cancels a preview or a drag. It never confirms a transaction.
        if (!held) event.getScreen().m_7933_(256, event.getScanCode(), 0);
        event.setCanceled(true);
    }

    private static void logout(ClientPlayerNetworkEvent.LoggingOut event) { held = false; }

    private static boolean field(Minecraft mc) {
        return mc.f_91074_ != null && mc.m_91288_() == mc.f_91074_ && FieldUiState.enabled(mc);
    }

    private static void overlay(RenderGuiOverlayEvent.Pre event) {
        if (!FieldUiState.prefersField() || event.getOverlay() == null) return;
        Minecraft mc = Minecraft.m_91087_();
        Screen s = mc.f_91080_;
        boolean field = field(mc);
        boolean panel = menu(s) || (field && s instanceof PauseScreen);
        if (!panel && !field) return;
        ResourceLocation id = event.getOverlay().id();
        boolean nativeWeapon = panel && "superbwarfare".equals(id.m_135827_()) && WEAPON.contains(id.m_135815_());
        // The primary remains physically in its slot, but its item-specific HUD must
        // not claim to be active while the exact device is presented. Armor/status stay.
        boolean deviceMainOverlay=field && FieldUiState.devicePresentation(mc.f_91074_)
            && "superbwarfare".equals(id.m_135827_()) &&
            ("superbwarfare_ammo_bar".equals(id.m_135815_()) || "superbwarfare_ammo_count".equals(id.m_135815_())
                || "superbwarfare_cross_hair".equals(id.m_135815_()));
        boolean hideChat = CHAT_PANEL.id().equals(id) && !(s instanceof ChatScreen);
        var g=event.getGuiGraphics();
        boolean status=field && FieldVitals.replaces(mc,g.m_280182_(),g.m_280206_()) &&
            (AIR_LEVEL.id().equals(id) || POTION_ICONS.id().equals(id));
        if (status || hideChat || nativeWeapon || deviceMainOverlay || SCOREBOARD.id().equals(id) ||
            (CROSSHAIR.id().equals(id) && (!mc.f_91066_.f_92063_ || panel)) ||
            (panel && PANEL.contains(id))) event.setCanceled(true);
    }

    private static void toast(ToastAddEvent event) {
        Minecraft mc = Minecraft.m_91087_();
        if (!FieldUiState.prefersField() || !(field(mc) || menu(mc.f_91080_))) return;
        var toast = event.getToast();
        if (toast instanceof RecipeToast || toast instanceof AdvancementToast ||
            toast instanceof TutorialToast) event.setCanceled(true);
    }
}
