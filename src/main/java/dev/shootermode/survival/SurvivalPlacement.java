package dev.shootermode.survival;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.shootermode.game.GameManager;
import dev.shootermode.game.MapRestore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;

public final class SurvivalPlacement {
    private SurvivalPlacement() {
    }

    public static Optional<SurvivalPlacement.Placed> tryPlace(
        ServerLevel serverLevel, ResourceLocation resourceLocation, List<SurvivalPlacement.Pad> list, ItemStack itemStack
    ) {
        return tryPlace(serverLevel, resourceLocation, list, itemStack, false, new SurvivalPlacement.Audit());
    }

    static Optional<SurvivalPlacement.Placed> tryPlaceStocked(ServerLevel serverLevel, ResourceLocation resourceLocation, List<SurvivalPlacement.Pad> list) {
        return tryPlace(serverLevel, resourceLocation, list, ItemStack.f_41583_, true, new SurvivalPlacement.Audit());
    }

    static Optional<SurvivalPlacement.Placed> tryPlaceAutomatic(
        ServerLevel serverLevel, ResourceLocation resourceLocation, List<SurvivalPlacement.Pad> list, SurvivalPlacement.Audit audit
    ) {
        return tryPlace(serverLevel, resourceLocation, list, ItemStack.f_41583_, false, audit);
    }

    private static Optional<SurvivalPlacement.Placed> tryPlace(
        ServerLevel serverLevel,
        ResourceLocation resourceLocation,
        List<SurvivalPlacement.Pad> list,
        ItemStack itemStack,
        boolean bl,
        SurvivalPlacement.Audit audit
    ) {
        if (!resourceLocation.m_135827_().equals("superbwarfare") && VehicleProfiles.profile(resourceLocation) == null) {
            return Optional.empty();
        } else {
            Optional optional = BuiltInRegistries.f_256780_.m_6612_(resourceLocation);
            if (optional.isEmpty()) {
                audit.unavailable++;
                return Optional.empty();
            } else {
                ArrayList arrayList = new ArrayList(list);
                Collections.shuffle(arrayList, new Random(serverLevel.f_46441_.m_188505_()));
                ItemStack itemStack1 = itemStack.m_41619_() ? SurvivalEquipment.optionalBattery(resourceLocation) : itemStack;
                boolean bl1 = itemStack.m_41619_() && VehicleProfiles.profile(resourceLocation) != null;
                if ((bl || bl1) && itemStack1.m_41619_()) {
                    audit.noSpare++;
                    return Optional.empty();
                } else {
                    Iterator iterator = arrayList.iterator();

                    while (true) {
                        BlockPos blockPos;
                        Entity entity;
                        Optional optional1;
                        while (true) {
                            SurvivalPlacement.Pad pad;
                            AABB aABB;
                            double d;
                            VehicleProfiles.Profile profile;
                            double e;
                            double f;
                            double g;
                            while (true) {
                                if (!iterator.hasNext()) {
                                    return Optional.empty();
                                }

                                pad = (SurvivalPlacement.Pad)iterator.next();
                                blockPos = pad.groundAir();
                                audit.attempted++;
                                if (!pad.exit().m_122434_().m_122478_() && loadedMargin(serverLevel, blockPos)) {
                                    entity = ((EntityType)optional.get()).m_20615_(serverLevel);
                                    if (entity == null) {
                                        audit.unavailable++;
                                        return Optional.empty();
                                    }

                                    entity.m_7678_(blockPos.m_123341_() + 0.5, blockPos.m_123342_(), blockPos.m_123343_() + 0.5, pad.exit().m_122435_(), 0.0F);
                                    aABB = entity.m_20191_();
                                    d = Math.hypot(
                                            Math.max(aABB.f_82291_ - entity.m_20185_(), entity.m_20185_() - aABB.f_82288_),
                                            Math.max(aABB.f_82293_ - entity.m_20189_(), entity.m_20189_() - aABB.f_82290_)
                                        )
                                        + 0.2;
                                    if (Double.isFinite(d) && !(d > 8.0) && !(aABB.m_82376_() < 0.2) && !(aABB.m_82376_() > 10.0)) {
                                        profile = VehicleProfiles.profile(resourceLocation);
                                        e = d;
                                        f = d;
                                        g = aABB.f_82292_ + 0.2;
                                        if (profile == null) {
                                            break;
                                        }

                                        boolean bl2 = pad.exit().m_122434_() == Axis.X;
                                        VehicleProfiles.Span span = VehicleProfiles.span(profile, bl2, aABB.m_82362_(), aABB.m_82385_(), aABB.m_82376_());
                                        if (span != null) {
                                            e = span.x();
                                            f = span.z();
                                            g = Math.max(g, blockPos.m_123342_() + span.height());
                                            break;
                                        }

                                        audit.footprint++;
                                    } else {
                                        audit.footprint++;
                                    }
                                } else {
                                    audit.unloaded++;
                                }
                            }

                            AABB aABB2 = new AABB(
                                entity.m_20185_() - e,
                                Math.min(aABB.f_82289_, (double)blockPos.m_123342_()),
                                entity.m_20189_() - f,
                                entity.m_20185_() + e,
                                g,
                                entity.m_20189_() + f
                            );
                            boolean bl3 = profile != null && profile.vertical();
                            double h = bl3 ? 0.0 : (profile != null ? 4.0 : Math.max(4.0, d * 2.0 + 1.0));
                            AABB aABB1 = aABB2.m_82363_(pad.exit().m_122429_() * h, 0.0, pad.exit().m_122431_() * h);
                            if (clear(serverLevel, entity, aABB1, blockPos.m_123342_(), audit, bl3)) {
                                if (!serverLevel.m_7967_(entity)) {
                                    audit.rejected++;
                                } else if (SurvivalEquipment.emptyNewVehicleCharge(entity, resourceLocation)) {
                                    optional1 = Optional.empty();
                                    if (!bl1) {
                                        if (!itemStack1.m_41619_()) {
                                            optional1 = findCrate(serverLevel, blockPos, aABB1)
                                                .filter(blockPos1 -> placeCrate(serverLevel, blockPos1, aABB1, itemStack1, null));
                                        }
                                        break;
                                    }

                                    if (!VehicleSpareBattery.cargo(entity, itemStack1)) {
                                        optional1 = batteryCrate(serverLevel, entity, aABB2, aABB1, itemStack1);
                                    }

                                    if (VehicleSpareBattery.alreadyProvisioned(entity)) {
                                        break;
                                    }

                                    entity.m_146870_();
                                    audit.noSpare++;
                                } else {
                                    entity.m_146870_();
                                    audit.rejected++;
                                }
                            }
                        }

                        if (!bl || !optional1.isEmpty() || VehicleSpareBattery.alreadyProvisioned(entity)) {
                            return Optional.of(new SurvivalPlacement.Placed(entity.m_20148_(), blockPos, optional1));
                        }

                        entity.m_146870_();
                        audit.noSpare++;
                    }
                }
            }
        }
    }

    private static boolean clear(ServerLevel serverLevel, Entity entity, AABB aABB, int i, SurvivalPlacement.Audit audit, boolean bl) {
        int j = (int)Math.floor(aABB.f_82288_);
        int k = (int)Math.floor(aABB.f_82291_);
        int l = (int)Math.floor(aABB.f_82290_);
        int m = (int)Math.floor(aABB.f_82293_);
        int n = (int)Math.floor(Math.nextDown(aABB.f_82292_));
        if (i - 1 >= serverLevel.m_141937_() && n < serverLevel.m_151558_()) {
            for (int o = j - 1 >> 4; o <= k + 1 >> 4; o++) {
                for (int p = l - 1 >> 4; p <= m + 1 >> 4; p++) {
                    if (serverLevel.m_7726_().m_7131_(o, p) == null) {
                        audit.unloaded++;
                        return false;
                    }
                }
            }

            for (int q = j; q <= k; q++) {
                for (int r = l; r <= m; r++) {
                    if (bl) {
                        LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(q >> 4, r >> 4);
                        Types types = Types.MOTION_BLOCKING;
                        if (levelChunk == null || !levelChunk.m_187658_(types)) {
                            audit.unloaded++;
                            return false;
                        }

                        if (levelChunk.m_5885_(types, q & 15, r & 15) >= i) {
                            audit.footprint++;
                            return false;
                        }
                    }

                    BlockPos blockPos = new BlockPos(q, i - 1, r);
                    if (!serverLevel.m_6857_().m_61937_(blockPos) || !serverLevel.m_8055_(blockPos).m_60783_(serverLevel, blockPos, Direction.UP)) {
                        audit.footprint++;
                        return false;
                    }

                    for (int s = i; s <= n; s++) {
                        if (!serverLevel.m_6425_(new BlockPos(q, s, r)).m_76178_()) {
                            audit.footprint++;
                            return false;
                        }
                    }
                }
            }

            if (serverLevel.m_45756_(entity, aABB) && serverLevel.m_6249_(entity, aABB, entity1 -> !entity1.m_213877_()).isEmpty()) {
                return true;
            } else {
                audit.footprint++;
                return false;
            }
        } else {
            audit.footprint++;
            return false;
        }
    }

    static Optional<BlockPos> retrofitBatteryCrate(ServerLevel serverLevel, Entity entity, ItemStack itemStack) {
        AABB aABB = entity.m_20191_();
        return batteryCrate(serverLevel, entity, aABB, aABB.m_82377_(1.0, 0.0, 1.0), itemStack);
    }

    private static Optional<BlockPos> batteryCrate(ServerLevel serverLevel, Entity entity, AABB aABB, AABB aABB1, ItemStack itemStack) {
        if (itemStack.m_41619_()) {
            return Optional.empty();
        } else {
            BlockPos blockPos = entity.m_20183_();
            BlockPos blockPos1 = VehicleSpareBattery.existingCrate(serverLevel, blockPos, entity.m_20148_());
            if (blockPos1 != null) {
                VehicleSpareBattery.mark(entity);
                return Optional.of(blockPos1);
            } else {
                for (BlockPos blockPos2 : IndoorLootSpots.near(serverLevel, blockPos, 3, 24, 8)) {
                    if (crateClear(serverLevel, blockPos2, aABB1)
                        && VehicleSpareBattery.reachable(serverLevel, blockPos, aABB, blockPos2)
                        && placeCrate(serverLevel, blockPos2, aABB1, itemStack, entity.m_20148_())) {
                        VehicleSpareBattery.mark(entity);
                        return Optional.of(blockPos2);
                    }
                }

                return Optional.empty();
            }
        }
    }

    private static Optional<BlockPos> findCrate(ServerLevel serverLevel, BlockPos blockPos, AABB aABB) {
        for (BlockPos blockPos1 : IndoorLootSpots.near(serverLevel, blockPos, 3, 24, 8)) {
            if (crateClear(serverLevel, blockPos1, aABB)) {
                return Optional.of(blockPos1);
            }
        }

        return Optional.empty();
    }

    private static boolean loadedMargin(ServerLevel serverLevel, BlockPos blockPos) {
        for (int i = blockPos.m_123341_() - 1 >> 4; i <= blockPos.m_123341_() + 1 >> 4; i++) {
            for (int j = blockPos.m_123343_() - 1 >> 4; j <= blockPos.m_123343_() + 1 >> 4; j++) {
                if (serverLevel.m_7726_().m_7131_(i, j) == null) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean crateClear(ServerLevel serverLevel, BlockPos blockPos, AABB aABB) {
        if (loadedMargin(serverLevel, blockPos)
            && !aABB.m_82381_(new AABB(blockPos))
            && serverLevel.m_6857_().m_61937_(blockPos)
            && serverLevel.m_46859_(blockPos)
            && serverLevel.m_46859_(blockPos.m_7494_())
            && serverLevel.m_6249_((Entity)null, new AABB(blockPos), entity -> !entity.m_213877_()).isEmpty()
            && serverLevel.m_8055_(blockPos.m_7495_()).m_60783_(serverLevel, blockPos.m_7495_(), Direction.UP)) {
            for (Direction direction : Plane.HORIZONTAL) {
                BlockPos blockPos1 = blockPos.m_121945_(direction);
                if (loadedMargin(serverLevel, blockPos1)
                    && serverLevel.m_46859_(blockPos1)
                    && serverLevel.m_46859_(blockPos1.m_7494_())
                    && serverLevel.m_8055_(blockPos1.m_7495_()).m_60783_(serverLevel, blockPos1.m_7495_(), Direction.UP)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private static boolean placeCrate(ServerLevel serverLevel, BlockPos blockPos, AABB aABB, ItemStack itemStack, UUID uUID) {
        if (crateClear(serverLevel, blockPos, aABB)
            && IndoorLootSpots.isIndoor(serverLevel, blockPos)
            && serverLevel.m_46597_(blockPos, Blocks.f_50618_.m_49966_().m_61124_(BarrelBlock.f_49042_, Direction.UP))) {
            if (serverLevel.m_7702_(blockPos) instanceof BarrelBlockEntity barrelBlockEntity) {
                barrelBlockEntity.m_6836_(0, itemStack.m_41777_());
                if (uUID != null) {
                    barrelBlockEntity.getPersistentData().m_128362_("shootermode_battery_crate_vehicle", uUID);
                }

                barrelBlockEntity.m_6596_();
                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        commandDispatcher.register(
            Commands.m_82127_("shooterplacement")
                .requires(commandSourceStack -> commandSourceStack.m_6761_(2))
                .then(
                    Commands.m_82129_("vehicle", StringArgumentType.string())
                        .then(
                            Commands.m_82129_("center", BlockPosArgument.m_118239_())
                                .executes(
                                    commandContext -> run(
                                        commandContext.getSource(),
                                        StringArgumentType.getString(commandContext, "vehicle"),
                                        BlockPosArgument.m_264582_(commandContext, "center"),
                                        null
                                    )
                                )
                                .then(
                                    Commands.m_82129_("supply", StringArgumentType.string())
                                        .executes(
                                            commandContext -> run(
                                                commandContext.getSource(),
                                                StringArgumentType.getString(commandContext, "vehicle"),
                                                BlockPosArgument.m_264582_(commandContext, "center"),
                                                StringArgumentType.getString(commandContext, "supply")
                                            )
                                        )
                                )
                        )
                )
        );
    }

    private static int run(CommandSourceStack commandSourceStack, String string, BlockPos blockPos, String string1) {
        if (SurvivalEvents.enabled(commandSourceStack.m_81377_())
            && commandSourceStack.m_81372_() == commandSourceStack.m_81377_().m_129783_()
            && !GameManager.active()
            && !MapRestore.restoring()) {
            ResourceLocation resourceLocation = ResourceLocation.m_135820_(string);
            ResourceLocation resourceLocation1 = string1 == null ? null : ResourceLocation.m_135820_(string1);
            Item item = resourceLocation1 == null ? Items.f_41852_ : BuiltInRegistries.f_257033_.m_6612_(resourceLocation1).orElse(Items.f_41852_);
            if (resourceLocation != null && (string1 == null || item != Items.f_41852_)) {
                ArrayList arrayList = new ArrayList();

                for (byte b = -6; b <= 6; b += 3) {
                    for (byte c = -6; c <= 6; c += 3) {
                        for (Direction direction : Plane.HORIZONTAL) {
                            arrayList.add(new SurvivalPlacement.Pad(blockPos.m_7918_(b, 0, c), direction));
                        }
                    }
                }

                Optional optional = tryPlace(commandSourceStack.m_81372_(), resourceLocation, arrayList, new ItemStack(item));
                if (optional.isEmpty()) {
                    commandSourceStack.m_81352_(Component.m_237113_("Транспорт не размещён: проверьте ID и свободную площадку с выездом."));
                    return 0;
                } else {
                    SurvivalPlacement.Placed placed = (SurvivalPlacement.Placed)optional.get();
                    commandSourceStack.m_288197_(
                        () -> Component.m_237113_(
                            "Транспорт: "
                                + placed.position().m_123344_()
                                + placed.crate().map(blockPos1 -> "; ящик: " + blockPos1.m_123344_()).orElse("; проверьте грузовой отсек")
                        ),
                        false
                    );
                    return 1;
                }
            } else {
                commandSourceStack.m_81352_(Component.m_237113_("Неизвестный тип транспорта или предмет припасов."));
                return 0;
            }
        } else {
            commandSourceStack.m_81352_(Component.m_237113_("Команда доступна только при активном Выживании в обычном мире."));
            return 0;
        }
    }

    static final class Audit {
        int attempted;
        int unavailable;
        int unloaded;
        int footprint;
        int rejected;
        int noSpare;
    }

    public record Pad(BlockPos groundAir, Direction exit) {
    }

    public record Placed(UUID vehicle, BlockPos position, Optional<BlockPos> crate) {
    }
}
