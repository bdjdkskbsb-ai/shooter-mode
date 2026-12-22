package dev.shootermode.client;

import dev.shootermode.net.Net;
import dev.shootermode.survival.lean.LeanPhysics;
import dev.shootermode.survival.lean.LeanSupport;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.InputEvent.Key;
import net.minecraftforge.client.event.ScreenEvent.Opening;
import net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.EventPriority;

public final class SurvivalControls {
    static final KeyMapping LEFT = binding("left", 81);
    static final KeyMapping RIGHT = binding("right", 69);
    static final KeyMapping BAG = binding("inventory", 71);
    static final KeyMapping GRENADES = binding("grenades", 74);
    static final KeyMapping DROP = binding("drop", 89);
    private static final HashMap<UUID, SurvivalControls.Seen> poses = new HashMap<>();
    private static LocalPlayer owner;
    private static Object connection;
    private static long now;
    private static long nextPing;
    private static int request;
    private static float rendered;
    private static boolean rawLeft;
    private static boolean rawRight;
    private static boolean pendingBag;
    private static boolean pendingDrop;
    private static boolean blockUntilRelease;
    private static boolean bagHeld;
    private static boolean dropHeld;
    private static boolean warning;

    private SurvivalControls() {
    }

    private static KeyMapping binding(String string, int i) {
        return new KeyMapping("key.shootermode.survival_" + string, i, "key.categories.shootermode");
    }

    public static void register() {
        FieldFlow.install();
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SurvivalControls::tick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SurvivalControls::key);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SurvivalControls::opening);
        MinecraftForge.EVENT_BUS.addListener(SurvivalControls::roll);
        MinecraftForge.EVENT_BUS.addListener(SurvivalControls::logout);
        MinecraftForge.EVENT_BUS.addListener(SurvivalControls::leave);
    }

    static void keys(RegisterKeyMappingsEvent registerKeyMappingsEvent) {
        for (KeyMapping keyMapping : new KeyMapping[]{LEFT, RIGHT, BAG, GRENADES, DROP}) {
            registerKeyMappingsEvent.register(keyMapping);
        }
    }

    static boolean scheme(Minecraft minecraft) {
        return minecraft.f_91074_ != null
            && minecraft.f_91073_ != null
            && minecraft.m_91403_() != null
            && !ClientState.inMatch()
            && FieldUiState.activeGame(minecraft)
            && FieldUiState.prefersField();
    }

    static boolean ready(Minecraft minecraft) {
        return scheme(minecraft)
            && minecraft.m_91302_()
            && minecraft.f_91080_ == null
            && minecraft.m_91288_() == minecraft.f_91074_
            && !minecraft.f_91074_.m_5833_()
            && !minecraft.f_91074_.m_7500_()
            && minecraft.f_91074_.m_6084_()
            && minecraft.f_91074_.f_36096_ == minecraft.f_91074_.f_36095_;
    }

    private static void track(Minecraft minecraft) {
        if (owner != minecraft.f_91074_ || connection != minecraft.m_91403_()) {
            clearLocal();
            owner = minecraft.f_91074_;
            connection = minecraft.m_91403_();
        }
    }

    private static void clearLocal() {
        poses.clear();
        owner = null;
        connection = null;
        rendered = 0;
        request = 0;
        nextPing = 0L;
        now = 0L;
        rawRight = false;
        rawLeft = false;
        dropHeld = false;
        bagHeld = false;
        blockUntilRelease = false;
        pendingDrop = false;
        pendingBag = false;
        warning = false;
    }

    private static void logout(LoggingOut loggingOut) {
        clearLocal();
    }

    static boolean same(KeyMapping keyMapping, KeyMapping keyMapping1) {
        return keyMapping.getKey().equals(keyMapping1.getKey())
            && (
                keyMapping.getKeyModifier() == keyMapping1.getKeyModifier()
                    || keyMapping.getKeyModifier() == KeyModifier.NONE
                    || keyMapping1.getKeyModifier() == KeyModifier.NONE
            );
    }

    static boolean claims(KeyMapping keyMapping, KeyMapping keyMapping1) {
        return same(keyMapping, keyMapping1) && keyMapping.isConflictContextAndModifierActive();
    }

    static boolean occupied(KeyMapping keyMapping) {
        return same(BAG, keyMapping) || same(LEFT, keyMapping) || same(RIGHT, keyMapping);
    }

    private static boolean drain(KeyMapping keyMapping) {
        boolean bl = false;

        while (keyMapping.m_90859_()) {
            bl = true;
        }

        return bl;
    }

    private static void consumeVanilla(Minecraft minecraft) {
        Options options = minecraft.f_91066_;
        KeyMapping keyMapping = options.f_92092_;
        KeyMapping keyMapping1 = options.f_92094_;
        if (claims(BAG, keyMapping) || claims(LEFT, keyMapping) || claims(RIGHT, keyMapping) || claims(GRENADES, keyMapping) || claims(DROP, keyMapping)) {
            drain(keyMapping);
        }

        if (occupied(keyMapping1) || same(GRENADES, keyMapping1) || same(DROP, keyMapping1)) {
            drain(keyMapping1);
        }
    }

    private static boolean match(KeyMapping keyMapping, Key key) {
        return keyMapping.m_90832_(key.getKey(), key.getScanCode()) && keyMapping.isConflictContextAndModifierActive();
    }

    static void key(Key key) {
        Minecraft minecraft = Minecraft.m_91087_();
        track(minecraft);
        if (key.getAction() != 0) {
            if (ready(minecraft)) {
                boolean bl4 = match(BAG, key);
                boolean bl5 = match(LEFT, key);
                boolean bl2 = match(RIGHT, key);
                boolean bl3 = match(DROP, key);
                if (bl4 || bl5 || bl2 || bl3 || match(GRENADES, key)) {
                    consumeVanilla(minecraft);
                    if (key.getAction() == 1) {
                        if (bl5) {
                            rawLeft = true;
                        }

                        if (bl2) {
                            rawRight = true;
                        }

                        if (bl4 && !bagHeld) {
                            pendingBag = true;
                            bagHeld = true;
                        }

                        if (bl3 && !dropHeld && !occupied(DROP) && !same(DROP, GRENADES)) {
                            pendingDrop = true;
                            dropHeld = true;
                        }
                    }
                }
            }
        } else {
            boolean bl = LEFT.m_90832_(key.getKey(), key.getScanCode());
            boolean bl1 = RIGHT.m_90832_(key.getKey(), key.getScanCode());
            if (bl) {
                rawLeft = false;
            }

            if (bl1) {
                rawRight = false;
            }

            if (BAG.m_90832_(key.getKey(), key.getScanCode())) {
                bagHeld = false;
            }

            if (DROP.m_90832_(key.getKey(), key.getScanCode())) {
                dropHeld = false;
            }

            if (bl && request < 0 || bl1 && request > 0) {
                send(minecraft, 0);
            }
        }
    }

    static void opening(Opening opening) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (opening.getNewScreen() != null) {
            if (opening.getCurrentScreen() == null
                && opening.getNewScreen().getClass() == InventoryScreen.class
                && ready(minecraft)
                && (pendingBag || rawLeft || rawRight || LEFT.m_90857_() || RIGHT.m_90857_() || BAG.m_90857_())
                && occupied(minecraft.f_91066_.f_92092_)) {
                if (!pendingBag && !BAG.m_90857_()) {
                    opening.setCanceled(true);
                    return;
                }

                pendingBag = false;
                drain(BAG);
                if (fits(minecraft)) {
                    opening.setNewScreen(new FieldInventoryScreen(minecraft.f_91074_));
                } else {
                    opening.setCanceled(true);
                    small(minecraft);
                }
            }

            reset(minecraft);
        }
    }

    private static boolean fits(Minecraft minecraft) {
        return BoardClient.fits(minecraft.m_91268_().m_85445_(), minecraft.m_91268_().m_85446_());
    }

    private static void small(Minecraft minecraft) {
        minecraft.f_91074_.m_5661_(Component.m_237115_("gui.shootermode.more_space"), true);
    }

    private static void tick(ClientTickEvent clientTickEvent) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (clientTickEvent.phase == Phase.START) {
            start(minecraft);
        } else if (request != 0 && !ready(minecraft)) {
            reset(minecraft);
        }
    }

    private static void reset(Minecraft minecraft) {
        pendingDrop = false;
        pendingBag = false;
        if (rawLeft || rawRight || LEFT.m_90857_() || RIGHT.m_90857_()) {
            blockUntilRelease = true;
        }

        rawRight = false;
        rawLeft = false;
        send(minecraft, 0);
        rendered = 0;
    }

    static void start(Minecraft minecraft) {
        track(minecraft);
        now++;
        if (!poses.isEmpty()) {
            if (!FieldUiState.activeGame(minecraft)) poses.clear();
            else poses.values().removeIf(seen -> seen.expiry <= now);
        }

        boolean bl = drain(BAG) && BAG.isConflictContextAndModifierActive();
        boolean bl1 = drain(DROP) && DROP.isConflictContextAndModifierActive();
        drain(LEFT);
        drain(RIGHT);
        boolean bl2 = LEFT.isConflictContextAndModifierActive();
        boolean bl3 = RIGHT.isConflictContextAndModifierActive();
        if (!bl2) {
            rawLeft = false;
        }

        if (!bl3) {
            rawRight = false;
        }

        boolean bl4 = bl2 && (rawLeft || LEFT.m_90857_());
        boolean bl5 = bl3 && (rawRight || RIGHT.m_90857_());
        if (!bl4 && !bl5) {
            blockUntilRelease = false;
        }

        if (!ready(minecraft)) {
            reset(minecraft);
            bagHeld = BAG.m_90857_();
            dropHeld = DROP.m_90857_();
        } else {
            consumeVanilla(minecraft);
            boolean bl6 = pendingBag || bl && !bagHeld;
            boolean bl7 = pendingDrop || bl1 && !dropHeld;
            bagHeld = BAG.m_90857_();
            dropHeld = DROP.m_90857_();
            pendingDrop = false;
            pendingBag = false;
            if (bl6) {
                reset(minecraft);
                if (fits(minecraft)) {
                    minecraft.m_91152_(new FieldInventoryScreen(minecraft.f_91074_));
                } else {
                    small(minecraft);
                }
            } else {
                if (bl7 && !occupied(DROP) && !same(DROP, GRENADES) && !minecraft.f_91074_.m_6117_()) {
                    minecraft.f_91074_.m_108700_(Screen.m_96637_());
                }

                if (LeanPhysics.posture(minecraft.f_91074_)) {
                    int i = bl4 != bl5 && !blockUntilRelease ? (bl4 ? -1 : 1) : 0;
                    if (i != 0 && (!LeanSupport.available() || !LeanCameraHook.class.isAssignableFrom(Camera.class))) {
                        if (!warning) {
                            warning = true;
                            minecraft.f_91074_.m_5661_(Component.m_237115_("gui.shootermode.lean_unavailable"), true);
                        }

                        i = 0;
                    }

                    send(minecraft, i);
                } else {
                    reset(minecraft);
                }
            }
        }
    }

    private static void send(Minecraft minecraft, int i) {
        if (i != request || i != 0 && now >= nextPing) {
            if (request != i && owner != null) {
                target(owner.m_20148_(), 0);
            }

            request = i;
            nextPing = now + 5L;
            if (connection != null && connection == minecraft.m_91403_()) {
                Net.toServer("fieldLean", Integer.toString(i));
            }
        }
    }

    public static boolean receive(String string, String string1) {
        if (!"fieldLean".equals(string)) {
            return false;
        } else {
            Minecraft minecraft = Minecraft.m_91087_();
            track(minecraft);
            if (owner != null && string1 != null && string1.length() >= 38 && string1.length() <= 39 && string1.charAt(36) == '/') {
                try {
                    UUID uUID = UUID.fromString(string1.substring(0, 36));
                    int i = Integer.parseInt(string1.substring(37));
                    if (i != -1 && i != 1 || request != i && uUID.equals(owner.m_20148_())) {
                        target(uUID, 0);
                    } else {
                        target(uUID, i);
                    }
                } catch (IllegalArgumentException illegalArgumentException) {
                }

                return true;
            } else {
                return true;
            }
        }
    }

    private static float clock() {
        return now + Minecraft.m_91087_().m_91296_();
    }

    private static void target(UUID id, int side) {
        float t = clock();
        Seen old = poses.get(id);
        if (old == null && side == 0) return;
        if (old != null && old.side == side) {
            if (side != 0) old.expiry = now + 16L;
            return;
        }
        poses.put(id, new Seen(side, old == null ? 0 : old.at(t), t, now + (side == 0 ? 5 : 16)));
    }

    private static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel().f_46443_ && event.getEntity() instanceof Player player) {
            poses.remove(player.m_20148_());
            if (player == owner) clearLocal();
        }
    }

    public static float amount(Player player) {
        if (player == null || poses.isEmpty()) return 0;
        Minecraft mc = Minecraft.m_91087_();
        boolean self = player == mc.f_91074_;
        if (player.m_9236_() != mc.f_91073_ || !LeanPhysics.posture(player) ||
                (self ? !ready(mc) : !FieldUiState.activeGame(mc))) return 0;
        Seen pose = poses.get(player.m_20148_());
        return pose == null || pose.expiry <= now ? 0 : pose.at(clock());
    }

    public static Vec3 camera(Entity entity, Vec3 position, boolean third, boolean front) {
        rendered = 0;
        Minecraft mc = Minecraft.m_91087_();
        if (entity != mc.f_91074_ || front || !ready(mc)) return position;
        LocalPlayer player = mc.f_91074_;
        float tilt = amount(player);
        if (Math.abs(tilt) < 0.001F) return position;
        int side = tilt < 0 ? -1 : 1;
        Vec3 eye = player.m_146892_();
        Vec3 leanEye = LeanPhysics.shift(player, eye, side);
        if (leanEye == eye || position.m_82557_(eye) > (third ? 7.0 : 1.0)) return position;
        Vec3 shifted = LeanPhysics.shift(player, position, side);
        if (shifted == position || third && !LeanPhysics.lineClear(player, leanEye, shifted)) return position;
        if (!third) rendered = tilt;
        float f = Math.abs(tilt);
        return position.m_82520_((shifted.f_82479_ - position.f_82479_) * f,
                (shifted.f_82480_ - position.f_82480_) * f, (shifted.f_82481_ - position.f_82481_) * f);
    }

    private static void roll(ComputeCameraAngles event) {
        if (rendered != 0 && ready(Minecraft.m_91087_())) {
            event.setRoll(event.getRoll() + rendered * 10.0F);
        }
    }

    private static final class Seen {
        final int side;
        final float from;
        final float start;
        long expiry;

        Seen(int side, float from, float start, long expiry) {
            this.side = side;
            this.from = from;
            this.start = start;
            this.expiry = expiry;
        }

        float at(float now) {
            float t = Math.max(0, Math.min(1, (now - start) / 4.0F));
            return from + (side - from) * t * t * (3 - 2 * t);
        }
    }
}
