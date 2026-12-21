package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent.ImpactResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class SurvivorArrowEvents {
    static final String SURVIVOR_ARROW = "shootermode_survivor_arrow";
    static final String AUTHORIZED_TARGET = "shootermode_neutral_arrow_target";

    private SurvivorArrowEvents() {
    }

    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent projectileImpactEvent) {
        Projectile projectile = projectileImpactEvent.getProjectile();
        if (!projectile.m_9236_().f_46443_ && projectileImpactEvent.getRayTraceResult() instanceof EntityHitResult entityHitResult) {
            CompoundTag compoundTag = projectile.getPersistentData();
            if (compoundTag.m_128471_("shootermode_survivor_arrow")) {
                if (!(projectile.m_9236_() instanceof ServerLevel serverLevel && SurvivalEvents.activeIn(serverLevel))) {
                    projectileImpactEvent.setImpactResult(ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
                } else if (compoundTag.m_128403_("shootermode_neutral_arrow_target")) {
                    if (!compoundTag.m_128342_("shootermode_neutral_arrow_target").equals(entityHitResult.m_82443_().m_20148_())
                        || !(
                            projectile.m_19749_() instanceof SurvivorNpc survivorNpc
                                && entityHitResult.m_82443_() instanceof LivingEntity livingEntity
                                && survivorNpc.mayAttackTarget(livingEntity)
                        )) {
                        projectileImpactEvent.setImpactResult(ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
                    }
                }
            }
        }
    }
}
