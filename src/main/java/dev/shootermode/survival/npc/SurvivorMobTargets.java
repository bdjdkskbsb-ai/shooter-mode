package dev.shootermode.survival.npc;

import dev.shootermode.game.GameManager;
import dev.shootermode.survival.SurvivalEvents;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class SurvivorMobTargets {
    private static final Set<Mob> INSTALLED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final double WAVE_SWITCH_DISTANCE = 9.0;
    private static final double AMBIENT_MAX_DISTANCE = 16.0;

    private SurvivorMobTargets() {
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (entityJoinLevelEvent.getLevel() instanceof ServerLevel serverLevel
            && serverLevel == serverLevel.m_7654_().m_129783_()
            && entityJoinLevelEvent.getEntity() instanceof Mob mob
            && supported(mob.m_6095_())
            && INSTALLED.add(mob)) {
            if (mob.m_6095_() == EntityType.f_20501_) {
                mob.f_21346_.m_25352_(1, new SurvivorMobTargets.Target(mob, true));
            }

            mob.f_21346_.m_25352_(6, new SurvivorMobTargets.Target(mob, false));
        }
    }

    private static boolean supported(EntityType<?> entityType) {
        return entityType == EntityType.f_20501_
            || entityType == EntityType.f_20458_
            || entityType == EntityType.f_20562_
            || entityType == EntityType.f_20530_
            || entityType == EntityType.f_20524_
            || entityType == EntityType.f_20481_
            || entityType == EntityType.f_20497_;
    }

    static boolean gates(boolean bl, boolean bl1, boolean bl2, boolean bl3) {
        return bl && !bl1 && !bl2 && bl3;
    }

    static boolean nearbyTarget(boolean bl, boolean bl1, double d, double e) {
        return !bl ? !bl1 && d <= 256.0 : d <= 81.0 && (!bl1 || d < e);
    }

    private static boolean active(Mob mob) {
        return mob.m_9236_() instanceof ServerLevel serverLevel
                && !GameManager.active()
                && serverLevel.m_46791_() != Difficulty.PEACEFUL
                && serverLevel == serverLevel.m_7654_().m_129783_()
            ? gates(SurvivalEvents.enabled(serverLevel.m_7654_()), false, false, true)
            : false;
    }

    private static boolean eligible(LivingEntity livingEntity) {
        return livingEntity instanceof SurvivorNpc && livingEntity.m_6084_() && !livingEntity.m_20159_() && !livingEntity.m_20147_();
    }

    private static final class Target extends NearestAttackableTargetGoal<SurvivorNpc> {
        private final boolean wave;

        Target(Mob mob, boolean bl) {
            super(mob, SurvivorNpc.class, 10, true, true, SurvivorMobTargets::eligible);
            this.wave = bl;
        }

        @Override
        public boolean m_8036_() {
            if (SurvivorMobTargets.active(this.f_26135_) && this.wave == SurvivalEvents.isWaveMob(this.f_26135_)) {
                LivingEntity livingEntity = this.f_26135_.m_5448_();
                boolean bl = livingEntity != null && livingEntity.m_6084_() && !(livingEntity instanceof SurvivorNpc);
                return !this.wave && bl
                    ? false
                    : super.m_8036_()
                        && SurvivorMobTargets.eligible(this.f_26050_)
                        && SurvivorMobTargets.nearbyTarget(
                            this.wave, bl, this.f_26135_.m_20280_(this.f_26050_), bl ? this.f_26135_.m_20280_(livingEntity) : Double.POSITIVE_INFINITY
                        );
            } else {
                return false;
            }
        }

        @Override
        public boolean m_8045_() {
            return SurvivorMobTargets.active(this.f_26135_)
                && this.wave == SurvivalEvents.isWaveMob(this.f_26135_)
                && SurvivorMobTargets.eligible(this.f_26135_.m_5448_())
                && super.m_8045_();
        }

        @Override
        public void m_8041_() {
            if (this.f_26135_.m_5448_() instanceof SurvivorNpc) {
                super.m_8041_();
            }

            this.f_26050_ = null;
        }
    }
}
