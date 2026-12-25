package dev.shootermode.survival;

import dev.shootermode.net.Net;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;

public final class FieldMovement {
    static final WeakHashMap<ServerPlayer, FieldMovement.State> states = new WeakHashMap<>();
    private static final long POSE_COOLDOWN_TICKS = 16L;

    private FieldMovement() {
    }

    public static void register() {
        MantleServer.register();
        MinecraftForge.EVENT_BUS.addListener(FieldMovement::tick);
        MinecraftForge.EVENT_BUS.addListener(FieldMovement::logout);
        MinecraftForge.EVENT_BUS.addListener(FieldMovement::dimension);
    }

    static void logout(PlayerLoggedOutEvent playerLoggedOutEvent) {
        if (playerLoggedOutEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            MatchMantlePermit.revoke(serverPlayer,false);
            reset(serverPlayer, false);
        }
    }

    static void dimension(PlayerChangedDimensionEvent playerChangedDimensionEvent) {
        if (playerChangedDimensionEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            MatchMantlePermit.revoke(serverPlayer,true);
            reset(serverPlayer, true);
        }
    }

    static boolean eligible(ServerPlayer serverPlayer) {
        if (serverPlayer != null
            && serverPlayer.m_6084_()
            && !serverPlayer.m_213877_()
            && !serverPlayer.m_5833_()
            && !serverPlayer.m_7500_()
            && serverPlayer.m_20202_() == null
            && !serverPlayer.m_20069_()
            && !serverPlayer.m_20077_()
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL) {
            Pose pose = serverPlayer.m_20089_();
            return (pose == Pose.STANDING || pose == Pose.CROUCHING || pose == Pose.SWIMMING) && SurvivalEvents.activeIn(serverPlayer.m_284548_());
        } else {
            return false;
        }
    }

    private static void disable(ServerPlayer serverPlayer, FieldMovement.State state, boolean bl) {
        if (state.prone) {
            state.prone = false;
            if (serverPlayer.getForcedPose() == Pose.SWIMMING) {
                serverPlayer.setForcedPose(null);
            }

            if (bl) {
                Net.toPlayer(serverPlayer, "fieldMotion", "up");
            }
        }
    }

    static void reset(ServerPlayer serverPlayer, boolean bl) {
        MantleServer.reset(serverPlayer, bl);
        FieldMovement.State state = states.remove(serverPlayer);
        if (state != null) {
            disable(serverPlayer, state, bl);
        }
    }

    static boolean loaded(ServerLevel serverLevel, double d, double e, double f) {
        int i = (int)Math.floor(d);
        int j = (int)Math.floor(e);
        int k = (int)Math.floor(f);

        for (int l : new int[]{-2, 2}) {
            for (int m : new int[]{-2, 2}) {
                if (!serverLevel.m_46805_(new BlockPos(i + l, j, k + m))) {
                    return false;
                }
            }
        }

        return true;
    }

    static boolean room(ServerPlayer serverPlayer, double d) {
        double e = serverPlayer.m_20185_();
        double f = serverPlayer.m_20186_();
        double g = serverPlayer.m_20189_();
        ServerLevel serverLevel = serverPlayer.m_284548_();
        return loaded(serverLevel, e, f, g) && serverLevel.m_45756_(serverPlayer, new AABB(e - 0.3, f + 0.002, g - 0.3, e + 0.3, f + d, g + 0.3));
    }

    private static void pose(ServerPlayer serverPlayer, FieldMovement.State state, boolean bl, long now) {
        if (state.prone == bl) {
            Net.toPlayer(serverPlayer, "fieldMotion", bl ? "down" : "up");
        } else if (now < state.nextPoseChange && state.nextPoseChange - now <= POSE_COOLDOWN_TICKS) {
            // An opposite pose request cannot change state until the successful
            // previous transition's cooldown expires. Keep collision refusal distinct.
            Net.toPlayer(serverPlayer, "fieldMotion", "cooldown");
        } else {
            if (bl) {
                if (serverPlayer.getForcedPose() != null
                    || !serverPlayer.m_20096_()
                    || serverPlayer.m_20089_() == Pose.SWIMMING
                    || MantleServer.active(serverPlayer)
                    || !room(serverPlayer, 0.6)) {
                    Net.toPlayer(serverPlayer, "fieldMotion", "up");
                    return;
                }

                serverPlayer.setForcedPose(Pose.SWIMMING);
                serverPlayer.m_20124_(Pose.SWIMMING);
                serverPlayer.m_6858_(false);
                state.prone = true;
                state.nextPoseChange = now + POSE_COOLDOWN_TICKS;
                Net.toPlayer(serverPlayer, "fieldMotion", "down");
            } else {
                if (!room(serverPlayer, 1.8)) {
                    Net.toPlayer(serverPlayer, "fieldMotion", "blocked");
                    return;
                }

                disable(serverPlayer, state, true);
                state.nextPoseChange = now + POSE_COOLDOWN_TICKS;
            }
        }
    }

    public static boolean receive(ServerPlayer player, String type, String action) {
        if(MatchMantlePermit.receive(player,type,action)) return true;
        if (!"fieldMotion".equals(type)) return false;
        if (player == null) return true;
        if ("reset".equals(action)) {
            if(MatchMantlePermit.participant(player)) {
                State state=states.remove(player);
                if(state!=null) disable(player,state,true);
            } else reset(player, true);
        } else if (!MatchMantlePermit.participant(player) && eligible(player) && player.f_36095_ == player.f_36096_) {
            if ("up".equals(action) || "down".equals(action)) {
                long now = player.m_284548_().m_46467_();
                State state = states.computeIfAbsent(player, ignored -> new State());
                if (now >= state.nextAction || state.nextAction - now > 4L) {
                    state.nextAction = now + 4;
                    state.last = now;
                    pose(player, state, "down".equals(action), now);
                }
            } else {
                if(!MatchMantlePermit.participant(player)) MantleServer.receive(player, action);
            }
        }
        return true;
    }

    public static boolean climbing(ServerPlayer player) {
        return MantleServer.active(player);
    }

    static void tick(PlayerTickEvent event) {
        if (event.phase == Phase.END && event.player instanceof ServerPlayer player) {
            MatchPoseServer.tick(player);
            State state = states.get(player);
            if (state == null) return;
            long now = player.m_284548_().m_46467_();
            if (!eligible(player) || now < state.last) {
                if(MatchMantlePermit.participant(player)) {
                    states.remove(player);disable(player,state,true);
                } else reset(player, true);
            } else if (state.prone) {
                if (player.getForcedPose() != Pose.SWIMMING) {
                    disable(player, state, true);
                    return;
                }
                player.m_6858_(false);
                if (now % 30L == 0) Net.toPlayer(player, "fieldMotion", "down");
            } else if (now - state.last > 40L) {
                states.remove(player);
            }
        }
    }

    static final class State {
        boolean prone;
        long nextAction;
        long nextPoseChange;
        long last;
    }
}
