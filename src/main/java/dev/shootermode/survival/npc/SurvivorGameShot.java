package dev.shootermode.survival.npc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

final class SurvivorGameShot {
    static final double MAX_RANGE = 30.0;
    static final double STANDOFF_RANGE = 27.5;
    private static final double[] SEARCH_HEIGHTS = new double[]{0.58, 0.81, 0.35};

    private SurvivorGameShot() {
    }

    static SurvivorVolley.Round fire(ServerLevel serverLevel, SurvivorNpc survivorNpc, LivingEntity livingEntity, int i) {
        return fire(serverLevel, survivorNpc, livingEntity, i, false);
    }

    static SurvivorVolley.Round fireZombie(ServerLevel serverLevel, Zombie zombie, LivingEntity livingEntity, int i) {
        return fire(serverLevel, zombie, livingEntity, i, true);
    }

    private static SurvivorVolley.Round fire(ServerLevel serverLevel, Mob mob, LivingEntity livingEntity, int i, boolean bl) {
        if (livingEntity.m_6084_() && livingEntity.m_6087_() && !livingEntity.m_5833_()) {
            Vec3 vec3 = mob.m_146892_();
            if (!serverLevel.m_6425_(BlockPos.m_274446_(vec3)).m_76178_()) {
                return SurvivorVolley.Round.WALL;
            } else {
                AABB aABB = livingEntity.m_20191_();
                Vec3 vec31 = null;
                boolean bl1 = false;

                for (double d : SEARCH_HEIGHTS) {
                    Vec3 vec32 = new Vec3(aABB.m_82399_().f_82479_, aABB.f_82289_ + aABB.m_82376_() * d, aABB.m_82399_().f_82481_);
                    Vec3 vec33 = vec32.m_82546_(vec3);
                    if (inRange(vec33.m_82556_())) {
                        bl1 = true;
                        if (serverLevel.m_45547_(new ClipContext(vec3, vec32, Block.COLLIDER, Fluid.ANY, mob)).m_6662_() == Type.MISS) {
                            if (vec31 == null) {
                                vec31 = vec33;
                            }

                            EntityHitResult entityHitResult = ProjectileUtil.m_37304_(
                                serverLevel,
                                mob,
                                vec3,
                                vec32,
                                mob.m_20191_().m_82369_(vec33).m_82400_(1.0),
                                entity -> entity != mob && entity.m_6084_() && entity.m_6087_() && !entity.m_5833_()
                            );
                            boolean bl2 = aABB.m_82390_(vec3);
                            boolean bl3 = entityHitResult != null && entityHitResult.m_82443_() == livingEntity;
                            boolean bl4 = bl2
                                && !serverLevel.m_6249_(
                                        mob,
                                        new AABB(vec3, vec3).m_82400_(0.001),
                                        entity -> entity != livingEntity
                                            && entity.m_6084_()
                                            && entity.m_6087_()
                                            && !entity.m_5833_()
                                            && entity.m_20191_().m_82390_(vec3)
                                    )
                                    .isEmpty();
                            if (!bl4 && (isAuthorizedHit(entityHitResult != null, true, bl3) || isAuthorizedOverlap(bl2, entityHitResult != null, bl4))) {
                                float f = SurvivorVirtualDamage.forHeld(mob.m_21205_()).hp();
                                boolean bl5 = f > 0.0F
                                    && livingEntity.m_6469_(bl ? serverLevel.m_269111_().m_269299_(mob, mob) : serverLevel.m_269111_().m_269333_(mob), f);
                                effects(serverLevel, mob, vec3, vec33, i);
                                Vec3 vec34 = bl3 ? entityHitResult.m_82450_() : vec32;
                                if (bl5) {
                                    serverLevel.m_8767_(ParticleTypes.f_123797_, vec34.f_82479_, vec34.f_82480_, vec34.f_82481_, 4, 0.1, 0.1, 0.1, 0.02);
                                }

                                return bl5 ? SurvivorVolley.Round.DAMAGED : SurvivorVolley.Round.PROTECTED;
                            }
                        }
                    }
                }

                if (vec31 == null) {
                    return bl1 ? SurvivorVolley.Round.WALL : SurvivorVolley.Round.OUT_OF_RANGE;
                } else if (i == 0) {
                    return SurvivorVolley.Round.ENTITY_BLOCKED;
                } else {
                    effects(serverLevel, mob, vec3, vec31, i);
                    return SurvivorVolley.Round.MASKED;
                }
            }
        } else {
            return SurvivorVolley.Round.INVALID;
        }
    }

    private static void effects(ServerLevel serverLevel, Mob mob, Vec3 vec3, Vec3 vec31, int i) {
        Vec3 vec32 = vec3.m_82549_(vec31.m_82541_().m_82490_(0.35));
        serverLevel.m_8767_(ParticleTypes.f_123747_, vec32.f_82479_, vec32.f_82480_, vec32.f_82481_, 1, 0.0, 0.0, 0.0, 0.0);
        serverLevel.m_8767_(ParticleTypes.f_123762_, vec32.f_82479_, vec32.f_82480_, vec32.f_82481_, 3, 0.04, 0.04, 0.04, 0.005);
        float f = 1.2F + 0.16F * (i % 3);
        serverLevel.m_6263_(null, mob.m_20185_(), mob.m_20188_(), mob.m_20189_(), SoundEvents.f_12217_.m_203334_(), SoundSource.HOSTILE, 0.95F, f);
    }

    static boolean inRange(double d) {
        return d > 1.0E-10 && d <= 900.0;
    }

    static boolean isAuthorizedOverlap(boolean bl, boolean bl1, boolean bl2) {
        return bl && !bl1 && !bl2;
    }

    static boolean isAuthorizedHit(boolean bl, boolean bl1, boolean bl2) {
        return bl && bl1 && bl2;
    }
}
