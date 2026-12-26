package dev.shootermode.survival.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class StartupPack {
    private static final String ITEMS = "ShooterFieldPackItems";
    private static final StartupPack.Plan NOOP = new StartupPack.Plan(null, null, null);

    private StartupPack() {
    }

    public static int capacity(ServerPlayer serverPlayer) {
        return FieldPacks.capacity(FieldPacks.startupCurrent(serverPlayer));
    }

    public static void describe(ServerPlayer serverPlayer, JsonObject jsonObject) {
        ItemStack itemStack = FieldPacks.startupCurrent(serverPlayer);
        int i = FieldPacks.capacity(itemStack);
        jsonObject.addProperty("packSlots", i);
        JsonArray jsonArray = new JsonArray();
        jsonObject.add("packItems", jsonArray);
        if (i != 0) {
            PackGridSession packGridSession = PackGridSession.open(itemStack.m_41777_(), i / 9, () -> true, () -> {}, GridPackMenu::size).orElse(null);
            if (packGridSession != null) {
                for (PackGridRules.Entry entry : packGridSession.entries()) {
                    int j = index(entry.id(), i);
                    if (j >= 0) {
                        ItemStack itemStack1 = packGridSession.item(j);
                        if (!itemStack1.m_41619_()) {
                            JsonObject jsonObject1 = new JsonObject();
                            jsonObject1.addProperty("x", entry.column());
                            jsonObject1.addProperty("y", entry.row());
                            jsonObject1.addProperty("w", entry.rotated() ? entry.size().height() : entry.size().width());
                            jsonObject1.addProperty("h", entry.rotated() ? entry.size().width() : entry.size().height());
                            jsonObject1.addProperty("stack", KitUtil.entry(-1, itemStack1).nbt);
                            jsonArray.add(jsonObject1);
                        }
                    }
                }
            }
        }
    }

    /** Actual worn item, never the projected warehouse purchase. */
    public static ItemStack worn(ServerPlayer player) {
        return FieldPacks.startupCurrent(player).m_41777_();
    }

    public static boolean canWear(ItemStack stack) {
        int capacity = FieldPacks.capacity(stack);
        return (capacity == 27 || capacity == 36) && stack.m_41613_() == 1
            && PackGridSession.readable(stack,capacity/9);
    }

    /** Commit the worn identity with the same persisted root as the prepared
     * equipment transaction. No nested contents are reserialized separately. */
    public static boolean replaceActual(ServerPlayer player, CompoundTag expected,
            ItemStack replacement, CompoundTag before, CompoundTag next) {
        final String rootKey="PlayerPersisted", wornKey="ShooterModeWornPack";
        FieldPacks.Worn worn = FieldPacks.state(player);
        ItemStack old = worn.worn;
        CompoundTag oldTag = old.m_41619_() ? new CompoundTag() : old.m_41739_(new CompoundTag());
        if (!expected.equals(oldTag) || !before.m_128469_(wornKey).equals(expected)
                || !before.equals(player.getPersistentData().m_128469_(rootKey))
                || (!replacement.m_41619_() && !canWear(replacement))) return false;
        CompoundTag candidate = next.m_6426_();
        ItemStack copy = replacement.m_41777_();
        if (replacement.m_41619_()) candidate.m_128473_(wornKey);
        else {
            CompoundTag exact = replacement.m_41739_(new CompoundTag());
            if (!exact.equals(copy.m_41739_(new CompoundTag()))) return false;
            candidate.m_128365_(wornKey,exact);
        }
        boolean committed=false;
        try {
            worn.worn=copy;
            player.getPersistentData().m_128365_(rootKey,candidate);
            committed=candidate.equals(player.getPersistentData().m_128469_(rootKey));
            return committed;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed) {
                worn.worn=old;
                player.getPersistentData().m_128365_(rootKey,before.m_6426_());
            }
        }
    }

    public static StartupPack.Plan prepare(ServerPlayer serverPlayer, ItemStack itemStack, List<ItemStack> list) {
        if (list != null && list.size() <= 36) {
            ItemStack itemStack1 = FieldPacks.startupCurrent(serverPlayer);
            boolean bl = itemStack != null && !itemStack.m_41619_();
            if (!bl && list.isEmpty()) {
                return NOOP;
            } else if (bl && !itemStack1.m_41619_()) {
                return null;
            } else {
                ItemStack itemStack2 = bl ? itemStack : itemStack1;
                int i = FieldPacks.capacity(itemStack2);
                if ((i == 27 || i == 36) && itemStack2.m_41613_() == 1) {
                    ItemStack itemStack3 = itemStack2.m_41777_();
                    int j = i / 9;
                    PackGridSession packGridSession = PackGridSession.open(itemStack3, j, () -> true, () -> {}, GridPackMenu::size).orElse(null);
                    if (packGridSession == null) {
                        return null;
                    } else {
                        NonNullList nonNullList = NonNullList.m_122780_(i, ItemStack.f_41583_);
                        var arrayList = new ArrayList<>(packGridSession.entries());
                        HashMap hashMap = new HashMap();

                        for (PackGridRules.Entry entry : arrayList) {
                            int k = index(entry.id(), i);
                            if (k < 0) {
                                return null;
                            }

                            ItemStack itemStack4 = packGridSession.item(k);
                            if (itemStack4.m_41619_()) {
                                return null;
                            }

                            nonNullList.set(k, itemStack4);
                            hashMap.put(k, GridPackMenu.size(itemStack4));
                        }

                        for (ItemStack itemStack5 : list) {
                            if (itemStack5 == null
                                || itemStack5.m_41619_()
                                || itemStack5.m_41613_() > itemStack5.m_41741_()
                                || !FieldPacks.nestable(itemStack5)) {
                                return null;
                            }

                            int l = 0;

                            while (l < i && !((ItemStack)nonNullList.get(l)).m_41619_()) {
                                l++;
                            }

                            if (l >= i) {
                                return null;
                            }

                            PackGridRules.Size size = GridPackMenu.size(itemStack5);
                            UUID uUID = PackGridLayout.id(l);
                            Optional optional = PackGridRules.find(j, arrayList, uUID, size, false);
                            if (optional.isEmpty()) {
                                optional = PackGridRules.find(j, arrayList, uUID, size, true);
                            }

                            if (optional.isEmpty()) {
                                return null;
                            }

                            arrayList.add((PackGridRules.Entry)optional.get());
                            hashMap.put(l, size);
                            nonNullList.set(l, itemStack5.m_41777_());
                        }

                        if (!list.isEmpty()) {
                            CompoundTag compoundTag = itemStack3.m_41737_("ShooterFieldPackItems");
                            CompoundTag compoundTag1 = ContainerHelper.m_18976_(
                                compoundTag == null ? new CompoundTag() : compoundTag.m_6426_(), nonNullList, true
                            );
                            Optional optional1 = PackGridLayout.write(j, compoundTag1, hashMap, arrayList);
                            if (optional1.isEmpty()) {
                                return null;
                            }

                            itemStack3.m_41700_("ShooterFieldPackItems", (Tag)optional1.get());
                        }

                        return new StartupPack.Plan(itemStack1, itemStack3, itemStack1.m_41739_(new CompoundTag()));
                    }
                } else {
                    return null;
                }
            }
        } else {
            return null;
        }
    }

    public static void preview(ServerPlayer serverPlayer, StartupPack.Plan plan, JsonObject jsonObject) {
        BoardTransfer.describe(serverPlayer, jsonObject, plan == NOOP ? FieldPacks.startupCurrent(serverPlayer) : plan.replacement);
    }

    public static StartupPack.Plan prepareExact(ServerPlayer serverPlayer, ItemStack itemStack, List<StartupPack.Placement> list) {
        if (list.size() > 36) {
            return null;
        } else if (list.isEmpty()) {
            return prepare(serverPlayer, itemStack, List.of());
        } else if (list.stream().allMatch(placement1 -> placement1.cell() < 0)) {
            return prepare(serverPlayer, itemStack, list.stream().map(StartupPack.Placement::item).toList());
        } else {
            ItemStack itemStack1 = FieldPacks.startupCurrent(serverPlayer);
            if (!itemStack.m_41619_() && !itemStack1.m_41619_()) {
                return null;
            } else {
                ItemStack itemStack2 = itemStack.m_41619_() ? itemStack1 : itemStack;
                int i = FieldPacks.capacity(itemStack2);
                if ((i == 27 || i == 36) && itemStack2.m_41613_() == 1) {
                    ItemStack itemStack3 = itemStack2.m_41777_();
                    PackGridSession packGridSession = PackGridSession.open(itemStack3, i / 9, () -> true, () -> {}, GridPackMenu::size).orElse(null);
                    if (packGridSession == null) {
                        return null;
                    } else {
                        Inventory inventory = new Inventory(serverPlayer);

                        for (StartupPack.Placement placement : list) {
                            int j = placement.cell();
                            if (j < 0 || j >= i) {
                                return null;
                            }

                            inventory.m_6836_(0, placement.item().m_41777_());
                            if (!packGridSession.deposit(inventory, 0, j % 9, j / 9, placement.rotate())) {
                                return null;
                            }
                        }

                        return new StartupPack.Plan(itemStack1, itemStack3, itemStack1.m_41739_(new CompoundTag()));
                    }
                } else {
                    return null;
                }
            }
        }
    }

    private static int index(UUID uUID, int i) {
        long l = uUID.getLeastSignificantBits();
        return uUID.getMostSignificantBits() == 0L && l >= 1L && l <= i ? (int)l - 1 : -1;
    }

    public static boolean valid(ServerPlayer serverPlayer, StartupPack.Plan plan) {
        if (plan == null) {
            return false;
        } else if (plan == NOOP) {
            return true;
        } else {
            ItemStack itemStack = FieldPacks.startupCurrent(serverPlayer);
            return itemStack == plan.expected && plan.snapshot.equals(itemStack.m_41739_(new CompoundTag()));
        }
    }

    /** Atomically commit a prepared pack and its already-staged owner root, or roll back.
     * For an empty pack plan, retain the root exactly when nothing changed. */
    public static boolean commitPrepared(ServerPlayer player, Plan plan, CompoundTag before, CompoundTag next) {
        if (!valid(player, plan) || !before.equals(player.getPersistentData().m_128469_("PlayerPersisted"))) return false;
        if (plan != NOOP) {
            CompoundTag expected = plan.expected.m_41619_() ? new CompoundTag() : plan.snapshot;
            return replaceActual(player, expected, plan.replacement, before, next);
        }
        if (before.equals(next)) return true;
        CompoundTag data = player.getPersistentData();
        boolean committed = false;
        try {
            data.m_128365_("PlayerPersisted", next);
            committed = next.equals(data.m_128469_("PlayerPersisted"));
            return committed;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed) data.m_128365_("PlayerPersisted", before.m_6426_());
        }
    }

    public static boolean apply(ServerPlayer serverPlayer, StartupPack.Plan plan) {
        return !valid(serverPlayer, plan) ? false : plan == NOOP || FieldPacks.startupSwap(serverPlayer, plan.expected, plan.replacement);
    }

    public record Placement(ItemStack item, int cell, boolean rotate) {
    }

    public static final class Plan {
        private final ItemStack expected;
        private final ItemStack replacement;
        private final CompoundTag snapshot;

        private Plan(ItemStack itemStack, ItemStack itemStack1, CompoundTag compoundTag) {
            this.expected = itemStack;
            this.replacement = itemStack1;
            this.snapshot = compoundTag;
        }
    }
}
