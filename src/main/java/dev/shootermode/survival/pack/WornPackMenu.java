package dev.shootermode.survival.pack;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class WornPackMenu extends ChestMenu {
    static final String CONTENTS = "ShooterFieldPackItems";

    static void open(ServerPlayer serverPlayer, ItemStack itemStack, int i, BooleanSupplier booleanSupplier, Runnable runnable) {
        if (supportedCapacity(i)
            && !itemStack.m_41619_()
            && serverPlayer.f_36096_ == serverPlayer.f_36095_
            && serverPlayer.m_6084_()
            && booleanSupplier.getAsBoolean()) {
            serverPlayer.m_5893_(
                new SimpleMenuProvider(
                    (k, inventory, player) -> new WornPackMenu(k, inventory, new WornPackMenu.Contents(itemStack, i, booleanSupplier, runnable), i / 9),
                    itemStack.m_41786_()
                )
            );
        }
    }

    private WornPackMenu(int i, Inventory inventory, WornPackMenu.Contents contents, int j) {
        super(j == 3 ? MenuType.f_39959_ : MenuType.f_39960_, i, inventory, contents, j);
    }

    static boolean supportedCapacity(int i) {
        return i == 27 || i == 36;
    }

    @Override
    protected Slot m_38897_(Slot slot) {
        return slot.f_40218_ instanceof WornPackMenu.Contents contents ? super.m_38897_(new Slot(contents, slot.m_150661_(), slot.f_40220_, slot.f_40221_) {
            @Override
            public boolean m_5857_(ItemStack itemStack) {
                return contents.canInsert(itemStack);
            }
        }) : super.m_38897_(slot);
    }

    @Override
    public ItemStack m_7648_(Player player, int i) {
        if (this.m_6875_(player) && i >= 0 && i < this.f_38839_.size()) {
            return i >= this.m_39265_() * 9 && !FieldPacks.nestable(this.m_38853_(i).m_7993_()) ? ItemStack.f_41583_ : super.m_7648_(player, i);
        } else {
            return ItemStack.f_41583_;
        }
    }

    @Override
    public void m_150399_(int i, int j, ClickType clickType, Player player) {
        if (this.m_6875_(player)) {
            if (clickType != ClickType.PICKUP || i < 0 || i >= this.m_39265_() * 9 || this.m_142621_().m_41619_() || FieldPacks.nestable(this.m_142621_())) {
                super.m_150399_(i, j, clickType, player);
            }
        }
    }

    static final class Contents implements Container {
        private final NonNullList<ItemStack> items;
        private final ItemStack pack;
        private final BooleanSupplier stillEquipped;
        private final Runnable markDirty;
        private boolean closed;

        Contents(ItemStack itemStack, int i, BooleanSupplier booleanSupplier, Runnable runnable) {
            if (!WornPackMenu.supportedCapacity(i)) {
                throw new IllegalArgumentException("Invalid field pack capacity");
            } else {
                this.pack = Objects.requireNonNull(itemStack);
                this.stillEquipped = Objects.requireNonNull(booleanSupplier);
                this.markDirty = Objects.requireNonNull(runnable);
                this.items = NonNullList.m_122780_(i, ItemStack.f_41583_);
                CompoundTag compoundTag = itemStack.m_41737_("ShooterFieldPackItems");
                if (compoundTag != null) {
                    ContainerHelper.m_18980_(compoundTag, this.items);
                }
            }
        }

        private boolean valid() {
            return !this.closed && this.stillEquipped.getAsBoolean();
        }

        boolean canInsert(ItemStack itemStack) {
            return this.valid() && FieldPacks.nestable(itemStack);
        }

        @Override
        public int m_6643_() {
            return this.items.size();
        }

        @Override
        public boolean m_7983_() {
            return this.items.stream().allMatch(ItemStack::m_41619_);
        }

        @Override
        public ItemStack m_8020_(int i) {
            return this.valid() ? this.items.get(i) : ItemStack.f_41583_;
        }

        @Override
        public ItemStack m_7407_(int i, int j) {
            if (!this.valid()) {
                return ItemStack.f_41583_;
            } else {
                ItemStack itemStack = ContainerHelper.m_18969_(this.items, i, j);
                if (!itemStack.m_41619_()) {
                    this.m_6596_();
                }

                return itemStack;
            }
        }

        @Override
        public ItemStack m_8016_(int i) {
            if (!this.valid()) {
                return ItemStack.f_41583_;
            } else {
                ItemStack itemStack = ContainerHelper.m_18966_(this.items, i);
                if (!itemStack.m_41619_()) {
                    this.m_6596_();
                }

                return itemStack;
            }
        }

        @Override
        public void m_6836_(int i, ItemStack itemStack) {
            if (this.valid() && (itemStack.m_41619_() || this.canInsert(itemStack))) {
                this.items.set(i, itemStack);
                this.m_6596_();
            }
        }

        @Override
        public void m_6596_() {
            if (this.valid()) {
                if (this.m_7983_()) {
                    if (this.pack.m_41737_("ShooterFieldPackItems") == null) {
                        return;
                    }

                    this.pack.m_41749_("ShooterFieldPackItems");
                } else {
                    CompoundTag compoundTag = this.pack.m_41737_("ShooterFieldPackItems");
                    CompoundTag compoundTag1 = ContainerHelper.m_18973_(compoundTag == null ? new CompoundTag() : compoundTag.m_6426_(), this.items);
                    if (compoundTag1.equals(compoundTag)) {
                        return;
                    }

                    compoundTag1.m_128473_("GridLayoutV1");
                    this.pack.m_41700_("ShooterFieldPackItems", compoundTag1);
                }

                this.markDirty.run();
            }
        }

        @Override
        public boolean m_6542_(Player player) {
            return this.valid() && player.m_6084_();
        }

        @Override
        public void m_5785_(Player player) {
            this.closed = true;
        }

        @Override
        public void m_6211_() {
            if (this.valid()) {
                this.items.clear();
                this.m_6596_();
            }
        }
    }
}
