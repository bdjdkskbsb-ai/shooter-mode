package dev.shootermode.survival.lean;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class LeanPhysics {
    private LeanPhysics() {
    }

    public static boolean posture(Player player) {
        if (player != null && player.m_6084_() && player.m_20202_() == null && !player.m_5833_() && !player.m_7500_() && player.f_36096_ == player.f_36095_) {
            Pose pose = player.m_20089_();
            return pose == Pose.STANDING || pose == Pose.CROUCHING;
        } else {
            return false;
        }
    }

    public static Vec3 shift(Player player, Vec3 vec3, int i) {
        if ((i == -1 || i == 1) && posture(player)) {
            double d = Math.toRadians(player.m_146908_());
            if (!Double.isFinite(d)) {
                return vec3;
            } else {
                double e = i * (player.m_20089_() == Pose.CROUCHING ? 0.31 : 0.36);
                Vec3 vec31 = vec3.m_82520_(-Math.cos(d) * e, -0.035, -Math.sin(d) * e);
                return clear(player, vec3, vec31) ? vec31 : vec3;
            }
        } else {
            return vec3;
        }
    }

    public static boolean lineClear(Player player, Vec3 vec3, Vec3 vec31) {
        Level level = player.m_9236_();
        if (level != null && !(vec3.m_82557_(vec31) > 8.0)) {
            for (double d : new double[]{vec3.f_82479_, vec31.f_82479_}) {
                for (double e : new double[]{vec3.f_82481_, vec31.f_82481_}) {
                    if (!level.m_46805_(new BlockPos((int)Math.floor(d), (int)Math.floor(vec3.f_82480_), (int)Math.floor(e)))) {
                        return false;
                    }
                }
            }

            for (Block block : new Block[]{Block.VISUAL, Block.COLLIDER}) {
                if (level.m_45547_(new ClipContext(vec3, vec31, block, Fluid.NONE, player)).m_6662_() != Type.MISS) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static boolean clear(Player player, Vec3 vec3, Vec3 vec31) {
        Level level = player.m_9236_();
        if (level == null) {
            return false;
        } else {
            double d = Math.min(vec3.f_82479_, vec31.f_82479_) - 0.16;
            double e = Math.max(vec3.f_82479_, vec31.f_82479_) + 0.16;
            double f = Math.min(vec3.f_82481_, vec31.f_82481_) - 0.16;
            double g = Math.max(vec3.f_82481_, vec31.f_82481_) + 0.16;
            double h = Math.min(vec3.f_82480_, vec31.f_82480_) - 0.23;
            double i = Math.max(vec3.f_82480_, vec31.f_82480_) + 0.13;
            if (!Double.isFinite(d + e + f + g + h + i)) {
                return false;
            } else {
                for (int j : new int[]{(int)Math.floor(d) - 1, (int)Math.floor(e) + 1}) {
                    for (int k : new int[]{(int)Math.floor(f) - 1, (int)Math.floor(g) + 1}) {
                        if (!level.m_46805_(new BlockPos(j, (int)Math.floor(h), k))) {
                            return false;
                        }
                    }
                }

                return !level.m_45756_(player, new AABB(d, h, f, e, i, g))
                    ? false
                    : level.m_45547_(new ClipContext(vec3, vec31, Block.VISUAL, Fluid.NONE, player)).m_6662_() == Type.MISS;
            }
        }
    }
}
