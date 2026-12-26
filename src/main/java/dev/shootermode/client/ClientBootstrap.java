package dev.shootermode.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.GridPackMenu;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent.ComputeFov;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class ClientBootstrap {
    public static final KeyMapping OPEN_ADMIN = new KeyMapping("key.shootermode.admin", 75, "key.categories.shootermode");
    public static final KeyMapping OPEN_MAP = new KeyMapping("key.shootermode.map", 77, "key.categories.shootermode");
    public static final KeyMapping FIELD_UI_TOGGLE = new KeyMapping("key.shootermode.field_ui", 297, "key.categories.shootermode");
    public static final KeyMapping OPEN_PACK = new KeyMapping("key.shootermode.pack", 66, "key.categories.shootermode");
    private static int holdCooldown = 0;
    private static boolean controlsChecked = false;

    static void sendPack(String string) {
        Net.toServer("survivalPack", "{\"a\":\"" + string + "\"}");
    }

    private ClientBootstrap() {
    }

    public static void init(IEventBus iEventBus) {
        RecoveryClient.register();
        iEventBus.addListener(RecoveryPackVisual::registerModels);
        iEventBus.addListener(RecoveryBodyVisual::registerModels);
        BoardClient.register();
        FieldMovementKeys.register();
        SurvivalControls.register();
        FieldDeviceHud.register();
        PocketRadial.register();
        iEventBus.addListener(ClientBootstrap::onKeys);
        iEventBus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent fMLClientSetupEvent) -> fMLClientSetupEvent.enqueueWork(() -> { MenuScreens.m_96206_(GridPackMenu.TYPE.get(), GridPackScreen::new); MenuScreens.m_96206_(dev.shootermode.survival.RecoveryMenu.TYPE.get(), RecoveryScreen::new); }));
        iEventBus.addListener(ClientBootstrap::onOverlays);
        MinecraftForge.EVENT_BUS.register(ClientBootstrap.class);
        MinecraftForge.EVENT_BUS.register(MarkerRenderer.class);
        MinecraftForge.EVENT_BUS.register(FieldUiState.class);
        FieldHud.register();
    }

    private static void onKeys(RegisterKeyMappingsEvent registerKeyMappingsEvent) {
        FieldMovementKeys.keys(registerKeyMappingsEvent);
        FieldActions.register(registerKeyMappingsEvent);
        PocketRadial.keys(registerKeyMappingsEvent);
        registerKeyMappingsEvent.register(OPEN_ADMIN);
        registerKeyMappingsEvent.register(OPEN_MAP);
        registerKeyMappingsEvent.register(FIELD_UI_TOGGLE);
        registerKeyMappingsEvent.register(OPEN_PACK);
        QuickField.keys(registerKeyMappingsEvent);
    }

    @SubscribeEvent
    public static void onDialogueFov(ComputeFov computeFov) {
        if (Minecraft.m_91087_().f_91080_ instanceof NpcDialogueScreen npcDialogueScreen) {
            computeFov.setFOV(computeFov.getFOV() * npcDialogueScreen.focusFactor());
        }
    }

    private static void onOverlays(RegisterGuiOverlaysEvent registerGuiOverlaysEvent) {
        registerGuiOverlaysEvent.registerAboveAll("match_hud", HudOverlay::render);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent clientTickEvent) {
        if (clientTickEvent.phase == Phase.END) {
            Minecraft minecraft = Minecraft.m_91087_();
            LocalPlayer localPlayer = minecraft.f_91074_;
            if (localPlayer == null) {
                FieldUiState.clear();
                ClientState.clear();
                ClientState.mapInfo = null;
                MapCache.clear();
            } else {
                while (FIELD_UI_TOGGLE.m_90859_()) {
                    if (minecraft.f_91080_ == null && FieldHud.visuals(minecraft)) {
                        FieldUiState.toggle(minecraft);
                    }
                }

                while (OPEN_PACK.m_90859_()) {
                    if (minecraft.f_91080_ == null && FieldUiState.activeGame(minecraft)) {
                        sendPack(Screen.m_96638_() ? "remove" : "open");
                    }
                }

                MapCache.tick(minecraft);

                while (OPEN_MAP.m_90859_()) {
                    if (minecraft.f_91080_ == null) {
                        minecraft.m_91152_(new MapScreen());
                    }
                }

                while (OPEN_ADMIN.m_90859_()) {
                    if (minecraft.f_91080_ == null) {
                        Net.toServer("admin", "{\"a\":\"open\"}");
                    }
                }

                if (ClientState.inMatch()) {
                    if (ClientState.isDowned() && localPlayer.m_20089_() != Pose.SWIMMING) {
                        localPlayer.m_20124_(Pose.SWIMMING);
                    }

                    if (minecraft.f_91080_ == null
                        && "ALIVE".equals(ClientState.status())
                        && ClientState.flag("rev")
                        && "RUNNING".equals(ClientState.str("st"))
                        && minecraft.f_91066_.f_92095_.m_90857_()) {
                        UUID uUID = findDownedMate(localPlayer);
                        if (uUID != null) {
                            JsonObject jsonObject = new JsonObject();
                            jsonObject.addProperty("t", uUID.toString());
                            Net.toServer("revive", jsonObject.toString());
                        }
                    }
                }
            }
        }
    }

    private static UUID findDownedMate(LocalPlayer localPlayer) {
        UUID uUID = null;
        double d = 10.240000000000002;
        Vec3 vec3 = localPlayer.m_20154_();

        for (ClientState.Mate mate : ClientState.downedMates) {
            Player player = localPlayer.m_9236_().m_46003_(mate.id());
            double e = (player != null ? player.m_20185_() : mate.x()) - localPlayer.m_20185_();
            double f = (player != null ? player.m_20186_() : mate.y()) - localPlayer.m_20186_();
            double g = (player != null ? player.m_20189_() : mate.z()) - localPlayer.m_20189_();
            double h = e * e + f * f + g * g;
            if (!(h > d)) {
                double i = Math.sqrt(h);
                if (i > 0.8) {
                    double j = (e * vec3.f_82479_ + f * vec3.f_82480_ + g * vec3.f_82481_) / i;
                    if (j < 0.35) {
                        continue;
                    }
                }

                d = h;
                uUID = mate.id();
            }
        }

        return uUID;
    }
}
