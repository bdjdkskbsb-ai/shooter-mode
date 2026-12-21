package dev.shootermode.client;

import dev.shootermode.net.Net;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.InputEvent.Key;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.EventPriority;

public final class FieldMovementKeys {
    static final KeyMapping PRONE = new KeyMapping("key.shootermode.prone", 90, "key.categories.shootermode");
    static final KeyMapping LEDGE = new KeyMapping("key.shootermode.ledge", 85, "key.categories.shootermode");
    static LocalPlayer owner;
    static boolean forced;
    static boolean previousP;
    static boolean previousL;
    static int wait;
    private static boolean rawProne;
    private static boolean rawLedge;
    private static boolean latchedP;
    private static boolean latchedL;

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FieldMovementKeys::tick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FieldMovementKeys::key);
        MinecraftForge.EVENT_BUS.addListener(FieldMovementKeys::input);
        MinecraftForge.EVENT_BUS.addListener(FieldMovementKeys::logout);
    }

    public static void keys(RegisterKeyMappingsEvent registerKeyMappingsEvent) {
        registerKeyMappingsEvent.register(PRONE);
        registerKeyMappingsEvent.register(LEDGE);
    }

    private static void logout(LoggingOut loggingOut) {
        clear();
        owner = null;
    }

    private static void clear() {
        if (forced && owner != null && owner.getForcedPose() == Pose.SWIMMING) {
            owner.setForcedPose(null);
        }

        latchedL = false;
        latchedP = false;
        rawLedge = false;
        rawProne = false;
        previousL = false;
        previousP = false;
        forced = false;
        wait = 0;
    }

    private static void track(Minecraft minecraft) {
        if (owner != minecraft.f_91074_) {
            clear();
            owner = minecraft.f_91074_;
        }
    }

    public static boolean receive(String string, String string1) {
        if (!"fieldMotion".equals(string)) {
            return false;
        } else {
            Minecraft minecraft = Minecraft.m_91087_();
            track(minecraft);
            if (owner == null) {
                return true;
            } else if ("up".equals(string1)) {
                clear();
                return true;
            } else if ("blocked".equals(string1)) {
                owner.m_5661_(Component.m_237115_("gui.shootermode.cannot_stand"), true);
                return true;
            } else if (!"down".equals(string1)) {
                return true;
            } else if (SurvivalControls.scheme(minecraft)
                && owner.m_20202_() == null
                && owner.m_6084_()
                && !owner.m_20069_()
                && !owner.m_20077_()
                && (owner.getForcedPose() == null || forced && owner.getForcedPose() == Pose.SWIMMING)) {
                forced = true;
                wait = 65;
                owner.setForcedPose(Pose.SWIMMING);
                owner.m_20124_(Pose.SWIMMING);
                return true;
            } else {
                Net.toServer("fieldMotion", "reset");
                clear();
                return true;
            }
        }
    }

    private static boolean drain(KeyMapping keyMapping) {
        boolean bl = false;

        while (keyMapping.m_90859_()) {
            bl = true;
        }

        return bl;
    }

    private static void tick(ClientTickEvent clientTickEvent) {
        if (clientTickEvent.phase == Phase.START) {
            start(Minecraft.m_91087_());
        }
    }

    static void key(Key key) {
        Minecraft minecraft = Minecraft.m_91087_();
        track(minecraft);
        boolean bl = PRONE.m_90832_(key.getKey(), key.getScanCode());
        boolean bl1 = LEDGE.m_90832_(key.getKey(), key.getScanCode());
        if (key.getAction() == 0) {
            if (bl) {
                latchedP = false;
            }

            if (bl1) {
                latchedL = false;
            }
        } else if (key.getAction() == 1 && SurvivalControls.ready(minecraft)) {
            if (bl && !latchedP && PRONE.isConflictContextAndModifierActive()) {
                latchedP = true;
                rawProne = true;
            }

            if (bl1 && !latchedL && LEDGE.isConflictContextAndModifierActive()) {
                latchedL = true;
                rawLedge = true;
            }
        }
    }

    static void start(Minecraft minecraft) {
        track(minecraft);
        boolean bl = (drain(PRONE) && !previousP || rawProne) && PRONE.isConflictContextAndModifierActive();
        boolean bl1 = (drain(LEDGE) && !previousL || rawLedge) && LEDGE.isConflictContextAndModifierActive();
        rawLedge = false;
        rawProne = false;
        if (!SurvivalControls.ready(minecraft)) {
            latchedL = false;
            latchedP = false;
        }

        previousP = PRONE.m_90857_();
        previousL = LEDGE.m_90857_();
        if (forced
            && (
                --wait <= 0
                    || !SurvivalControls.scheme(minecraft)
                    || owner.m_20202_() != null
                    || !owner.m_6084_()
                    || owner.m_20069_()
                    || owner.m_20077_()
                    || owner.getForcedPose() != Pose.SWIMMING
            )) {
            if (minecraft.m_91403_() != null) {
                Net.toServer("fieldMotion", "reset");
            }

            clear();
        }

        if (SurvivalControls.ready(minecraft)) {
            KeyMapping keyMapping = minecraft.f_91066_.f_92092_;
            KeyMapping keyMapping1 = minecraft.f_91066_.f_92094_;
            if (SurvivalControls.claims(PRONE, keyMapping) || SurvivalControls.claims(LEDGE, keyMapping)) {
                drain(keyMapping);
            }

            if (SurvivalControls.same(keyMapping1, PRONE) || SurvivalControls.same(keyMapping1, LEDGE)) {
                drain(keyMapping1);
            }

            if (owner.m_20202_() == null && !owner.m_20069_() && !owner.m_20077_()) {
                if (bl
                    && !SurvivalControls.occupied(PRONE)
                    && !SurvivalControls.same(PRONE, SurvivalControls.DROP)
                    && !SurvivalControls.same(PRONE, SurvivalControls.GRENADES)) {
                    Net.toServer("fieldMotion", forced ? "up" : "down");
                } else if (!bl
                    && bl1
                    && !forced
                    && (owner.f_108618_.f_108567_ > 0.01F || minecraft.f_91066_.f_92085_.m_90857_())
                    && !SurvivalControls.occupied(LEDGE)
                    && !SurvivalControls.same(LEDGE, SurvivalControls.DROP)
                    && !SurvivalControls.same(LEDGE, SurvivalControls.GRENADES)) {
                    Net.toServer("fieldMotion", "ledge");
                }
            }
        }
    }

    static void input(MovementInputUpdateEvent movementInputUpdateEvent) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (movementInputUpdateEvent.getEntity() == minecraft.f_91074_ && SurvivalControls.ready(minecraft)) {
            adjust(minecraft.f_91074_, movementInputUpdateEvent.getInput());
        }
    }

    static void adjust(LocalPlayer localPlayer, Input input) {
        if (localPlayer.m_20202_() == null && !localPlayer.m_20069_() && !localPlayer.m_20077_()) {
            float f = Math.max(0.3F, Math.min(1.0F, 0.3F + EnchantmentHelper.m_220302_(localPlayer)));
            if (forced && owner == localPlayer && localPlayer.getForcedPose() == Pose.SWIMMING) {
                float g = 0.23F / (localPlayer.m_108635_() ? f : 1.0F);
                input.f_108566_ *= g;
                input.f_108567_ *= g;
                input.f_108572_ = false;
                localPlayer.m_6858_(false);
            } else if (localPlayer.m_6047_() && localPlayer.m_108635_() && localPlayer.m_20089_() != Pose.SWIMMING) {
                input.f_108566_ = Math.max(-1.0F, Math.min(1.0F, input.f_108566_ / f));
                input.f_108567_ = Math.max(-1.0F, Math.min(1.0F, input.f_108567_ / f));
            }
        }
    }
}
