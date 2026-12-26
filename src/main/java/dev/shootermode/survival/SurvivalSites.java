package dev.shootermode.survival;

import dev.shootermode.survival.device.RadioBroadcasts;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

public final class SurvivalSites extends SavedData {
    private static final String FILE = "shootermode_survival_sites";
    static final int MAX_SITES = 8192;
    static final int CACHE_SPACING = 192;
    static final int CACHE_WINDOW_MIN = 12000;
    static final int CACHE_WINDOW_MAX = 24000;
    static final int CACHE_CHANCE_DENOMINATOR = 3;
    private static final int REGION_SIZE = 192;
    static final int VEHICLE_SPACING = 256;
    private static final int MAX_REGION_ROLLS = 8192;
    private static final int RETRY_TICKS = 120;
    private static final int AFTER_SUCCESS_TICKS = 1200;
    private static final long AREA_REUSE_AGE = 72000L;
    private static final int REUSE_INSPECT_LIMIT = 8;
    private SurvivalSites.VehicleDiagnostic lastVehicle = new SurvivalSites.VehicleDiagnostic("ожидает первого поиска", 0, 0, 0, 0, 0, 0, 0);
    private final List<SurvivalSites.Site> seeded = new ArrayList<>();
    private final List<BlockPos> radioClusterAnchors = new ArrayList<>();
    private final Map<BlockPos, Long> reuseAfter = new LinkedHashMap<>();
    private int vehicleCount;
    private long nextVehicleSuccessAllowed;
    private long nextNaturalCacheAllowed;
    private long playerCursor;
    private long vehiclePlayerCursor;
    private final RegionRetry vehicleRetry = new RegionRetry();
    private final Map<Long, ResourceLocation> vehicleRolls = new LinkedHashMap<>();

    public static SurvivalSites.VehicleDiagnostic vehicleDiagnostic(ServerLevel serverLevel) {
        return data(serverLevel).lastVehicle;
    }

    public static SurvivalSites.Totals totals(ServerLevel serverLevel) {
        SurvivalSites survivalSites = data(serverLevel);
        return new SurvivalSites.Totals(survivalSites.seeded.size() - survivalSites.vehicleCount, survivalSites.vehicleCount);
    }

    private static SurvivalSites data(ServerLevel serverLevel) {
        return serverLevel.m_8895_().m_164861_(SurvivalSites::load, SurvivalSites::new, "shootermode_survival_sites");
    }

    private static SurvivalSites load(CompoundTag compoundTag) {
        SurvivalSites survivalSites = new SurvivalSites();
        ListTag listTag = compoundTag.m_128437_("sites", 10);
        HashSet hashSet = new HashSet();

        for (int i = 0; i < Math.min(8192, listTag.size()); i++) {
            CompoundTag compoundTag1 = listTag.m_128728_(i);
            if (compoundTag1.m_128425_("site", 4) && (compoundTag1.m_128425_("stock", 4) || compoundTag1.m_128403_("vehicle"))) {
                try {
                    SurvivalSites.Site site = new SurvivalSites.Site(
                        TerrainSurvey.Kind.valueOf(compoundTag1.m_128461_("kind")),
                        BlockPos.m_122022_(compoundTag1.m_128454_("site")),
                        compoundTag1.m_128425_("stock", 4) ? BlockPos.m_122022_(compoundTag1.m_128454_("stock")) : null,
                        compoundTag1.m_128403_("vehicle") ? compoundTag1.m_128342_("vehicle") : null
                    );
                    if (hashSet.add(site.anchor)) {
                        survivalSites.add(site, false);
                    }
                } catch (IllegalArgumentException illegalArgumentException) {
                }
            }
        }

        for (long l : compoundTag.m_128467_("radio_cluster_anchors")) {
            if (survivalSites.radioClusterAnchors.size() >= 512) {
                break;
            }

            BlockPos blockPos = BlockPos.m_122022_(l);
            if (RadioCacheCluster.anchorClear(blockPos, survivalSites.radioClusterAnchors)) {
                survivalSites.radioClusterAnchors.add(blockPos);
            }
        }

        ListTag listTag1 = compoundTag.m_128437_("housing_reuse", 10);

        for (int j = 0; j < Math.min(8192, listTag1.size()); j++) {
            CompoundTag compoundTag2 = listTag1.m_128728_(j);
            if (compoundTag2.m_128425_("stock", 4) && compoundTag2.m_128425_("at", 4)) {
                BlockPos blockPos1 = BlockPos.m_122022_(compoundTag2.m_128454_("stock"));
                if (hashSet.contains(blockPos1) && compoundTag2.m_128454_("at") >= 0L) {
                    survivalSites.reuseAfter.putIfAbsent(blockPos1, compoundTag2.m_128454_("at"));
                }
            }
        }

        survivalSites.nextVehicleSuccessAllowed = Math.max(0L, compoundTag.m_128454_("next_vehicle_success"));
        survivalSites.nextNaturalCacheAllowed = Math.max(0L, compoundTag.m_128454_("next_rare_cache_roll"));
        ListTag listTag2 = compoundTag.m_128437_("vehicle_regions", 10);

        for (int k = 0; k < Math.min(8192, listTag2.size()); k++) {
            CompoundTag compoundTag3 = listTag2.m_128728_(k);
            if (compoundTag3.m_128425_("region", 4)) {
                ResourceLocation resourceLocation = ResourceLocation.m_135820_(compoundTag3.m_128461_("type"));
                if (VehicleProfiles.profile(resourceLocation) != null) {
                    survivalSites.vehicleRolls.putIfAbsent(compoundTag3.m_128454_("region"), resourceLocation);
                }
            }
        }

        return survivalSites;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        ListTag listTag = new ListTag();

        for (SurvivalSites.Site site : this.seeded) {
            CompoundTag compoundTag1 = new CompoundTag();
            compoundTag1.m_128359_("kind", site.kind.name());
            compoundTag1.m_128356_("site", site.anchor.m_121878_());
            if (site.supplies != null) {
                compoundTag1.m_128356_("stock", site.supplies.m_121878_());
            }

            if (site.hasVehicle()) {
                compoundTag1.m_128362_("vehicle", site.vehicle);
            }

            listTag.add(compoundTag1);
        }

        compoundTag.m_128365_("sites", listTag);
        ListTag listTag1 = new ListTag();
        this.reuseAfter.forEach((blockPos, long_) -> {
            CompoundTag compoundTag2 = new CompoundTag();
            compoundTag2.m_128356_("stock", blockPos.m_121878_());
            compoundTag2.m_128356_("at", long_);
            listTag1.add(compoundTag2);
        });
        compoundTag.m_128365_("housing_reuse", listTag1);
        compoundTag.m_128388_("radio_cluster_anchors", this.radioClusterAnchors.stream().mapToLong(BlockPos::m_121878_).toArray());
        ListTag listTag2 = new ListTag();
        this.vehicleRolls.forEach((long_, resourceLocation) -> {
            CompoundTag compoundTag2 = new CompoundTag();
            compoundTag2.m_128356_("region", long_);
            compoundTag2.m_128359_("type", resourceLocation.toString());
            listTag2.add(compoundTag2);
        });
        compoundTag.m_128365_("vehicle_regions", listTag2);
        compoundTag.m_128356_("next_vehicle_success", this.nextVehicleSuccessAllowed);
        compoundTag.m_128356_("next_rare_cache_roll", this.nextNaturalCacheAllowed);
        return compoundTag;
    }

    public static List<SurvivalSites.Site> lookup(ServerLevel serverLevel, BlockPos blockPos, int i) {
        int j = Math.max(0, Math.min(256, i));
        return data(serverLevel).seeded.stream().filter(site -> distance(site.anchor, blockPos) <= (long)j * j).toList();
    }

    public static void tick(ServerLevel serverLevel, TerrainSurvey terrainSurvey, List<ServerPlayer> list) {
        long l = serverLevel.m_46467_();
        if (!list.isEmpty() && l % 40L == 0L) {
            SurvivalSites survivalSites = data(serverLevel);
            if (l % 200L == 0L) {
                survivalSites.retrofitSpare(serverLevel, list);
            }

            if (survivalSites.seeded.size() < 8192) {
                SurvivalEventStatus.cacheSample(serverLevel, l, survivalSites.nextNaturalCacheAllowed);
                if (l >= survivalSites.nextVehicleSuccessAllowed) {
                    ServerPlayer serverPlayer = (ServerPlayer)list.get(Math.floorMod(survivalSites.vehiclePlayerCursor++, list.size()));
                    if (survivalSites.vehicle(serverLevel, terrainSurvey, list, serverPlayer)) {
                        return;
                    }
                }

                if (l % 200L == 0L && naturalCacheReady(l, survivalSites.nextNaturalCacheAllowed)) {
                    boolean bl = survivalSites.nextNaturalCacheAllowed == 0L;
                    survivalSites.nextNaturalCacheAllowed = l + naturalCacheDelay(serverLevel.f_46441_.m_188503_(12001));
                    survivalSites.m_77762_();
                    if (!bl && naturalCacheWins(serverLevel.f_46441_.m_188503_(3))) {
                        BlockPos blockPos = ((ServerPlayer)list.get(Math.floorMod(survivalSites.playerCursor++, list.size()))).m_20183_();
                        survivalSites.cache(serverLevel, terrainSurvey, list, blockPos);
                        SurvivalEventStatus.cacheRoll(serverLevel, l, survivalSites.nextNaturalCacheAllowed, SurvivalEventStatus.CacheRoll.ATTEMPTED);
                    } else {
                        SurvivalEventStatus.cacheRoll(serverLevel, l, survivalSites.nextNaturalCacheAllowed,
                            bl ? SurvivalEventStatus.CacheRoll.INITIAL_DELAY : SurvivalEventStatus.CacheRoll.MISSED);
                    }
                }
            } else {
                SurvivalEventStatus.cacheBlocked(serverLevel, l);
            }
        }
    }

    private void retrofitSpare(ServerLevel serverLevel, List<ServerPlayer> list) {
        int i = 0;

        for (int j = 0; j < this.seeded.size(); j++) {
            SurvivalSites.Site site = this.seeded.get(j);
            if (site.hasVehicle()
                && site.supplies == null
                && !list.stream()
                    .noneMatch(
                        serverPlayer -> serverPlayer.m_20275_(site.anchor.m_123341_() + 0.5, site.anchor.m_123342_(), site.anchor.m_123343_() + 0.5) <= 4096.0
                    )) {
                Entity entity = serverLevel.m_8791_(site.vehicle);
                if (entity != null
                    && entity.m_6084_()
                    && !entity.m_20160_()
                    && !(site.anchor.m_203193_(entity.m_20182_()) > 144.0)
                    && (entity.m_20184_().equals(Vec3.f_82478_) || !(entity.m_20184_().m_165925_() > 4.0E-4))
                    && !VehicleSpareBattery.alreadyProvisioned(entity)
                    && VehicleSpareBattery.recognized(entity)) {
                    if (++i > 2) {
                        break;
                    }

                    ItemStack itemStack = SurvivalEquipment.optionalBattery(BuiltInRegistries.f_256780_.m_7981_(entity.m_6095_()));
                    if (!itemStack.m_41619_() && !VehicleSpareBattery.cargo(entity, itemStack)) {
                        Optional optional = SurvivalPlacement.retrofitBatteryCrate(serverLevel, entity, itemStack);
                        if (optional.isPresent()) {
                            this.seeded.set(j, new SurvivalSites.Site(site.kind, site.anchor, (BlockPos)optional.get(), site.vehicle));
                            this.m_77762_();
                        }
                    }
                }
            }
        }
    }

    private boolean vehicle(ServerLevel serverLevel, TerrainSurvey terrainSurvey, List<ServerPlayer> list, ServerPlayer serverPlayer) {
        long l = serverLevel.m_46467_();
        if (l < this.nextVehicleSuccessAllowed) {
            return false;
        } else {
            HashSet hashSet = new HashSet();
            ArrayList arrayList = new ArrayList();
            BlockPos blockPos = serverPlayer.m_20183_();
            short s = 374;

            for (SurvivalSites.Site site : this.seeded) {
                if (site.hasVehicle()) {
                    hashSet.add(vehicleRegion(site.anchor));
                }

                if (distance(site.anchor, blockPos) < (long)s * s || site.supplies != null && distance(site.supplies, blockPos) < (long)s * s) {
                    arrayList.add(site);
                }
            }

            Predicate<BlockPos> predicate = blockPos1 -> !hashSet.contains(vehicleRegion(blockPos1))
                && this.vehicleRetry.ready(vehicleRegion(blockPos1), l)
                && serverLevel.m_143319_(ChunkPos.m_151388_(blockPos1))
                && this.vehicleAllowed(blockPos1, list, arrayList);
            var list4 = terrainSurvey.opportunisticPads(serverLevel, serverPlayer, predicate);
            var list1 = terrainSurvey.fallbackPads(serverLevel, serverPlayer, predicate);
            LinkedHashSet linkedHashSet = new LinkedHashSet();

            for (SurvivalPlacement.Pad pad : list1) {
                linkedHashSet.add(vehicleRegion(pad.groundAir()));
            }

            for (TerrainSurvey.Candidate candidate : list4) {
                linkedHashSet.add(vehicleRegion(candidate.point()));
            }

            if (linkedHashSet.isEmpty()) {
                this.lastVehicle = new SurvivalSites.VehicleDiagnostic("нет свободной загруженной площадки впереди или поблизости", 0, 0, 0, 0, 0, 0, 0);
                return false;
            } else {
                long m = (Long)linkedHashSet.iterator().next();
                if (!this.vehicleRetry.begin(m, l, 120L)) {
                    return false;
                } else {
                    ResourceLocation resourceLocation = this.vehicleRolls.get(m);
                    if (resourceLocation == null && this.vehicleRolls.size() < 8192) {
                        resourceLocation = VehicleProfiles.pick(BuiltInRegistries.f_256780_::m_7804_, serverLevel.f_46441_::m_188503_);
                        if (resourceLocation != null) {
                            this.vehicleRolls.put(m, resourceLocation);
                            this.m_77762_();
                        }
                    }

                    resourceLocation = VehicleProfiles.resolve(resourceLocation, BuiltInRegistries.f_256780_::m_7804_);
                    if (resourceLocation == null) {
                        this.lastVehicle = new SurvivalSites.VehicleDiagnostic(
                            "нет выбранного установленного транспорта или достигнут предел поиска районов", 0, 0, 0, 0, 0, 1, 0
                        );
                        return false;
                    } else {
                        var list2 = list4.stream()
                            .filter(candidate1 -> vehicleRegion(candidate1.point()) == m)
                            .map(candidate1 -> new SurvivalPlacement.Pad(candidate1.point(), candidate1.exit()))
                            .toList();
                        SurvivalPlacement.Audit audit = new SurvivalPlacement.Audit();
                        var optional = SurvivalPlacement.tryPlaceAutomatic(serverLevel, resourceLocation, list2, audit);
                        int i = 0;
                        if (optional.isEmpty()) {
                            var list3 = list1.stream().filter(pad1 -> vehicleRegion(pad1.groundAir()) == m).toList();
                            i = list3.size();
                            if (!list3.isEmpty()) {
                                optional = SurvivalPlacement.tryPlaceAutomatic(serverLevel, resourceLocation, list3, audit);
                            }
                        }

                        String string = optional.isPresent()
                            ? (
                                ((SurvivalPlacement.Placed)optional.get()).crate().isPresent()
                                    ? "машина и припасы размещены"
                                    : "машина и батарея в грузовом отсеке размещены"
                            )
                            : (list2.isEmpty() && i == 0 ? "нет подходящих загруженных точек" : "подходящая машина не размещена");
                        if (optional.isEmpty() && audit.noSpare > 0) {
                            string = string + ": не удалось разместить запасную батарею";
                        }

                        this.lastVehicle = new SurvivalSites.VehicleDiagnostic(
                            string + " (" + resourceLocation + ")",
                            list2.size(),
                            i,
                            audit.attempted,
                            audit.unloaded,
                            audit.footprint,
                            audit.unavailable,
                            audit.rejected
                        );
                        if (optional.isEmpty()) {
                            return false;
                        } else {
                            SurvivalPlacement.Placed placed = (SurvivalPlacement.Placed)optional.get();
                            TerrainSurvey.Kind kind = list4.stream()
                                .filter(candidate1 -> candidate1.point().equals(placed.position()))
                                .findFirst()
                                .map(TerrainSurvey.Candidate::kind)
                                .orElse(TerrainSurvey.Kind.POI);
                            this.add(new SurvivalSites.Site(kind, placed.position(), placed.crate().orElse(null), placed.vehicle()), true);
                            this.nextVehicleSuccessAllowed = l + 1200L;
                            SurvivalEncounters.atNewVehicle(serverLevel, terrainSurvey, list, placed.position(), placed.vehicle());
                            return true;
                        }
                    }
                }
            }
        }
    }

    static long vehicleRegion(BlockPos blockPos) {
        return (long)Math.floorDiv(blockPos.m_123341_(), 192) << 32 | Integer.toUnsignedLong(Math.floorDiv(blockPos.m_123343_(), 192));
    }

    private boolean vehicleAllowed(BlockPos blockPos, List<ServerPlayer> list, List<SurvivalSites.Site> list1) {
        byte b = 28;
        if (list.stream().anyMatch(serverPlayer -> distance(blockPos, serverPlayer.m_20183_()) < (long)b * b)) {
            return false;
        } else {
            for (SurvivalSites.Site site : list1) {
                long l = distance(blockPos, site.anchor);
                if ((site.hasVehicle() ? !vehicleSpacingClear(blockPos, site.anchor) : l < 225L)
                    || site.supplies != null && distance(blockPos, site.supplies) < 225L) {
                    return false;
                }
            }

            return true;
        }
    }

    private List<SurvivalSites.Satellite> housingCandidates(ServerLevel serverLevel, TerrainSurvey terrainSurvey, BlockPos blockPos, int i, int j) {
        LinkedHashMap<BlockPos, TerrainSurvey.Kind> linkedHashMap = new LinkedHashMap<>();

        for (TerrainSurvey.Candidate candidate : terrainSurvey.candidates(serverLevel, blockPos, j, 18, false)) {
            linkedHashMap.putIfAbsent(candidate.point(), candidate.kind());
        }

        for (BlockPos blockPos1 : HousingCacheSpots.near(serverLevel, blockPos, i, 76, 20)) {
            linkedHashMap.putIfAbsent(blockPos1, TerrainSurvey.Kind.POI);
        }

        return linkedHashMap.entrySet()
            .stream()
            .map(
                entry -> new SurvivalSites.Satellite(
                    (BlockPos)entry.getKey(), (TerrainSurvey.Kind)entry.getValue(), HousingCacheSpots.kind(serverLevel, (BlockPos)entry.getKey())
                )
            )
            .filter(satellite -> satellite.housing != HousingCacheSpots.Kind.UNSAFE)
            .sorted(Comparator.comparingInt(satellite -> {
                return switch (satellite.housing) {
                    case HOME, APARTMENT -> 0;
                    case SHELTER -> 1;
                    case FOLIAGE -> 2;
                    case UNSAFE -> 3;
                };
            }))
            .toList();
    }

    private boolean cache(ServerLevel serverLevel, TerrainSurvey terrainSurvey, List<ServerPlayer> list, BlockPos blockPos) {
        ServerPlayer serverPlayer = list.stream().min(Comparator.comparingDouble(serverPlayer1 -> blockPos.m_203193_(serverPlayer1.m_20182_()))).orElseThrow();
        var list1 = this.reusableAreas(serverLevel, blockPos);

        for (SurvivalSites.Satellite satellite : this.housingCandidates(serverLevel, terrainSurvey, blockPos, 14, 96)) {
            BlockPos blockPos1 = satellite.point;
            int i = satellite.outdoor() ? 24 : 14;
            if (this.allowed(blockPos1, list, i, satellite.housing, null, List.of())
                && (!satellite.outdoor() || this.foliageSpacing(blockPos1, List.of()))
                && placePrimary(serverLevel, satellite, serverPlayer)) {
                this.add(new SurvivalSites.Site(satellite.kind, blockPos1, blockPos1, null), true);
                this.tryRadioCluster(serverLevel, terrainSurvey, list, serverPlayer, blockPos1);
                return true;
            }

            if (!satellite.outdoor()) {
                for (BlockPos blockPos2 : list1) {
                    long l = distance(blockPos2, blockPos1);
                    if (l >= 100L
                        && l <= 1024L
                        && this.allowed(blockPos1, list, 40, satellite.housing, blockPos2, List.of())
                        && placePrimary(serverLevel, satellite, serverPlayer)) {
                        this.reuseAfter.put(blockPos2, Long.MAX_VALUE);
                        this.add(new SurvivalSites.Site(satellite.kind, blockPos1, blockPos1, null), true);
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static boolean placePrimary(ServerLevel serverLevel, SurvivalSites.Satellite satellite, ServerPlayer serverPlayer) {
        return satellite.outdoor()
            ? FieldCache.placeSurveyedOutdoor(serverLevel, satellite.point, serverPlayer)
            : FieldCache.placeSurveyed(serverLevel, satellite.point, serverPlayer);
    }

    private List<BlockPos> reusableAreas(ServerLevel serverLevel, BlockPos blockPos) {
        long l = serverLevel.m_46467_();
        int i = 0;
        ArrayList arrayList = new ArrayList();

        for (SurvivalSites.Site site : this.seeded) {
            BlockPos blockPos1 = site.supplies;
            if (!site.hasVehicle()
                && blockPos1 != null
                && blockPos1.equals(site.anchor)
                && distance(blockPos1, blockPos) <= 7225L
                && Math.abs((long)blockPos1.m_123342_() - blockPos.m_123342_()) <= 22L
                && this.reuseAfter.getOrDefault(blockPos1, 0L) != Long.MAX_VALUE) {
                if (i++ >= 8) {
                    break;
                }

                if (RadioBroadcasts.depletedBarrel(serverLevel, blockPos1)) {
                    Long long1 = this.reuseAfter.get(blockPos1);
                    if (long1 == null) {
                        this.reuseAfter.put(blockPos1, l + 72000L);
                        this.m_77762_();
                    } else if (l >= long1) {
                        arrayList.add(blockPos1);
                    }
                }
            }
        }

        return arrayList;
    }

    private void tryRadioCluster(ServerLevel serverLevel, TerrainSurvey terrainSurvey, List<ServerPlayer> list, ServerPlayer serverPlayer, BlockPos blockPos) {
        BlockPos blockPos1 = serverPlayer.m_20183_();
        if (this.seeded.size() < 8192
            && this.radioClusterAnchors.size() < 512
            && RadioCacheCluster.anchorClear(blockPos1, this.radioClusterAnchors)
            && RadioBroadcasts.canGroup(serverLevel, serverPlayer, blockPos)
            && RadioBroadcasts.inGroupRange(serverPlayer, blockPos)) {
            this.radioClusterAnchors.add(blockPos1.m_7949_());
            this.m_77762_();
            int i = RadioCacheCluster.wanted(serverLevel.f_46441_.m_188503_(100));
            if (i != 1) {
                ArrayList arrayList = new ArrayList();
                arrayList.add(blockPos);
                var arrayList1 = new ArrayList<>(this.housingCandidates(serverLevel, terrainSurvey, blockPos1, 18, 90));

                for (int j = 0; j < 5 && arrayList.size() < i && this.seeded.size() < 8192; j++) {
                    arrayList1.removeIf(satellite2 -> !this.satelliteAllowed(satellite2, list, serverPlayer, arrayList));
                    if (arrayList1.isEmpty()) {
                        break;
                    }

                    SurvivalSites.Satellite satellite = (SurvivalSites.Satellite)arrayList1.get(0);
                    if (i == 3 && arrayList.size() == 1) {
                        for (SurvivalSites.Satellite satellite1 : arrayList1) {
                            if (arrayList1.stream()
                                .anyMatch(satellite3 -> satellite3 != satellite1 && RadioCacheCluster.separate(satellite1.point, satellite3.point))) {
                                satellite = satellite1;
                                break;
                            }
                        }
                    }

                    arrayList1.remove(satellite);
                    BlockPos blockPos2 = satellite.point;
                    if (FieldCache.placeSatellite(serverLevel, blockPos2, serverPlayer, satellite.outdoor())
                        && serverLevel.m_7702_(blockPos2) instanceof BarrelBlockEntity barrelBlockEntity) {
                        if (!RadioBroadcasts.registerSatellite(serverLevel, blockPos2, serverPlayer, List.copyOf(arrayList), satellite.outdoor())) {
                            if (serverLevel.m_7726_().m_7131_(blockPos2.m_123341_() >> 4, blockPos2.m_123343_() >> 4) != null
                                && serverLevel.m_7702_(blockPos2) == barrelBlockEntity) {
                                barrelBlockEntity.m_6211_();
                                barrelBlockEntity.m_6596_();
                                serverLevel.m_7471_(blockPos2, false);
                            }
                        } else {
                            this.add(new SurvivalSites.Site(satellite.kind, blockPos2, blockPos2, null), true);
                            arrayList.add(blockPos2);
                        }
                    }
                }
            }
        }
    }

    private boolean satelliteAllowed(SurvivalSites.Satellite satellite, List<ServerPlayer> list, ServerPlayer serverPlayer, List<BlockPos> list1) {
        BlockPos blockPos = satellite.point;
        return RadioBroadcasts.inGroupRange(serverPlayer, blockPos)
                && this.allowed(blockPos, list, satellite.outdoor() ? 24 : 14, satellite.housing, null, list1)
                && !list1.stream().anyMatch(blockPos2 -> !RadioCacheCluster.separate(blockPos, blockPos2))
            ? !satellite.outdoor() || this.foliageSpacing(blockPos, list1)
            : false;
    }

    private boolean foliageSpacing(BlockPos blockPos, List<BlockPos> list) {
        for (SurvivalSites.Site site : this.seeded) {
            if (site.supplies != null && !list.contains(site.supplies) && !OutdoorCacheSpots.sparse(blockPos, site.supplies)) {
                return false;
            }
        }

        return true;
    }

    private boolean allowed(BlockPos blockPos, List<ServerPlayer> list, int i, HousingCacheSpots.Kind kind, BlockPos blockPos1, List<BlockPos> list1) {
        if (!list.stream().allMatch(serverPlayer -> distance(blockPos, serverPlayer.m_20183_()) >= (long)i * i)) {
            return false;
        } else {
            int j = 0;

            for (SurvivalSites.Site site : this.seeded) {
                if (!site.anchor.equals(blockPos1) || site.hasVehicle()) {
                    HousingCacheSpots.Kind kind1 = site.hasVehicle() ? HousingCacheSpots.Kind.SHELTER : kind;
                    if (HousingCacheSpots.spaced(blockPos, site.anchor, kind1)
                        && (site.supplies == null || HousingCacheSpots.spaced(blockPos, site.supplies, kind1))) {
                        if (site.hasVehicle()) {
                            continue;
                        }

                        if (naturalCacheSeparated(blockPos, site.anchor, list1)
                            && (site.supplies == null || naturalCacheSeparated(blockPos, site.supplies, list1))) {
                            if (HousingCacheSpots.sameStack(blockPos, site.anchor)) {
                                if (++j >= 2) {
                                    return false;
                                }
                            }
                            continue;
                        }

                        return false;
                    }

                    return false;
                }
            }

            return true;
        }
    }

    static boolean naturalCacheReady(long l, long m) {
        return l >= m;
    }

    static int naturalCacheDelay(int i) {
        return 12000 + i;
    }

    static boolean naturalCacheWins(int i) {
        return i == 0;
    }

    static boolean naturalCacheSeparated(BlockPos blockPos, BlockPos blockPos1, List<BlockPos> list) {
        return list.contains(blockPos1) || distance(blockPos, blockPos1) >= 36864L;
    }

    private void add(SurvivalSites.Site site, boolean bl) {
        this.seeded.add(site);
        if (site.hasVehicle()) {
            this.vehicleCount++;
        }

        if (bl) {
            this.m_77762_();
        }
    }

    static boolean vehicleSpacingClear(BlockPos blockPos, BlockPos blockPos1) {
        return distance(blockPos, blockPos1) >= 65536L;
    }

    private static long distance(BlockPos blockPos, BlockPos blockPos1) {
        long l = (long)blockPos.m_123341_() - blockPos1.m_123341_();
        long m = (long)blockPos.m_123343_() - blockPos1.m_123343_();
        return l * l + m * m;
    }

    private record Satellite(BlockPos point, TerrainSurvey.Kind kind, HousingCacheSpots.Kind housing) {
        boolean outdoor() {
            return this.housing == HousingCacheSpots.Kind.FOLIAGE;
        }
    }

    public record Site(TerrainSurvey.Kind kind, BlockPos anchor, BlockPos supplies, UUID vehicle) {
        public boolean hasVehicle() {
            return this.vehicle != null;
        }
    }

    public record Totals(int caches, int vehicles) {
    }

    public record VehicleDiagnostic(
        String outcome, int markedPads, int fallbackPads, int checkedPads, int unloaded, int blocked, int missingTypes, int rejected
    ) {
    }
}
