package dev.shootermode.survival;

import dev.shootermode.game.GameManager;
import dev.shootermode.survival.npc.ZombieInfection;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn;
import net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck;
import net.minecraftforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck;
import net.minecraftforge.event.level.LevelEvent.PotentialSpawns;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.Event.Result;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class ZombieSpawnPolicy {
    private static final String PENDING = "shootermode_survival_zombie_gear_pending";

    private ZombieSpawnPolicy() {
    }

    private static boolean managed(MobSpawnType mobSpawnType) {
        return switch (mobSpawnType) {
            case NATURAL, SPAWNER, STRUCTURE, MOB_SUMMONED, JOCKEY, EVENT, REINFORCEMENT, TRIGGERED, PATROL, CHUNK_GENERATION -> true;
            default -> false;
        };
    }

    private static boolean active(LevelAccessor levelAccessor) {
        return levelAccessor instanceof ServerLevel serverLevel
                && serverLevel.m_46472_().equals(Level.f_46428_)
                && serverLevel.m_7654_().m_18695_()
                && !GameManager.active()
            ? SurvivalEvents.enabled(serverLevel.m_7654_())
            : false;
    }

    private static boolean deny(EntityType<?> entityType, ServerLevelAccessor serverLevelAccessor, MobSpawnType mobSpawnType) {
        return entityType.m_20674_() == MobCategory.MONSTER
            && managed(mobSpawnType)
            && ZombieSpawnRules.deny(active(serverLevelAccessor), true, true, entityType == EntityType.f_20501_);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void potential(PotentialSpawns potentialSpawns) {
        if (potentialSpawns.getMobCategory() == MobCategory.MONSTER && active(potentialSpawns.getLevel())) {
            for (SpawnerData spawnerData : List.copyOf(potentialSpawns.getSpawnerDataList())) {
                if (spawnerData.f_48404_ != EntityType.f_20501_) {
                    potentialSpawns.removeSpawnerData(spawnerData);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placement(SpawnPlacementCheck spawnPlacementCheck) {
        if (deny(spawnPlacementCheck.getEntityType(), spawnPlacementCheck.getLevel(), spawnPlacementCheck.getSpawnType())) {
            spawnPlacementCheck.setResult(Result.DENY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void position(PositionCheck positionCheck) {
        Mob mob = positionCheck.getEntity();
        if (deny(mob.m_6095_(), positionCheck.getLevel(), positionCheck.getSpawnType())) {
            positionCheck.setResult(Result.DENY);
        } else if (positionCheck.getResult() != Result.DENY
            && mob.m_6095_() == EntityType.f_20501_
            && managed(positionCheck.getSpawnType())
            && active(positionCheck.getLevel())) {
            mob.getPersistentData().m_128379_("shootermode_survival_zombie_gear_pending", true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finalized(FinalizeSpawn finalizeSpawn) {
        Mob mob = finalizeSpawn.getEntity();
        if (deny(mob.m_6095_(), finalizeSpawn.getLevel(), finalizeSpawn.getSpawnType())) {
            finalizeSpawn.setSpawnCancelled(true);
        } else {
            if (!finalizeSpawn.isSpawnCancelled()
                && mob.m_6095_() == EntityType.f_20501_
                && managed(finalizeSpawn.getSpawnType())
                && active(finalizeSpawn.getLevel())) {
                mob.getPersistentData().m_128379_("shootermode_survival_zombie_gear_pending", true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void equipOnInitialJoin(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (!entityJoinLevelEvent.loadedFromDisk()
            && entityJoinLevelEvent.getLevel() instanceof ServerLevel serverLevel
            && entityJoinLevelEvent.getEntity() instanceof Zombie zombie
            && zombie.m_6095_() == EntityType.f_20501_
            && !ZombieInfection.isInfectedSurvivor(zombie)
            && zombie.getPersistentData().m_128471_("shootermode_survival_zombie_gear_pending")) {
            zombie.getPersistentData().m_128473_("shootermode_survival_zombie_gear_pending");
            if (active(serverLevel)) {
                ZombieClassGear.apply(serverLevel, zombie);
            }
        }
    }
}
