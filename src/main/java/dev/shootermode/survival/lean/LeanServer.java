package dev.shootermode.survival.lean;

import dev.shootermode.net.Net;
import dev.shootermode.survival.SurvivalEvents;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.network.PacketDistributor;

public final class LeanServer {
    private static final WeakHashMap<ServerPlayer, LeanServer.State> states = new WeakHashMap<>();

    private LeanServer() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(LeanServer::tick);
        MinecraftForge.EVENT_BUS.addListener(LeanServer::logout);
        MinecraftForge.EVENT_BUS.addListener(LeanServer::dimension);
        MinecraftForge.EVENT_BUS.addListener(LeanServer::respawn);
        MinecraftForge.EVENT_BUS.addListener(LeanServer::death);
        MinecraftForge.EVENT_BUS.addListener(LeanServer::tracking);
    }

    private static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) clear(player);
    }

    private static void tracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer actor) {
            State state = states.get(actor);
            if (state != null && state.visible != 0 && eligible(actor)
                    && actor.m_284548_().m_46467_() < state.expires) {
                Net.toPlayer(viewer, "fieldLean", actor.m_20148_() + "/" + state.visible);
            }
        }
    }

    private static void logout(PlayerLoggedOutEvent playerLoggedOutEvent) {
        if (playerLoggedOutEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            states.remove(serverPlayer);
        }
    }

    private static void dimension(PlayerChangedDimensionEvent playerChangedDimensionEvent) {
        if (playerChangedDimensionEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            clear(serverPlayer);
        }
    }

    private static void respawn(PlayerRespawnEvent playerRespawnEvent) {
        if (playerRespawnEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            clear(serverPlayer);
        }
    }

    static boolean eligible(ServerPlayer serverPlayer) {
        return LeanPhysics.posture(serverPlayer)
            && !dev.shootermode.survival.FieldMovement.climbing(serverPlayer)
            && !serverPlayer.m_213877_()
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && LeanSupport.available();
    }

    private static void sync(ServerPlayer serverPlayer, int i) {
        Net.CH
            .send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> serverPlayer), new Net.S2C("fieldLean", serverPlayer.m_20148_().toString() + "/" + i));
    }

    static void clear(ServerPlayer serverPlayer) {
        LeanServer.State state = states.remove(serverPlayer);
        if (state != null && state.visible != 0) {
            sync(serverPlayer, 0);
        }
    }

    public static boolean receive(ServerPlayer serverPlayer, String string, String string1) {
        if (!"fieldLean".equals(string)) {
            return false;
        } else if (serverPlayer == null) {
            return true;
        } else {
            int i = "1".equals(string1) ? 1 : ("-1".equals(string1) ? -1 : 0);
            if (i != 0 && eligible(serverPlayer)) {
                long l = serverPlayer.m_284548_().m_46467_();
                LeanServer.State state = states.computeIfAbsent(serverPlayer, serverPlayer1 -> new LeanServer.State());
                state.wanted = i;
                state.expires = l + 14L;
                if (state.lastChange != l) {
                    state.lastChange = l;
                    refresh(serverPlayer, state, l);
                }

                return true;
            } else {
                clear(serverPlayer);
                return true;
            }
        }
    }

    private static void tick(PlayerTickEvent playerTickEvent) {
        if (playerTickEvent.phase == Phase.END && playerTickEvent.player instanceof ServerPlayer serverPlayer) {
            update(serverPlayer);
        }
    }

    static void update(ServerPlayer serverPlayer) {
        LeanServer.State state = states.get(serverPlayer);
        if (state != null) {
            long l = serverPlayer.m_284548_().m_46467_();
            if (eligible(serverPlayer) && l < state.expires && state.expires - l <= 14L) {
                refresh(serverPlayer, state, l);
            } else {
                clear(serverPlayer);
            }
        }
    }

    private static void refresh(ServerPlayer serverPlayer, LeanServer.State state, long l) {
        Vec3 vec3 = serverPlayer.m_146892_();
        int i = LeanPhysics.shift(serverPlayer, vec3, state.wanted) == vec3 ? 0 : state.wanted;
        if (i != state.visible || l >= state.nextSync) {
            state.visible = i;
            state.nextSync = l + 10L;
            sync(serverPlayer, i);
        }
    }

    public static Vec3 shot(ServerPlayer serverPlayer, Vec3 vec3) {
        LeanServer.State state = states.get(serverPlayer);
        if (state != null && state.visible != 0 && state.wanted == state.visible) {
            long l = serverPlayer.m_284548_().m_46467_();
            if (!eligible(serverPlayer) || l >= state.expires || state.expires - l > 14L) {
                clear(serverPlayer);
                return vec3;
            } else if (vec3.f_82479_ == serverPlayer.m_20185_() && vec3.f_82480_ == serverPlayer.m_20188_() && vec3.f_82481_ == serverPlayer.m_20189_()) {
                Vec3 vec31 = LeanPhysics.shift(serverPlayer, vec3, state.visible);
                if (vec31 == vec3) {
                    state.visible = 0;
                    state.nextSync = l + 10L;
                    sync(serverPlayer, 0);
                }

                return vec31;
            } else {
                return vec3;
            }
        } else {
            return vec3;
        }
    }

    private static final class State {
        int wanted;
        int visible;
        long expires;
        long nextSync;
        long lastChange = Long.MIN_VALUE;
    }
}
