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
import net.minecraft.world.inventory.Slot;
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
    private boolean recovery;

    static Optional<PackGridSession> open(
        ItemStack itemStack, int i, BooleanSupplier booleanSupplier, Runnable runnable, Function<ItemStack, PackGridRules.Size> function
    ) {
        if (!itemStack.m_41619_() && (i == 3 || i == 4) && booleanSupplier.getAsBoolean()) {
            CompoundTag compoundTag = itemStack.m_41737_("ShooterFieldPackItems");
            CompoundTag compoundTag1 = compoundTag == null ? new CompoundTag() : compoundTag.m_6426_();
            NonNullList<ItemStack> nonNullList = NonNullList.m_122780_(i * 9, ItemStack.f_41583_);
            if (!readItems(compoundTag1, nonNullList)) {
                return Optional.empty();
            } else {
                var sizes = sizes(nonNullList, function);
                boolean saved = compoundTag1.m_128441_(PackGridLayout.KEY);
                Optional<List<PackGridRules.Entry>> layout = saved
                    ? PackGridLayout.read(i, compoundTag1, sizes) : PackGridLayout.migrate(i, sizes);
                boolean recovery = false;
                if (layout.isEmpty()) {
                    // Validate the old format first. Never repair corrupt or duplicate entries by guessing.
                    var old = sizes(nonNullList, GridPackMenu::legacySize);
                    if (old.equals(sizes)) return Optional.empty();
                    Optional<List<PackGridRules.Entry>> legacy = saved
                        ? PackGridLayout.read(i, compoundTag1, old) : PackGridLayout.migrate(i, old);
                    if (legacy.isEmpty()) return Optional.empty();
                    layout = PackGridLayout.migrate(i, sizes);
                    if (layout.isEmpty()) {
                        layout = legacy;
                        recovery = true;
                    }
                }
                PackGridSession session = new PackGridSession(itemStack, i, booleanSupplier, runnable, function,
                    compoundTag1, nonNullList, layout.get());
                session.recovery = recovery;
                return Optional.of(session);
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
        boolean bl1 = !recovery && this.live()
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
        if (!recovery && this.live() && i >= 0 && i < 36) {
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
                    nonNullList.set(l, FieldGrid.copyTurn(itemStack, false));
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
        return withdraw(inventory, i, j, false);
    }

    boolean withdraw(Inventory inventory, int i, int j, boolean turned) {
        if (this.live() && this.validSlot(i) && j >= 0 && j < 36 && inventory.m_8020_(j).m_41619_() && !this.items.get(i).m_41619_()) {
            ItemStack itemStack = FieldGrid.copyTurn(this.items.get(i), turned);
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

    /** Only ordinary, compatible one-cell stacks can merge at an occupied anchor. */
    static int mergeAmount(ItemStack source, ItemStack target, int limit) {
        if (source.m_41619_() || target.m_41619_() || source.m_41741_() <= 1
                || source.m_41613_() > source.m_41741_()
                || !GridPackMenu.size(source).equals(new PackGridRules.Size(1, 1))
                || !ItemStack.m_150942_(source, target)) return 0;
        return Math.max(0, Math.min(source.m_41613_(), Math.min(limit, target.m_41741_()) - target.m_41613_()));
    }

    /** Move only the amount the existing destination stack can actually hold. */
    boolean mergeInto(Inventory inventory, int i, Slot to) {
        int dst = to.m_150661_();
        if (!live() || !validSlot(i) || to.f_40218_ != inventory || dst < 0 || dst >= 36
                || !to.m_6659_()) return false;
        ItemStack source = items.get(i), before = to.m_7993_().m_41777_();
        if (!FieldLoadout.accepts(dst, source) || !to.m_5857_(source)
                || BoardMenu.grid(dst) && !FieldGrid.fits(inventory, source, dst, false, dst)) return false;
        int amount = mergeAmount(source, before, to.m_5866_(source));
        if (amount == 0) return false;
        boolean all = amount == source.m_41613_();
        NonNullList<ItemStack> next = copyItems();
        next.set(i, all ? ItemStack.f_41583_ : source.m_255036_(source.m_41613_() - amount));
        List<PackGridRules.Entry> positions = all
            ? layout.stream().filter(entry -> !entry.id().equals(PackGridLayout.id(i))).toList()
            : layout;
        ItemStack after = before.m_255036_(before.m_41613_() + amount);
        boolean committed = false;
        try {
            // Don't debit the bag until the ordinary personal slot accepts the count.
            to.m_269060_(after.m_41777_());
            if (!ItemStack.m_41728_(to.m_7993_(), after) || !commit(next, positions)) return false;
            committed = true;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed && !ItemStack.m_41728_(to.m_7993_(), before)) {
                inventory.m_6836_(dst, before);
                if (!ItemStack.m_41728_(to.m_7993_(), before))
                    throw new IllegalStateException("Storage refused inventory rollback");
            }
        }
        inventory.m_6596_();
        dirty.run();
        return true;
    }

    boolean saleReady() { return !recovery && live(); }

    /** Sale on a detached pack only: preserve the anchor and rotation of a remaining stack. */
    boolean removeForSale(int index, int n) {
        if (recovery || !live() || !validSlot(index) || n < 1) return false;
        ItemStack stack = items.get(index);
        if (stack.m_41619_() || n > stack.m_41613_()) return false;
        NonNullList<ItemStack> next = copyItems();
        boolean all = n == stack.m_41613_();
        next.set(index, all ? ItemStack.f_41583_ : stack.m_255036_(stack.m_41613_() - n));
        List<PackGridRules.Entry> positions = all
            ? layout.stream().filter(entry -> !entry.id().equals(PackGridLayout.id(index))).toList()
            : layout;
        return commit(next, positions);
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
            var target = sizes(nonNullList, sizeOf);
            boolean stillRecovering = false;
            if (recovery) {
                // A full Alpha77 bag remains withdraw-only until the larger models fit.
                var upgraded = PackGridLayout.migrate(rows, target);
                if (upgraded.isPresent()) list = upgraded.get();
                else {
                    target = sizes(nonNullList, GridPackMenu::legacySize);
                    stillRecovering = true;
                }
            }
            Optional<CompoundTag> optional = PackGridLayout.write(this.rows, compoundTag, target, list);
            if (optional.isEmpty()) {
                return false;
            } else {
                this.revision = optional.get();
                this.recovery = stillRecovering;
                this.pack.m_41700_("ShooterFieldPackItems", this.revision.m_6426_());
                this.items = nonNullList;
                this.layout = List.copyOf(list);
                return true;
            }
        }
    }
}
