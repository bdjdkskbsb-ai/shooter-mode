package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.ShooterMod;
import dev.shootermode.survival.SurvivalScope;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.ScreenEvent.Opening;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;

public final class FieldUiState {
    private static final long FRESH_NS = 8000000000L;
    private static boolean useField = loadPreference();
    private static ClientPacketListener receiptConnection;
    private static long received;
    private static boolean serverActive;
    private static int packSlots;

    private FieldUiState() {
    }

    static void receive(Minecraft minecraft, JsonObject jsonObject) {
        if (minecraft.m_91403_() != null) {
            JsonElement jsonElement = jsonObject.get("active");
            serverActive = jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isBoolean() && jsonElement.getAsBoolean();
            packSlots = 0;
            JsonElement jsonElement1 = jsonObject.get("packSlots");
            if (serverActive && jsonElement1 != null && jsonElement1.isJsonPrimitive() && jsonElement1.getAsJsonPrimitive().isNumber()) {
                try {
                    int i = jsonElement1.getAsInt();
                    if (i == 27 || i == 36) {
                        packSlots = i;
                    }
                } catch (RuntimeException runtimeException) {
                }
            }

            receiptConnection = minecraft.m_91403_();
            received = System.nanoTime();
            FieldHudClock.survivalSync(minecraft);
        }
    }

    // A late HUD refresh must not turn a field shortcut into a vanilla slot swap.
    // Only route the input. The server revalidates the outing before changing hands.
    static boolean handInput(Minecraft mc) {
        return useField && serverActive && receiptConnection!=null && receiptConnection==mc.m_91403_()
            && mc.f_91074_!=null && mc.f_91073_!=null && mc.f_91072_!=null
            && SurvivalScope.overworld(mc.f_91073_.m_46472_())
            && mc.f_91072_.m_105295_()==GameType.SURVIVAL && !ClientState.inMatch()
            && mc.f_91080_==null && mc.m_91288_()==mc.f_91074_ && mc.m_91302_()
            && mc.f_91074_.m_6084_() && !mc.f_91074_.m_5833_() && !mc.f_91074_.m_7500_()
            && mc.f_91074_.f_36096_==mc.f_91074_.f_36095_;
    }

    static boolean activeGame(Minecraft minecraft) {
        boolean bl = receiptConnection != null && receiptConnection == minecraft.m_91403_();
        return minecraft.f_91074_ != null
            && minecraft.f_91074_.m_6084_()
            && minecraft.f_91073_ != null
            && minecraft.f_91072_ != null
            && shouldShow(
                serverActive,
                bl,
                FieldHudClock.survivalAgeNanos(minecraft),
                SurvivalScope.overworld(minecraft.f_91073_.m_46472_()),
                minecraft.f_91072_.m_105295_() == GameType.SURVIVAL,
                ClientState.inMatch()
            );
    }

    static boolean shouldShow(boolean bl, boolean bl1, long l, boolean bl2, boolean bl3, boolean bl4) {
        return bl && bl1 && l >= 0L && l <= 8000000000L && bl2 && bl3 && !bl4;
    }

    /** Client presentation hint only. The server independently authorizes voluntary return. */
    public static boolean voluntaryReturnAvailable(Minecraft minecraft) {
        if(!activeGame(minecraft) || minecraft.f_91074_.m_6117_() || minecraft.m_91403_()==null) return false;
        var player=minecraft.f_91074_;
        return dev.shootermode.survival.device.FieldDeviceSlots.kind(player.m_21205_())==1
            || dev.shootermode.survival.device.FieldDeviceSlots.kind(player.m_21206_())==1;
    }

    static int packSlots(Minecraft minecraft) {
        return activeGame(minecraft) ? packSlots : 0;
    }

    static boolean enabled(Minecraft minecraft) {
        return useField && FieldHud.visuals(minecraft);
    }

    /** Scope a canceled-hand compatibility draw to the live Survival field interface only. */
    public static boolean deviceHandsEnabled(Minecraft minecraft) {
        return minecraft.f_91080_ == null && minecraft.m_91302_() && activeGame(minecraft) && enabled(minecraft);
    }

    /** Read-only presentation scope for the exact offhand device, including remote players. */
    public static boolean devicePresentation(net.minecraft.world.entity.LivingEntity entity) {
        Minecraft mc=Minecraft.m_91087_();
        return entity instanceof net.minecraft.client.player.AbstractClientPlayer player
            && player.m_6084_() && !player.m_5833_() && !player.m_7500_() && !player.m_6117_()
            && activeGame(mc) && enabled(mc)
            && dev.shootermode.survival.device.FieldDeviceSlots.kind(player.m_21206_()) != 0;
    }

    static void toggle(Minecraft minecraft) {
        if(useField && minecraft.f_91074_!=null && dev.shootermode.survival.device.LogicalHand.current(minecraft.f_91074_.m_150109_())!=null){
            dev.shootermode.survival.device.LogicalHand.clear(minecraft.f_91074_.m_150109_());
            dev.shootermode.net.Net.toServer("fieldDevices","stow");
        }
        useField = !useField;

        try {
            Path path = preferencePath();
            Files.createDirectories(path.getParent());
            Files.writeString(path, useField ? "field\n" : "vanilla\n");
        } catch (RuntimeException | IOException iOException) {
            ShooterMod.LOGGER.warn("Could not save field interface preference", (Throwable)iOException);
        }

        if (minecraft.f_91074_ != null) {
            minecraft.f_91074_.m_5661_(Component.m_237115_(useField ? "gui.shootermode.field.enabled" : "gui.shootermode.field.disabled"), true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpening(Opening opening) {
        if (!BoardClient.route(opening)) {
            FieldLootRouting.open(opening);
            Minecraft minecraft = Minecraft.m_91087_();
            Screen screen = opening.getNewScreen();
            if (screen != null
                && screen.getClass() == InventoryScreen.class
                && enabled(minecraft)
                && FieldInventoryScreen.fits(minecraft.m_91268_().m_85445_(), minecraft.m_91268_().m_85446_())) {
                opening.setNewScreen(new FieldInventoryScreen(minecraft.f_91074_));
            }
        }
    }

    @SubscribeEvent
    public static void onDisconnect(LoggingOut loggingOut) {
        clear();
    }

    static void clear() {
        FieldHudClock.clearSurvival();
        receiptConnection = null;
        received = 0L;
        serverActive = false;
        packSlots = 0;
    }

    private static Path preferencePath() {
        return FMLPaths.CONFIGDIR.get().resolve("shootermode").resolve("field-interface.txt");
    }

    private static boolean loadPreference() {
        try {
            Path path = preferencePath();
            return !Files.isRegularFile(path) || !"vanilla".equals(Files.readString(path).strip());
        } catch (RuntimeException | IOException iOException) {
            return true;
        }
    }

    static boolean prefersField() {
        return useField;
    }
}
