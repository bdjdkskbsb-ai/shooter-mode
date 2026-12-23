package dev.shootermode.survival.pack;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public record BoardMenu(int cols, int rows, boolean vehicle) {
    public static final int BAG = 1000;
    public static final int WORN = 1100;
    public static final int ATLAS = 1101;
    public static final int RADIO = 1102;

    public boolean personal() {
        return this.rows == 0;
    }

    public int cargo() {
        return this.cols * this.rows;
    }

    public int slot(int i) {
        if (i < 0 || i > 40) {
            return -1;
        } else if (this.personal()) {
            return i < 9 ? i + 36 : (i < 36 ? i : (i < 40 ? 44 - i : 45));
        } else {
            return i >= 36 ? -1 : this.cargo() + (i < 9 ? i + 27 : i - 9);
        }
    }

    public int raw(int i) {
        if (this.personal()) {
            return i >= 5 && i <= 45 ? (i <= 8 ? 44 - i : (i < 36 ? i : (i < 45 ? i - 36 : 40))) : -1;
        } else {
            int j = i - this.cargo();
            return j >= 0 && j < 36 ? (j < 27 ? j + 9 : j - 27) : -1;
        }
    }

    public boolean movable(int i) {
        return i >= (this.personal() ? 5 : 0) && i < (this.personal() ? 46 : this.cargo() + 36);
    }

    public static boolean pack(int i) {
        return i >= 1000 && i < 1036;
    }

    public static boolean nestable(ItemStack itemStack) {
        return !itemStack.m_41619_() && FieldPacks.nestable(itemStack);
    }

    public static int width(ItemStack itemStack, boolean bl) {
        PackGridRules.Size size = GridPackMenu.size(itemStack);
        return bl ? size.height() : size.width();
    }

    public static int height(ItemStack itemStack, boolean bl) {
        PackGridRules.Size size = GridPackMenu.size(itemStack);
        return bl ? size.width() : size.height();
    }

    public static boolean grid(int i) {
        return i >= 9 && i < 36;
    }

    public static BoardMenu inspect(Player player, AbstractContainerMenu abstractContainerMenu) {
        if (player != null && abstractContainerMenu != null && player.f_36096_ == abstractContainerMenu) {
            Inventory inventory = player.m_150109_();
            int i = abstractContainerMenu.f_38839_.size();
            if (abstractContainerMenu == player.f_36095_ && abstractContainerMenu.getClass() == InventoryMenu.class && i == 46) {
                BoardMenu boardMenu = new BoardMenu(0, 0, false);

                for (int m = 5; m < 46; m++) {
                    Slot slot1 = abstractContainerMenu.m_38853_(m);
                    if (slot1 == null || slot1.f_40218_ != inventory || slot1.m_150661_() != boardMenu.raw(m)) {
                        return null;
                    }
                }

                return boardMenu;
            } else {
                boolean bl = abstractContainerMenu.getClass().getName().equals("com.atsuishio.superbwarfare.menu.VehicleMenu");
                int j = 9;
                int k = (i - 36) / 9;
                if (bl) {
                    try {
                        Class class_ = abstractContainerMenu.getClass();
                        if (!Boolean.FALSE.equals(class_.getMethod("hasUpgradeSlots").invoke(abstractContainerMenu))) {
                            return null;
                        }

                        j = (Integer)class_.getMethod("getContainerCols").invoke(abstractContainerMenu);
                        k = (Integer)class_.getMethod("getContainerRows").invoke(abstractContainerMenu);
                        if ((j != 9 || k != 1 && k != 3 && k != 6) && (j != 13 && j != 17 || k != 6)) {
                            return null;
                        }
                    } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
                        return null;
                    }
                } else if (abstractContainerMenu.getClass() == ShulkerBoxMenu.class) {
                    k = 3;
                } else if (abstractContainerMenu.getClass() == HopperMenu.class) {
                    j = 5;
                    k = 1;
                } else if (abstractContainerMenu.getClass() == DispenserMenu.class) {
                    j = k = 3;
                } else if (abstractContainerMenu.getClass() != ChestMenu.class || k < 1 || k > 6) {
                    return null;
                }

                if (i != j * k + 36) {
                    return null;
                } else {
                    BoardMenu boardMenu1 = new BoardMenu(j, k, bl);
                    if (abstractContainerMenu.m_38853_(0) == null) {
                        return null;
                    } else {
                        Container container = abstractContainerMenu.m_38853_(0).f_40218_;
                        if (container != null && !(container instanceof Inventory) && container.m_6643_() >= j * k) {
                            for (int l = 0; l < i; l++) {
                                Slot slot = abstractContainerMenu.m_38853_(l);
                                Class<? extends Slot> expected = l < boardMenu1.cargo() && abstractContainerMenu.getClass() == ShulkerBoxMenu.class
                                    ? ShulkerBoxSlot.class : Slot.class;
                                if (slot == null || slot.getClass() != expected) {
                                    return null;
                                }

                                if (l < boardMenu1.cargo()) {
                                    if (slot.f_40218_ != container || slot.m_150661_() != l) {
                                        return null;
                                    }
                                } else if (slot.f_40218_ != inventory || slot.m_150661_() != boardMenu1.raw(l)) {
                                    return null;
                                }
                            }

                            return boardMenu1;
                        } else {
                            return null;
                        }
                    }
                }
            }
        } else {
            return null;
        }
    }

    public boolean cargoCell(int slot) {
        return slot >= 0 && slot < cargo();
    }

    public boolean rotates(int slot) {
        return grid(raw(slot)) || cargoCell(slot);
    }

    public static boolean canPlace(Player player, BoardMenu boardMenu, int i, ItemStack itemStack, boolean bl, int j) {
        if (boardMenu.movable(i) && !itemStack.m_41619_()) {
            Slot slot = player.f_36096_.m_38853_(i);
            int k = boardMenu.raw(i);
            if (!slot.m_6659_() || !slot.m_5857_(itemStack) || itemStack.m_41613_() > slot.m_5866_(itemStack)) {
                return false;
            } else {
                if (!FieldLoadout.accepts(k, itemStack) || !slot.m_7993_().m_41619_() && i != j) return false;
                if (boardMenu.cargoCell(i)) {
                    return new CargoGrid(boardMenu, player.f_36096_, j).fits(i, itemStack, bl);
                }
                return !grid(k) || FieldGrid.fits(player.m_150109_(), itemStack, k, bl, boardMenu.raw(j));
            }
        } else {
            return false;
        }
    }
}
