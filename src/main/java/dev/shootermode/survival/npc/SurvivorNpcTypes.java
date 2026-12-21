package dev.shootermode.survival.npc;

import dev.shootermode.data.ClassDef;
import dev.shootermode.survival.SurvivalEvents;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class SurvivorNpcTypes {
    private static final Set<ResourceLocation> BOARDABLE = Set.of(new ResourceLocation("superbwarfare", "truck"), new ResourceLocation("vvp", "ural"));
    private static final String ENCOUNTER_VEHICLE = "shootermode_survival_encounter_vehicle";
    private static final String MOD_ID = "shootermode";
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "shootermode");
    static final RegistryObject<EntityType<SurvivorNpc>> PEACEFUL = type("peaceful_survivor");
    static final RegistryObject<EntityType<SurvivorNpc>> HOSTILE = type("hostile_survivor");
    static final RegistryObject<EntityType<SurvivorNpc>> MILITARY = type("military_survivor");
    static final RegistryObject<EntityType<SurvivorNpc>> MERCENARY = type("mercenary_survivor");

    static SurvivorNpcTypes.Faction factionOf(EntityType<?> entityType) {
        if (entityType == MILITARY.get()) {
            return SurvivorNpcTypes.Faction.MILITARY;
        } else if (entityType == MERCENARY.get()) {
            return SurvivorNpcTypes.Faction.MERCENARY;
        } else {
            return entityType == HOSTILE.get() ? SurvivorNpcTypes.Faction.MARAUDER : SurvivorNpcTypes.Faction.SURVIVOR;
        }
    }

    private static EntityType<SurvivorNpc> typeOf(SurvivorNpcTypes.Faction faction) {
        return switch (faction) {
            case SURVIVOR -> (EntityType)PEACEFUL.get();
            case MILITARY -> (EntityType)MILITARY.get();
            case MARAUDER -> (EntityType)HOSTILE.get();
            case MERCENARY -> (EntityType)MERCENARY.get();
        };
    }

    private SurvivorNpcTypes() {
    }

    private static RegistryObject<EntityType<SurvivorNpc>> type(String string) {
        return TYPES.register(
            string, () -> Builder.m_20704_(SurvivorNpc::new, MobCategory.CREATURE).m_20699_(0.6F, 1.8F).m_20702_(8).m_20712_("shootermode:" + string)
        );
    }

    public static void register(IEventBus iEventBus) {
        TYPES.register(iEventBus);
        iEventBus.addListener(SurvivorNpcTypes::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent entityAttributeCreationEvent) {
        entityAttributeCreationEvent.put(PEACEFUL.get(), SurvivorNpc.attributes().m_22265_());
        entityAttributeCreationEvent.put(HOSTILE.get(), SurvivorNpc.attributes().m_22265_());
        entityAttributeCreationEvent.put(MILITARY.get(), SurvivorNpc.attributes().m_22265_());
        entityAttributeCreationEvent.put(MERCENARY.get(), SurvivorNpc.attributes().m_22265_());
    }

    public static Optional<SurvivorNpc> spawn(ServerLevel serverLevel, BlockPos blockPos, boolean bl, List<ResourceLocation> list) {
        return spawnForClass(serverLevel, blockPos, bl, list, null);
    }

    public static Optional<SurvivorNpc> spawnForClass(ServerLevel serverLevel, BlockPos blockPos, boolean bl, List<ResourceLocation> list, String string) {
        return spawnForFaction(serverLevel, blockPos, bl ? SurvivorNpcTypes.Faction.MARAUDER : SurvivorNpcTypes.Faction.SURVIVOR, list, string);
    }

    public static Optional<SurvivorNpc> spawnForFaction(
        ServerLevel serverLevel, BlockPos blockPos, SurvivorNpcTypes.Faction faction, List<ResourceLocation> list, String string
    ) {
        if (SurvivalEvents.activeIn(serverLevel) && faction != null && (!faction.hostileToPlayers() || serverLevel.m_46791_() != Difficulty.PEACEFUL)) {
            if (blockPos.m_123342_() > serverLevel.m_141937_()
                && blockPos.m_123342_() < serverLevel.m_151558_() - 1
                && serverLevel.m_46805_(blockPos)
                && serverLevel.m_6857_().m_61937_(blockPos)
                && serverLevel.m_8055_(blockPos.m_7495_()).m_60783_(serverLevel, blockPos.m_7495_(), Direction.UP)
                && serverLevel.m_6425_(blockPos).m_76178_()
                && serverLevel.m_6425_(blockPos.m_7494_()).m_76178_()) {
                ClassDef classDef = SurvivorClassKits.pick(serverLevel, string);
                if (string != null && classDef == null) {
                    return Optional.empty();
                } else {
                    SurvivorNpc survivorNpc = typeOf(faction).m_20615_(serverLevel);
                    if (survivorNpc == null) {
                        return Optional.empty();
                    } else {
                        survivorNpc.m_7678_(blockPos.m_123341_() + 0.5, blockPos.m_123342_(), blockPos.m_123343_() + 0.5, 0.0F, 0.0F);
                        if (serverLevel.m_45786_(survivorNpc) && serverLevel.m_45784_(survivorNpc)) {
                            survivorNpc.m_21530_();
                            survivorNpc.setEncounterHome(blockPos);
                            survivorNpc.m_6593_(Component.m_237113_(faction.label()));
                            SurvivorClassKits.apply(survivorNpc, classDef);
                            applyCapsArmor(survivorNpc, list);
                            return serverLevel.m_7967_(survivorNpc) ? Optional.of(survivorNpc) : Optional.empty();
                        } else {
                            return Optional.empty();
                        }
                    }
                }
            } else {
                return Optional.empty();
            }
        } else {
            return Optional.empty();
        }
    }

    public static Optional<SurvivorNpc> tryPlaceEncounter(
        ServerLevel serverLevel, List<BlockPos> list, List<ServerPlayer> list1, boolean bl, List<ResourceLocation> list2, boolean bl1
    ) {
        return tryPlaceEncounter(serverLevel, list, list1, bl ? SurvivorNpcTypes.Faction.MARAUDER : SurvivorNpcTypes.Faction.SURVIVOR, list2, null);
    }

    public static Optional<SurvivorNpc> tryPlaceEncounter(
        ServerLevel serverLevel, List<BlockPos> list, List<ServerPlayer> list1, SurvivorNpcTypes.Faction faction, List<ResourceLocation> list2, String string
    ) {
        if (SurvivalEvents.activeIn(serverLevel) && !list1.isEmpty()) {
            for (int i = 0; i < Math.min(list.size(), 14); i++) {
                BlockPos blockPos = (BlockPos)list.get(i);
                if (serverLevel.m_46805_(blockPos)) {
                    double d = list1.stream()
                        .filter(
                            serverPlayer -> serverPlayer.m_9236_() == serverLevel
                                && serverPlayer.m_6084_()
                                && !serverPlayer.m_5833_()
                                && !serverPlayer.m_7500_()
                        )
                        .mapToDouble(serverPlayer -> blockPos.m_203193_(serverPlayer.m_20182_()))
                        .min()
                        .orElse(Double.POSITIVE_INFINITY);
                    if (SurvivorNpcRules.encounterRange(d)) {
                        AABB aABB = new AABB(blockPos).m_82400_(22.0);
                        if (serverLevel.m_6443_(SurvivorNpc.class, aABB, LivingEntity::m_6084_).isEmpty()) {
                            Optional optional = spawnForFaction(serverLevel, blockPos, faction, list2, string);
                            if (!optional.isEmpty()) {
                                return optional;
                            }
                        }
                    }
                }
            }

            return Optional.empty();
        } else {
            return Optional.empty();
        }
    }

    @Deprecated
    public static boolean applyOptionalHeldItem(SurvivorNpc survivorNpc) {
        return false;
    }

    public static boolean markEncounterVehicle(Entity entity) {
        return !entity.m_9236_().f_46443_
                && entity.m_6084_()
                && entity.m_20197_().isEmpty()
                && BOARDABLE.contains(BuiltInRegistries.f_256780_.m_7981_(entity.m_6095_()))
            ? entity.m_19880_().contains("shootermode_survival_encounter_vehicle") || entity.m_20049_("shootermode_survival_encounter_vehicle")
            : false;
    }

    static boolean isEncounterVehicle(Entity entity) {
        return entity.m_19880_().contains("shootermode_survival_encounter_vehicle")
            && BOARDABLE.contains(BuiltInRegistries.f_256780_.m_7981_(entity.m_6095_()));
    }

    public static int applyCapsArmor(SurvivorNpc survivorNpc, List<ResourceLocation> list) {
        int i = 0;

        for (ResourceLocation resourceLocation : list) {
            if (resourceLocation != null
                && isCapsNamespace(resourceLocation.m_135827_())
                && ForgeRegistries.ITEMS.getValue(resourceLocation) instanceof ArmorItem armorItem) {
                EquipmentSlot equipmentSlot = armorItem.m_40402_();
                if (equipmentSlot.m_20743_() == Type.ARMOR && survivorNpc.m_6844_(equipmentSlot).m_41619_()) {
                    survivorNpc.m_8061_(equipmentSlot, new ItemStack(armorItem));
                    survivorNpc.m_21409_(equipmentSlot, 0.0F);
                    i++;
                }
            }
        }

        return i;
    }

    static boolean isCapsNamespace(String string) {
        String string1 = string.toLowerCase(Locale.ROOT);
        return string1.equals("caps_awim")
            || string1.equals("capsawim")
            || string1.equals("caps_awim_tactical_gear")
            || string1.equals("caps_awim_tactical_gear_rework");
    }

    public static enum Faction {
        SURVIVOR("Выживший", false),
        MILITARY("Военный", false),
        MARAUDER("Мародёр", true),
        MERCENARY("Наёмник", false);

        private final String label;
        private final boolean hostileToPlayers;

        private Faction(String string1, boolean bl) {
            this.label = string1;
            this.hostileToPlayers = bl;
        }

        public String label() {
            return this.label;
        }

        public boolean hostileToPlayers() {
            return this.hostileToPlayers;
        }
    }
}
