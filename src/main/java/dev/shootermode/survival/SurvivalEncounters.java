package dev.shootermode.survival;

import dev.shootermode.survival.npc.SurvivorNpc;
import dev.shootermode.survival.npc.SurvivorNpcTypes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;

final class SurvivalEncounters extends SavedData {
    private static final int LIMIT = 8192;
    private static final int LOCAL_LIMIT = 4;
    private long playerCursor;
    private final Map<UUID, Long> nextAmbient = new HashMap<>();
    private final List<BlockPos> used = new ArrayList<>();

    private static SurvivalEncounters data(ServerLevel serverLevel) {
        return serverLevel.m_8895_().m_164861_(SurvivalEncounters::load, SurvivalEncounters::new, "shootermode_survival_encounters");
    }

    private static SurvivalEncounters load(CompoundTag compoundTag) {
        SurvivalEncounters survivalEncounters = new SurvivalEncounters();
        HashSet hashSet = new HashSet();

        for (long l : compoundTag.m_128467_("places")) {
            if (survivalEncounters.used.size() == 8192) {
                break;
            }

            BlockPos blockPos = BlockPos.m_122022_(l);
            if (hashSet.add(blockPos)) {
                survivalEncounters.used.add(blockPos);
            }
        }

        return survivalEncounters;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        compoundTag.m_128388_("places", this.used.stream().mapToLong(BlockPos::m_121878_).toArray());
        return compoundTag;
    }

    static int count(ServerLevel serverLevel) {
        return data(serverLevel).used.size();
    }

    static void tryAmbient(ServerLevel serverLevel, TerrainSurvey terrainSurvey, List<ServerPlayer> list) {
        if (!list.isEmpty()) {
            SurvivalEncounters survivalEncounters = data(serverLevel);
            if (survivalEncounters.used.size() < 8192) {
                long l = serverLevel.m_46467_();
                survivalEncounters.nextAmbient.entrySet().removeIf(entry -> entry.getValue() <= l);
                ServerPlayer serverPlayer = null;

                for (int i = 0; i < list.size(); i++) {
                    ServerPlayer serverPlayer1 = (ServerPlayer)list.get(Math.floorMod(survivalEncounters.playerCursor++, list.size()));
                    if (!survivalEncounters.nextAmbient.containsKey(serverPlayer1.m_20148_())) {
                        serverPlayer = serverPlayer1;
                        break;
                    }
                }

                if (serverPlayer != null) {
                    UUID uUID = serverPlayer.m_20148_();
                    var list1 = terrainSurvey.encounterSpots(
                        serverLevel,
                        serverPlayer,
                        blockPos -> survivalEncounters.unused(blockPos)
                            && list.stream().allMatch(serverPlayer2 -> blockPos.m_203193_(serverPlayer2.m_20182_()) >= 961.0)
                    );
                    FactionRoll.Kind kind = FactionRoll.pick(serverLevel.f_46441_.m_188503_(100), serverLevel.m_46791_() == Difficulty.PEACEFUL);
                    SurvivorNpcTypes.Faction faction = SurvivorNpcTypes.Faction.valueOf(kind.name());
                    SurvivorNpcTypes.tryPlaceEncounter(serverLevel, list1, list, faction, SurvivalEquipment.capsOutfit(serverLevel.f_46441_::m_188503_), null)
                        .ifPresent(survivorNpc -> {
                            survivalEncounters.mark(survivorNpc.m_20183_());
                            addCompanions(serverLevel, terrainSurvey, list, survivorNpc, kind);
                            survivalEncounters.nextAmbient.put(uUID, l + 240L);
                        });
                }
            }
        }
    }

    private static void addCompanions(
        ServerLevel serverLevel, TerrainSurvey terrainSurvey, List<ServerPlayer> list, SurvivorNpc survivorNpc, FactionRoll.Kind kind
    ) {
        boolean bl = serverLevel.m_46791_() == Difficulty.PEACEFUL;
        var list1 = FactionRoll.companions(
            kind, bl, serverLevel.f_46441_.m_188503_(100), serverLevel.f_46441_.m_188503_(100), serverLevel.f_46441_.m_188503_(100)
        );
        if (!list1.isEmpty()) {
            Iterator iterator = terrainSurvey.companionSpots(serverLevel, survivorNpc.m_20183_()).iterator();
            ArrayList<SurvivorNpc> arrayList = new ArrayList<>(3);
            arrayList.add(survivorNpc);

            for (FactionRoll.Kind kind1 : list1) {
                SurvivorNpcTypes.Faction faction = SurvivorNpcTypes.Faction.valueOf(kind1.name());

                while (iterator.hasNext()) {
                    BlockPos blockPos = (BlockPos)iterator.next();
                    if (!list.stream().anyMatch(serverPlayer -> blockPos.m_203193_(serverPlayer.m_20182_()) < 576.0)) {
                        var optional = SurvivorNpcTypes.spawnForFaction(
                            serverLevel, blockPos, faction, SurvivalEquipment.capsOutfit(serverLevel.f_46441_::m_188503_), null
                        );
                        if (!optional.isEmpty()) {
                            arrayList.add((SurvivorNpc)optional.get());
                            break;
                        }
                    }
                }
            }

            arrayList.stream()
                .filter(survivorNpc1 -> survivorNpc1.faction() != SurvivorNpcTypes.Faction.MERCENARY)
                .min(Comparator.comparing(Entity::m_20148_))
                .ifPresent(survivorNpc1 -> arrayList.forEach(survivorNpc3 -> {
                    if (survivorNpc3 != survivorNpc1) {
                        survivorNpc3.tryJoinParty(survivorNpc1);
                    }
                }));
        }
    }

    static void atNewVehicle(ServerLevel serverLevel, TerrainSurvey terrainSurvey, List<ServerPlayer> list, BlockPos blockPos, UUID uUID) {
        if (!list.isEmpty() && serverLevel.f_46441_.m_188503_(4) == 0) {
            SurvivalEncounters survivalEncounters = data(serverLevel);
            Entity entity = serverLevel.m_8791_(uUID);
            if (survivalEncounters.used.size() < 8192 && survivalEncounters.unused(blockPos) && entity != null && entity.m_20197_().isEmpty()) {
                var list1 = terrainSurvey.outdoorMobSpots(serverLevel, blockPos, 11, 24)
                    .stream()
                    .filter(blockPos2 -> blockPos2.m_123331_(blockPos) >= 16.0 && survivalEncounters.unused(blockPos2))
                    .toList();
                SurvivorNpcTypes.tryPlaceEncounter(serverLevel, list1, list, false, SurvivalEquipment.capsOutfit(serverLevel.f_46441_::m_188503_), false)
                    .ifPresent(survivorNpc -> {
                        survivalEncounters.mark(survivorNpc.m_20183_());
                        if (SurvivorNpcTypes.markEncounterVehicle(entity)) {
                            survivorNpc.requestBoard(entity);
                        }
                    });
            }
        }
    }

    private boolean unused(BlockPos blockPos) {
        return unusedAt(blockPos, this.used);
    }

    static boolean unusedAt(BlockPos blockPos, List<BlockPos> list) {
        int i = 0;
        Iterator iterator = list.iterator();

        while (true) {
            if (!iterator.hasNext()) {
                return true;
            }

            BlockPos blockPos1 = (BlockPos)iterator.next();
            long l = (long)blockPos.m_123341_() - blockPos1.m_123341_();
            long m = (long)blockPos.m_123343_() - blockPos1.m_123343_();
            long n = l * l + m * m;
            if (n <= 3136L) {
                break;
            }

            if (n <= 25600L) {
                if (++i >= 4) {
                    break;
                }
            }
        }

        return false;
    }

    private void mark(BlockPos blockPos) {
        this.used.add(blockPos.m_7949_());
        this.m_77762_();
    }
}
