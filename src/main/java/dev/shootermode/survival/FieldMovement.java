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

    private FieldMovement() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(FieldMovement::tick);
        MinecraftForge.EVENT_BUS.addListener(FieldMovement::logout);
        MinecraftForge.EVENT_BUS.addListener(FieldMovement::dimension);
    }

    static void logout(PlayerLoggedOutEvent playerLoggedOutEvent) {
        if (playerLoggedOutEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            reset(serverPlayer, false);
        }
    }

    static void dimension(PlayerChangedDimensionEvent playerChangedDimensionEvent) {
        if (playerChangedDimensionEvent.getEntity() instanceof ServerPlayer serverPlayer) {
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

    private static boolean room(ServerPlayer serverPlayer, double d) {
        double e = serverPlayer.m_20185_();
        double f = serverPlayer.m_20186_();
        double g = serverPlayer.m_20189_();
        ServerLevel serverLevel = serverPlayer.m_284548_();
        return loaded(serverLevel, e, f, g) && serverLevel.m_45756_(serverPlayer, new AABB(e - 0.3, f + 0.002, g - 0.3, e + 0.3, f + d, g + 0.3));
    }

    private static void pose(ServerPlayer serverPlayer, FieldMovement.State state, boolean bl) {
        if (state.prone == bl) {
            Net.toPlayer(serverPlayer, "fieldMotion", bl ? "down" : "up");
        } else {
            if (bl) {
                if (serverPlayer.getForcedPose() != null
                    || !serverPlayer.m_20096_()
                    || serverPlayer.m_20089_() == Pose.SWIMMING
                    || state.climbing != null
                    || !room(serverPlayer, 0.6)) {
                    Net.toPlayer(serverPlayer, "fieldMotion", "up");
                    return;
                }

                serverPlayer.setForcedPose(Pose.SWIMMING);
                serverPlayer.m_20124_(Pose.SWIMMING);
                serverPlayer.m_6858_(false);
                state.prone = true;
                Net.toPlayer(serverPlayer, "fieldMotion", "down");
            } else {
                if (!room(serverPlayer, 1.8)) {
                    Net.toPlayer(serverPlayer, "fieldMotion", "blocked");
                    return;
                }

                disable(serverPlayer, state, true);
            }
        }
    }

    public static boolean receive(ServerPlayer serverPlayer, String string, String string1) {
        if (!"fieldMotion".equals(string)) {
            return false;
        } else if (serverPlayer == null) {
            return true;
        } else if ("reset".equals(string1)) {
            FieldMovement.State state1 = states.get(serverPlayer);
            if (state1 != null) {
                state1.climbing = null;
                disable(serverPlayer, state1, true);
            }

            return true;
        } else if (!"up".equals(string1) && !"down".equals(string1) && !"ledge".equals(string1)) {
            return true;
        } else if (eligible(serverPlayer) && serverPlayer.f_36095_ == serverPlayer.f_36096_) {
            long l = serverPlayer.m_284548_().m_46467_();
            FieldMovement.State state = states.computeIfAbsent(serverPlayer, serverPlayer1 -> new FieldMovement.State());
            if (l < state.nextAction && state.nextAction - l <= 4L) {
                return true;
            } else {
                state.nextAction = l + 4L;
                state.last = l;
                if (!"ledge".equals(string1)) {
                    pose(serverPlayer, state, "down".equals(string1));
                    return true;
                } else if (!state.prone
                    && state.climbing == null
                    && !state.mustLand
                    && l >= state.nextClimb
                    && serverPlayer.getForcedPose() == null
                    && serverPlayer.m_20089_() == Pose.STANDING
                    && serverPlayer.m_20096_()
                    && !serverPlayer.m_6117_()) {
                    FieldMovement.Ledge ledge = find(serverPlayer, l);
                    if (ledge == null) {
                        return true;
                    } else {
                        state.climbing = ledge;
                        state.nextClimb = l + 36L;
                        state.mustLand = true;
                        double d = ledge.landing.m_123342_() - ledge.y;
                        push(serverPlayer, 0.0, d > 1.25 ? 0.595 : 0.445, 0.0);
                        return true;
                    }
                } else {
                    return true;
                }
            }
        } else {
            return true;
        }
    }

    private static void push(ServerPlayer serverPlayer, double d, double e, double f) {
        serverPlayer.m_20334_(d, e, f);
        serverPlayer.f_19864_ = true;
    }

    private static FieldMovement.Ledge find(ServerPlayer serverPlayer, long l) {
        double d = serverPlayer.m_20185_();
        double e = serverPlayer.m_20186_();
        double f = serverPlayer.m_20189_();
        double g = Math.toRadians(serverPlayer.m_146908_());
        double h = -Math.sin(g);
        double i = Math.cos(g);
        int j = Math.abs(h) > 0.92 ? (int)Math.signum(h) : 0;
        int k = Math.abs(i) > 0.92 ? (int)Math.signum(i) : 0;
        if (j == 0 == (k == 0)) {
            return null;
        } else {
            ServerLevel serverLevel = serverPlayer.m_284548_();
            int m = (int)Math.floor(d);
            int n = (int)Math.floor(e + 0.01);
            int o = (int)Math.floor(f);
            double p = j != 0 ? (m + 0.5 + j * 0.5 - d) * j : (o + 0.5 + k * 0.5 - f) * k;
            if (!(p < 0.295) && !(p > 0.64) && !(Math.abs(e - n) > 0.05) && loaded(serverLevel, d, e, f)) {
                if (!safeSupport(serverLevel, new BlockPos(m, n, o))) {
                    return null;
                } else {
                    for (int q = 1; q <= 2; q++) {
                        BlockPos blockPos = new BlockPos(m + j, n + q, o + k);
                        FieldMovement.Ledge ledge = new FieldMovement.Ledge(d, e, f, j, k, blockPos, l);
                        if (path(serverPlayer, ledge)) {
                            double r = d + j * (p + 0.1);
                            double s = f + k * (p + 0.1);
                            if (!serverLevel.m_45756_(serverPlayer, new AABB(r - 0.07, e + 0.12, s - 0.07, r + 0.07, e + 0.83, s + 0.07))) {
                                return ledge;
                            }
                        }
                    }

                    return null;
                }
            } else {
                return null;
            }
        }
    }

    private static boolean safeSupport(ServerLevel serverLevel, BlockPos blockPos) {
        return serverLevel.m_6857_().m_61937_(blockPos) && SurvivalEntry.standing(serverLevel, blockPos);
    }

    private static boolean path(ServerPlayer serverPlayer, FieldMovement.Ledge ledge) {
        ServerLevel serverLevel = serverPlayer.m_284548_();
        double d = ledge.x;
        double e = ledge.z;
        if (loaded(serverLevel, d, ledge.y, e) && safeSupport(serverLevel, ledge.landing)) {
            double f = ledge.landing.m_123341_() + 0.5;
            double g = ledge.landing.m_123343_() + 0.5;
            double h = ledge.landing.m_123342_();
            return !serverLevel.m_45756_(serverPlayer, new AABB(d - 0.3, ledge.y + 0.003, e - 0.3, d + 0.3, h + 2.16, e + 0.3))
                ? false
                : serverLevel.m_45756_(
                    serverPlayer, new AABB(Math.min(d, f) - 0.3, h + 0.003, Math.min(e, g) - 0.3, Math.max(d, f) + 0.3, h + 2.16, Math.max(e, g) + 0.3)
                );
        } else {
            return false;
        }
    }

    static void tick(PlayerTickEvent playerTickEvent) {
        if (playerTickEvent.phase == Phase.END && playerTickEvent.player instanceof ServerPlayer serverPlayer) {
            advance(serverPlayer);
        }
    }

    static void advance(ServerPlayer serverPlayer) {
        FieldMovement.State state = states.get(serverPlayer);
        if (state != null) {
            if (!eligible(serverPlayer)) {
                reset(serverPlayer, true);
            } else {
                long l = serverPlayer.m_284548_().m_46467_();
                if (l < state.last) {
                    reset(serverPlayer, true);
                } else {
                    if (state.prone) {
                        if (serverPlayer.getForcedPose() != Pose.SWIMMING) {
                            disable(serverPlayer, state, true);
                            return;
                        }

                        serverPlayer.m_6858_(false);
                        if (l % 30L == 0L) {
                            Net.toPlayer(serverPlayer, "fieldMotion", "down");
                        }
                    }

                    if (state.climbing == null) {
                        if (state.mustLand && l >= state.nextClimb && serverPlayer.m_20096_()) {
                            state.mustLand = false;
                        }

                        if (!state.prone && !state.mustLand && l - state.last > 40L) {
                            states.remove(serverPlayer);
                        }
                    } else {
                        FieldMovement.Ledge ledge = state.climbing;
                        if (l - ledge.began > 14L
                            || serverPlayer.f_36095_ != serverPlayer.f_36096_
                            || serverPlayer.getForcedPose() != null
                            || serverPlayer.m_6117_()
                            || serverPlayer.m_20089_() != Pose.STANDING
                            || Math.abs(serverPlayer.m_20185_() - ledge.x) > 1.45
                            || Math.abs(serverPlayer.m_20189_() - ledge.z) > 1.45
                            || serverPlayer.m_20186_() < ledge.y - 0.1
                            || serverPlayer.m_20186_() > ledge.landing.m_123342_() + 0.65
                            || !path(serverPlayer, ledge)) {
                            state.climbing = null;
                        } else if (!(serverPlayer.m_20186_() < ledge.landing.m_123342_() + 0.01)) {
                            double d = ledge.landing.m_123341_() + 0.5 - serverPlayer.m_20185_();
                            double e = ledge.landing.m_123343_() + 0.5 - serverPlayer.m_20189_();
                            double f = Math.hypot(d, e);
                            if (!(f < 0.18) && !(d * ledge.dx + e * ledge.dz < 0.0)) {
                                double g = Math.min(0.19, f) / f;
                                push(serverPlayer, d * g, Math.max(0.005, Math.min(0.08, serverPlayer.m_20184_().f_82480_)), e * g);
                            } else {
                                state.climbing = null;
                            }
                        }
                    }
                }
            }
        }
    }

    record Ledge(double x, double y, double z, int dx, int dz, BlockPos landing, long began) {
    }

    static final class State {
        boolean prone;
        FieldMovement.Ledge climbing;
        long nextAction;
        long nextClimb;
        boolean mustLand;
        long last;
    }
}
