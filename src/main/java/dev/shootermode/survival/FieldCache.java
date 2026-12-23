package dev.shootermode.survival;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.shootermode.game.MapRestore;
import dev.shootermode.survival.device.RadioBroadcasts;
import dev.shootermode.survival.device.SurvivalDevices;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;

final class FieldCache {
    private static final List<Item> FOOD = List.of(Items.f_42406_, Items.f_42580_, Items.f_42674_, Items.f_42582_, Items.f_42619_, Items.f_42410_);

    private FieldCache() {
    }

    static int seed(CommandSourceStack commandSourceStack) throws CommandSyntaxException {
        ServerPlayer serverPlayer = commandSourceStack.m_81375_();
        ServerLevel serverLevel = commandSourceStack.m_81377_().m_129783_();
        SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
        if (SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && serverPlayer.m_9236_() == serverLevel
            && !SurvivalLaunch.pending(serverPlayer)
            && !MapRestore.restoring()
            && !survivalWorldData.demoSeeded) {
            BlockPos blockPos = serverPlayer.m_20183_();
            var list = IndoorLootSpots.near(serverLevel, blockPos, 4, 54, 18).stream().map(blockPos1 -> new DemoCachePlan.DemoSpot(blockPos1, false)).toList();
            DemoCachePlan.DemoPair demoPair = placeDemo(serverLevel, DemoCachePlan.pairs(blockPos, list, List.of()));
            if (demoPair == null) {
                var list1 = HousingCacheSpots.foliage(serverLevel, blockPos, 4, 54, 12)
                    .stream()
                    .map(blockPos1 -> new DemoCachePlan.DemoSpot(blockPos1, true))
                    .toList();
                demoPair = placeDemo(
                    serverLevel,
                    DemoCachePlan.pairs(blockPos, list, list1).stream().filter(demoPair1 -> demoPair1.stock().outdoor() || demoPair1.pda().outdoor()).toList()
                );
            }

            if (demoPair == null) {
                commandSourceStack.m_81352_(
                    Component.m_237113_("Не нашлось двух безопасных загруженных мест для демо. Подойдите к нескольким домам или к густой листве и повторите.")
                );
                return 0;
            } else {
                ItemStack itemStack = new ItemStack(SurvivalDevices.RADIO.get());
                boolean bl = false;

                for (int i = 0; i < serverPlayer.m_150109_().m_6643_(); i++) {
                    if (serverPlayer.m_150109_().m_8020_(i).m_150930_(SurvivalDevices.RADIO.get())) {
                        bl = true;
                        break;
                    }
                }

                if (!bl && !serverPlayer.m_150109_().m_36054_(itemStack)) {
                    serverPlayer.m_36176_(itemStack, false);
                }

                survivalWorldData.demoSeeded = true;
                survivalWorldData.m_77762_();
                boolean bl1 = demoPair.stock().outdoor() || demoPair.pda().outdoor();
                String string = !serverPlayer.m_7500_() && !serverPlayer.m_5833_() ? "" : " Для приёма войдите в игровой режим «Выживание».";
                commandSourceStack.m_288197_(
                    () -> Component.m_237113_(
                        (
                                bl1
                                    ? "Демо: поставлены два ящика поблизости, хотя бы один спрятан в листве. "
                                    : "Демо: поставлены два ящика внутри зданий поблизости. "
                            )
                            + "Первый содержит КПК, второй — припасы и настоящий радиосигнал. Возьмите рацию: перебирайте каналы и частоты вручную. При хорошем сигнале нажмите «Прослушать» и откройте «Наводки» в КПК."
                            + string
                    ),
                    false
                );
                return 1;
            }
        } else {
            commandSourceStack.m_81352_(Component.m_237113_("Демо доступно один раз после /shootersurvival start в обычном мире."));
            return 0;
        }
    }

    private static DemoCachePlan.DemoPair placeDemo(ServerLevel serverLevel, List<DemoCachePlan.DemoPair> list) {
        for (int i = 0; i < Math.min(list.size(), 36); i++) {
            DemoCachePlan.DemoPair demoPair = (DemoCachePlan.DemoPair)list.get(i);
            DemoCachePlan.DemoSpot demoSpot = demoPair.stock();
            DemoCachePlan.DemoSpot demoSpot1 = demoPair.pda();
            if (!RadioBroadcasts.hasSourceAt(serverLevel, demoSpot.at())
                && canPlace(serverLevel, demoSpot.at(), demoSpot.outdoor())
                && canPlace(serverLevel, demoSpot1.at(), demoSpot1.outdoor())) {
                BarrelBlockEntity barrelBlockEntity = createBarrel(serverLevel, demoSpot.at(), demoSpot.outdoor());
                if (barrelBlockEntity != null) {
                    BarrelBlockEntity barrelBlockEntity1 = createBarrel(serverLevel, demoSpot1.at(), demoSpot1.outdoor());
                    if (barrelBlockEntity1 == null) {
                        undo(serverLevel, barrelBlockEntity);
                    } else {
                        barrelBlockEntity.m_6836_(0, new ItemStack(Items.f_42406_, 3));
                        barrelBlockEntity.m_6596_();
                        Optional optional = RadioBroadcasts.linkCache(serverLevel, demoSpot1.at(), demoSpot.at(), demoSpot.outdoor());
                        if (!optional.isEmpty()) {
                            barrelBlockEntity1.m_6836_(0, (ItemStack)optional.get());
                            barrelBlockEntity1.m_6596_();
                            return demoPair;
                        }

                        undo(serverLevel, barrelBlockEntity1);
                        undo(serverLevel, barrelBlockEntity);
                    }
                }
            }
        }

        return null;
    }

    private static void undo(ServerLevel serverLevel, BarrelBlockEntity barrelBlockEntity) {
        BlockPos blockPos = barrelBlockEntity.m_58899_();
        if (serverLevel.m_7702_(blockPos) == barrelBlockEntity) {
            barrelBlockEntity.m_6211_();
            serverLevel.m_7471_(blockPos, false);
        }
    }

    static boolean placeSurveyed(ServerLevel serverLevel, BlockPos blockPos, ServerPlayer serverPlayer) {
        return placeSurveyed(serverLevel, blockPos, serverPlayer, false, false);
    }

    static boolean placeSurveyedOutdoor(ServerLevel serverLevel, BlockPos blockPos, ServerPlayer serverPlayer) {
        return placeSurveyed(serverLevel, blockPos, serverPlayer, true, false);
    }

    static boolean placeSatellite(ServerLevel serverLevel, BlockPos blockPos, ServerPlayer serverPlayer, boolean bl) {
        return placeSurveyed(serverLevel, blockPos, serverPlayer, bl, true);
    }

    private static boolean placeSurveyed(ServerLevel serverLevel, BlockPos blockPos, ServerPlayer serverPlayer, boolean bl, boolean bl1) {
        BarrelBlockEntity barrelBlockEntity = createBarrel(serverLevel, blockPos, bl);
        if (barrelBlockEntity == null) {
            return false;
        } else {
            ResidentialLoot.Plan plan = ResidentialLoot.roll(bl, bl1, serverLevel.f_46441_::m_188503_);
            int i = 0;
            boolean bl2 = false;

            for (ResidentialLoot.Kind kind : plan.choices()) {
                var list = materialize(serverLevel, kind, plan.rich());
                if (!list.isEmpty()) {
                    for (ItemStack itemStack : list) {
                        barrelBlockEntity.m_6836_(i++, itemStack);
                    }

                    bl2 |= kind != ResidentialLoot.Kind.TABLET && kind != ResidentialLoot.Kind.RADIO;
                }
            }

            if (!plan.choices().isEmpty() && i == 0 || bl1 && !bl2) {
                barrelBlockEntity.m_6836_(i, new ItemStack(Items.f_42406_, 1));
                bl2 = true;
            }

            barrelBlockEntity.m_6596_();
            if (!bl1 && bl2) {
                RadioBroadcasts.registerStock(serverLevel, blockPos, bl);
            }

            return true;
        }
    }

    private static List<ItemStack> materialize(ServerLevel serverLevel, ResidentialLoot.Kind kind, boolean bl) {
        RandomSource randomSource = serverLevel.f_46441_;
        int i = ResidentialLoot.units(kind, bl, randomSource::m_188503_);

        return switch (kind) {
            case CASH -> List.of(CurrencyItems.notes(i));
            case TABLET -> List.of(new ItemStack(SurvivalDevices.CIVILIAN_TABLET.get()));
            case RADIO -> List.of(new ItemStack(SurvivalDevices.RADIO.get()));
            case FOOD -> List.of(new ItemStack(FOOD.get(randomSource.m_188503_(FOOD.size())), i));
            case BATTERY, SMALL_ACCUMULATOR -> {
                ArrayList arrayList = new ArrayList(i);

                for (int j = 0; j < i; j++) {
                    ItemStack itemStack = ResidentialLootGear.battery(kind == ResidentialLoot.Kind.SMALL_ACCUMULATOR);
                    if (itemStack.m_41619_()) {
                        break;
                    }

                    arrayList.add(itemStack);
                }

                yield List.copyOf(arrayList);
            }
            case PISTOL_PAIR -> ResidentialLootGear.pistolPair(i);
            case AUTOMATIC_AMMO -> available(ResidentialLootGear.automaticAmmo(i));
            case BOLT_AMMO -> available(ResidentialLootGear.boltAmmo(i));
        };
    }

    private static List<ItemStack> available(ItemStack itemStack) {
        return itemStack.m_41619_() ? List.of() : List.of(itemStack);
    }

    private static boolean canPlace(ServerLevel serverLevel, BlockPos blockPos, boolean bl) {
        return HousingCacheSpots.isSafe(serverLevel, blockPos)
            && serverLevel.m_6249_((Entity)null, new AABB(blockPos), entity -> !entity.m_213877_()).isEmpty();
    }

    private static BarrelBlockEntity createBarrel(ServerLevel serverLevel, BlockPos blockPos, boolean bl) {
        if (canPlace(serverLevel, blockPos, bl) && serverLevel.m_46597_(blockPos, Blocks.f_50618_.m_49966_().m_61124_(BarrelBlock.f_49042_, Direction.UP))) {
            if (serverLevel.m_7702_(blockPos) instanceof BarrelBlockEntity barrelBlockEntity) {
                return barrelBlockEntity;
            } else {
                if (serverLevel.m_8055_(blockPos).m_60713_(Blocks.f_50618_)) {
                    serverLevel.m_7471_(blockPos, false);
                }

                return null;
            }
        } else {
            return null;
        }
    }
}
