package dev.shootermode.survival.pack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class PackGridSession {
    private final ItemStack pack;
    private final int rows;
    private final BooleanSupplier active;
    private final Runnable dirty;
    private final Function<ItemStack, PackGridRules.Size> sizeOf;
    private CompoundTag revision;
    private NonNullList<ItemStack> items;
    private List<PackGridRules.Entry> layout;
    private boolean closed;

    static Optional<PackGridSession> open(
        ItemStack itemStack, int i, BooleanSupplier booleanSupplier, Runnable runnable, Function<ItemStack, PackGridRules.Size> function
    ) {
        if (!itemStack.m_41619_() && (i == 3 || i == 4) && booleanSupplier.getAsBoolean()) {
            CompoundTag compoundTag = itemStack.m_41737_("ShooterFieldPackItems");
            CompoundTag compoundTag1 = compoundTag == null ? new CompoundTag() : compoundTag.m_6426_();
            NonNullList nonNullList = NonNullList.m_122780_(i * 9, ItemStack.f_41583_);
            if (!readItems(compoundTag1, nonNullList)) {
                return Optional.empty();
            } else {
                HashMap hashMap = sizes(nonNullList, function);
                Optional optional = compoundTag1.m_128441_("GridLayoutV1") ? PackGridLayout.read(i, compoundTag1, hashMap) : PackGridLayout.migrate(i, hashMap);
                return optional.map(
                    list -> new PackGridSession(itemStack, i, booleanSupplier, runnable, function, compoundTag1, nonNullList, (List<PackGridRules.Entry>)list)
                );
            }
        } else {
            return Optional.empty();
        }
    }

    private PackGridSession(
        ItemStack itemStack,
        int i,
        BooleanSupplier booleanSupplier,
        Runnable runnable,
        Function<ItemStack, PackGridRules.Size> function,
        CompoundTag compoundTag,
        NonNullList<ItemStack> nonNullList,
        List<PackGridRules.Entry> list
    ) {
        this.pack = itemStack;
        this.rows = i;
        this.active = booleanSupplier;
        this.dirty = runnable;
        this.sizeOf = function;
        this.revision = compoundTag;
        this.items = nonNullList;
        this.layout = list;
    }

    static boolean readable(ItemStack itemStack, int i) {
        if (i != 3 && i != 4) {
            return false;
        } else {
            CompoundTag compoundTag = itemStack.m_41737_("ShooterFieldPackItems");
            return compoundTag == null || readItems(compoundTag, NonNullList.m_122780_(i * 9, ItemStack.f_41583_));
        }
    }

    private static boolean readItems(CompoundTag compoundTag, NonNullList<ItemStack> nonNullList) {
        if (compoundTag.m_128441_("Items") && !(compoundTag.m_128423_("Items") instanceof ListTag)) {
            return false;
        } else if (!(compoundTag.m_128423_("Items") instanceof ListTag listTag)) {
            return true;
        } else if (listTag.size() > nonNullList.size()) {
            return false;
        } else {
            boolean[] bl = new boolean[nonNullList.size()];

            for (Tag tag : listTag) {
                if (tag instanceof CompoundTag compoundTag1 && compoundTag1.m_128425_("Slot", 1)) {
                    int i = Byte.toUnsignedInt(compoundTag1.m_128445_("Slot"));
                    if (i < nonNullList.size() && !bl[i]) {
                        bl[i] = true;
                        continue;
                    }

                    return false;
                }

                return false;
            }

            ContainerHelper.m_18980_(compoundTag, nonNullList);

            for (int j = 0; j < bl.length; j++) {
                if (bl[j] && ((ItemStack)nonNullList.get(j)).m_41619_()) {
                    return false;
                }
            }

            return true;
        }
    }

    private static HashMap<Integer, PackGridRules.Size> sizes(List<ItemStack> list, Function<ItemStack, PackGridRules.Size> function) {
        HashMap hashMap = new HashMap();

        for (int i = 0; i < list.size(); i++) {
            if (!((ItemStack)list.get(i)).m_41619_()) {
                hashMap.put(i, (PackGridRules.Size)function.apply((ItemStack)list.get(i)));
            }
        }

        return hashMap;
    }

    boolean live() {
        CompoundTag compoundTag = this.pack.m_41737_("ShooterFieldPackItems");
        return !this.closed && this.active.getAsBoolean() && (compoundTag == null ? this.revision.m_128456_() : this.revision.equals(compoundTag));
    }

    void close() {
        this.closed = true;
    }

    List<PackGridRules.Entry> entries() {
        return this.layout;
    }

    ItemStack item(int i) {
        return this.validSlot(i) ? this.items.get(i).m_41777_() : ItemStack.f_41583_;
    }

    private boolean validSlot(int i) {
        return i >= 0 && i < this.items.size();
    }

    boolean move(int i, int j, int k, boolean bl) {
        boolean bl1 = this.live()
            && this.validSlot(i)
            && PackGridRules.move(this.rows, this.layout, PackGridLayout.id(i), j, k, bl)
                .map(list -> this.commit(this.items, (List<PackGridRules.Entry>)list))
                .orElse(false);
        if (bl1) {
            this.dirty.run();
        }

        return bl1;
    }

    boolean deposit(Inventory inventory, int i, int j, int k, boolean bl) {
        if (this.live() && i >= 0 && i < 36) {
            ItemStack itemStack = inventory.m_8020_(i);
            if (!itemStack.m_41619_() && itemStack.m_41613_() <= itemStack.m_41741_() && FieldPacks.nestable(itemStack)) {
                int l = -1;

                for (int m = 0; m < this.items.size(); m++) {
                    if (this.items.get(m).m_41619_()) {
                        l = m;
                        break;
                    }
                }

                if (l < 0) {
                    return false;
                } else {
                    ArrayList arrayList = new ArrayList<>(this.layout);
                    arrayList.add(new PackGridRules.Entry(PackGridLayout.id(l), j, k, this.sizeOf.apply(itemStack), bl));
                    NonNullList nonNullList = this.copyItems();
                    nonNullList.set(l, itemStack.m_41777_());
                    if (!this.commit(nonNullList, arrayList)) {
                        return false;
                    } else {
                        inventory.m_6836_(i, ItemStack.f_41583_);
                        inventory.m_6596_();
                        this.dirty.run();
                        return true;
                    }
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    boolean withdraw(Inventory inventory, int i, int j) {
        if (this.live() && this.validSlot(i) && j >= 0 && j < 36 && inventory.m_8020_(j).m_41619_() && !this.items.get(i).m_41619_()) {
            ItemStack itemStack = this.items.get(i);
            NonNullList nonNullList = this.copyItems();
            nonNullList.set(i, ItemStack.f_41583_);
            List list = this.layout.stream().filter(entry -> !entry.id().equals(PackGridLayout.id(i))).toList();
            if (!this.commit(nonNullList, list)) {
                return false;
            } else {
                inventory.m_6836_(j, itemStack);
                inventory.m_6596_();
                this.dirty.run();
                return true;
            }
        } else {
            return false;
        }
    }

    private NonNullList<ItemStack> copyItems() {
        NonNullList nonNullList = NonNullList.m_122780_(this.items.size(), ItemStack.f_41583_);

        for (int i = 0; i < this.items.size(); i++) {
            nonNullList.set(i, this.items.get(i));
        }

        return nonNullList;
    }

    private boolean commit(NonNullList<ItemStack> nonNullList, List<PackGridRules.Entry> list) {
        if (!this.live()) {
            return false;
        } else {
            CompoundTag compoundTag = ContainerHelper.m_18976_(this.revision.m_6426_(), nonNullList, true);
            Optional optional = PackGridLayout.write(this.rows, compoundTag, sizes(nonNullList, this.sizeOf), list);
            if (optional.isEmpty()) {
                return false;
            } else {
                this.revision = (CompoundTag)optional.get();
                this.pack.m_41700_("ShooterFieldPackItems", this.revision.m_6426_());
                this.items = nonNullList;
                this.layout = List.copyOf(list);
                return true;
            }
        }
    }
}
