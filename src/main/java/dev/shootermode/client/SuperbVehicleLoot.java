package dev.shootermode.client;

import com.atsuishio.superbwarfare.client.screens.VehicleScreen;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleContainerType;
import com.atsuishio.superbwarfare.menu.VehicleMenu;
import java.lang.reflect.Field;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class SuperbVehicleLoot extends VehicleScreen {
    private static final int DARK = -233497833;
    private static final int PANEL = -232773857;
    private static final int MUTED = -4274505;
    private static final int BORDER = -10984878;
    private static final int AMBER = -614066;
    private static final int TEXT = -987416;
    private static final int POCKET_EDGE = -7698320;
    private static final int CARGO_EDGE = -10918307;
    private static final EquipmentSlot[] WORN = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Field SX = coord("f_40220_", "x");
    private static final Field SY = coord("f_40221_", "y");
    private final int rows;
    private final int cols;
    private final int cargoSlots;
    private final int upgrade;
    private final int defaultW;
    private final int defaultH;
    private final Component name;
    private final Slot[] identities;
    private final int[] rawX;
    private final int[] rawY;
    private VehicleLootLayout layout;
    private boolean projecting;

    static Screen create(Screen screen) throws ReflectiveOperationException {
        Minecraft minecraft = Minecraft.m_91087_();
        if (minecraft != null && minecraft.f_91074_ != null && SX != null && SY != null) {
            if (((AbstractContainerScreen)screen).m_6262_() instanceof VehicleMenu vehicleMenu && vehicleMenu.getClass() == VehicleMenu.class) {
                int j = vehicleMenu.getContainerRows();
                int i = vehicleMenu.getContainerCols();
                VehicleContainerType vehicleContainerType = kind(j, i);
                if (vehicleContainerType != null
                    && VehicleLootLayout.find(minecraft.m_91268_().m_85445_(), minecraft.m_91268_().m_85446_(), j, i, vehicleMenu.hasUpgradeSlots()) != null) {
                    Inventory inventory = minecraft.f_91074_.m_150109_();
                    if (!matchesFactory(vehicleMenu, inventory, j, i)) {
                        return null;
                    } else {
                        SX.setInt(vehicleMenu.f_38839_.get(0), ((Slot)vehicleMenu.f_38839_.get(0)).f_40220_);
                        SY.setInt(vehicleMenu.f_38839_.get(0), ((Slot)vehicleMenu.f_38839_.get(0)).f_40221_);
                        return new SuperbVehicleLoot(vehicleMenu, inventory, screen.m_96636_(), vehicleContainerType);
                    }
                } else {
                    return null;
                }
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    static VehicleContainerType kind(int i, int j) {
        if (j == 9) {
            if (i == 1) {
                return VehicleContainerType.MINI;
            }

            if (i == 3) {
                return VehicleContainerType.SMALL;
            }

            if (i == 6) {
                return VehicleContainerType.MEDIUM;
            }
        }

        if (i == 6 && j == 13) {
            return VehicleContainerType.LARGE;
        } else {
            return i == 6 && j == 17 ? VehicleContainerType.HUGE : null;
        }
    }

    static boolean matchesFactory(VehicleMenu vehicleMenu, Inventory inventory, int i, int j) {
        int k = i * j;
        int l = vehicleMenu.hasUpgradeSlots() ? 3 : 0;
        if (vehicleMenu.f_38839_.size() != k + l + 36) {
            return false;
        } else {
            int m = (j - 9) / 2 * 18;
            int n = 104 + (i - 4) * 18;

            for (int o = 0; o < k + l + 36; o++) {
                Slot slot = (Slot)vehicleMenu.f_38839_.get(o);
                if (slot == null) {
                    return false;
                }

                int p;
                int q;
                if (o < k) {
                    p = 16 + o % j * 18;
                    q = 18 + o / j * 18;
                } else if (o < k + l) {
                    p = m - 4;
                    q = n + 18 * (o - k);
                } else {
                    int r = o - k - l;
                    p = 16 + r % 9 * 18 + m;
                    q = r < 27 ? n + r / 9 * 18 : 162 + (i - 4) * 18;
                    if (slot.f_40218_ != inventory) {
                        return false;
                    }
                }

                if (slot.f_40220_ != p || slot.f_40221_ != q) {
                    return false;
                }
            }

            return true;
        }
    }

    private SuperbVehicleLoot(VehicleMenu vehicleMenu, Inventory inventory, Component component, VehicleContainerType vehicleContainerType) {
        super(vehicleMenu, inventory, component, vehicleContainerType);
        this.name = component;
        this.rows = vehicleMenu.getContainerRows();
        this.cols = vehicleMenu.getContainerCols();
        this.cargoSlots = this.rows * this.cols;
        this.upgrade = vehicleMenu.hasUpgradeSlots() ? 3 : 0;
        this.defaultW = this.f_97726_;
        this.defaultH = this.f_97727_;
        this.identities = vehicleMenu.f_38839_.toArray(Slot[]::new);
        this.rawX = new int[this.identities.length];
        this.rawY = new int[this.identities.length];

        for (int i = 0; i < this.identities.length; i++) {
            this.rawX[i] = this.identities[i].f_40220_;
            this.rawY[i] = this.identities[i].f_40221_;
        }
    }

    protected void m_7856_() {
        super.m_7856_();
        this.layout = VehicleLootLayout.find(this.f_96543_, this.f_96544_, this.rows, this.cols, this.upgrade != 0);
        this.origin(this.layout);
    }

    private void origin(VehicleLootLayout vehicleLootLayout) {
        this.f_97726_ = vehicleLootLayout == null ? this.defaultW : vehicleLootLayout.width;
        this.f_97727_ = vehicleLootLayout == null ? this.defaultH : vehicleLootLayout.height;
        this.f_97735_ = (this.f_96543_ - this.f_97726_) / 2;
        this.f_97736_ = (this.f_96544_ - this.f_97727_) / 2;
    }

    private boolean intact() {
        NonNullList nonNullList = ((VehicleMenu)this.f_97732_).f_38839_;
        if (nonNullList.size() != this.identities.length) {
            return false;
        } else {
            for (int i = 0; i < this.identities.length; i++) {
                Slot slot = (Slot)nonNullList.get(i);
                if (slot != this.identities[i] || slot.f_40220_ != this.rawX[i] || slot.f_40221_ != this.rawY[i]) {
                    return false;
                }
            }

            return true;
        }
    }

    private static Field coord(String... strings) {
        for (String string : strings) {
            try {
                Field field = Slot.class.getField(string);
                if (field.getType() == int.class && field.trySetAccessible()) {
                    return field;
                }
            } catch (RuntimeException | ReflectiveOperationException reflectiveOperationException) {
            }
        }

        return null;
    }

    private <T> T project(Supplier<T> supplier) {
        if (this.projecting || this.layout == null) {
            return (T)supplier.get();
        } else if (!this.intact()) {
            this.layout = null;
            this.origin(null);
            return (T)supplier.get();
        } else {
            int i = 0;

            try {
                try {
                    for (int j = 0; j < this.identities.length; j++) {
                        i = j + 1;
                        SX.setInt(this.identities[j], this.layout.x[j]);
                        SY.setInt(this.identities[j], this.layout.y[j]);
                    }
                } catch (RuntimeException | ReflectiveOperationException reflectiveOperationException) {
                    this.restore(i);
                    i = 0;
                    this.layout = null;
                    this.origin(null);
                    return (T)supplier.get();
                }

                this.projecting = true;
                return (T)supplier.get();
            } finally {
                this.projecting = false;
                this.restore(i);
            }
        }
    }

    private void restore(int i) {
        for (int j = 0; j < i; j++) {
            try {
                SX.setInt(this.identities[j], this.rawX[j]);
                SY.setInt(this.identities[j], this.rawY[j]);
            } catch (IllegalAccessException illegalAccessException) {
                throw new IllegalStateException("Vehicle slot coordinate restoration", illegalAccessException);
            }
        }
    }

    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.project(() -> {
            super.m_88315_(guiGraphics, i, j, f);
            return null;
        });
    }

    public boolean m_6375_(double d, double e, int i) {
        return this.project(() -> super.m_6375_(d, e, i));
    }

    public boolean m_6348_(double d, double e, int i) {
        return this.project(() -> super.m_6348_(d, e, i));
    }

    public boolean m_7979_(double d, double e, int i, double f, double g) {
        return this.project(() -> super.m_7979_(d, e, i, f, g));
    }

    public boolean m_7933_(int i, int j, int k) {
        return this.project(() -> super.m_7933_(i, j, k));
    }

    protected void m_280003_(GuiGraphics guiGraphics, int i, int j) {
        if (!this.projecting) {
            super.m_280003_(guiGraphics, i, j);
        }
    }

    protected void m_7286_(GuiGraphics guiGraphics, float f, int i, int j) {
        if (!this.projecting) {
            super.m_7286_(guiGraphics, f, i, j);
        } else {
            int k = this.f_97735_;
            int l = this.f_97736_;
            TerminalUi.panel(guiGraphics, k, l, this.layout.width, this.layout.height, -233497833, -10984878);
            TerminalUi.panel(guiGraphics, k + 5, l + 4, this.layout.width - 10, 15, -232773857, -10984878);
            guiGraphics.m_280509_(k + 7, l + 6, k + 9, l + 17, -614066);
            TerminalUi.label(guiGraphics, this.f_96547_, "СНАРЯЖЕНИЕ  /  ТРАНСПОРТ", k + 13, l + 7, this.layout.width - 24, -987416);
            TerminalUi.panel(
                guiGraphics, k + this.layout.player.x(), l + this.layout.player.y(), this.layout.player.w(), this.layout.player.h(), -233497833, -10984878
            );
            this.section(guiGraphics, this.layout.pockets, "КАРМАНЫ", -7698320);
            this.section(guiGraphics, this.layout.rig, this.layout.rig.w() < 68 ? "РАЗГР." : "РАЗГРУЗКА", -7698320);
            this.section(guiGraphics, this.layout.stow, "ГРУЗ", -10918307);
            this.section(guiGraphics, this.layout.quick, "БЫСТРЫЕ СЛОТЫ", -10984878);
            this.gear(guiGraphics, k, l);
            this.region(guiGraphics, this.layout.cargo, "ОТСЕК  /  " + this.name.getString());
            if (this.upgrade > 0) {
                TerminalUi.label(
                    guiGraphics, this.f_96547_, "МОДУЛИ", k + this.layout.cargo.x() + 6, l + this.layout.moduleY, this.layout.cargo.w() - 12, -614066
                );
            }

            int m = this.f_96541_ != null && this.f_96541_.f_91074_ != null ? this.f_96541_.f_91074_.m_150109_().f_35977_ : -1;

            for (int n = 0; n < this.identities.length; n++) {
                Slot slot = this.identities[n];
                if (slot.m_6659_()) {
                    int o = k + this.layout.x[n];
                    int p = l + this.layout.y[n];
                    int q = n - this.cargoSlots - this.upgrade;
                    boolean bl = n >= this.cargoSlots && n < this.cargoSlots + this.upgrade || n == this.cargoSlots + this.upgrade + 27 + m && m >= 0;
                    int r = bl ? -614066 : (q >= 0 && q < 12 ? -7698320 : (q >= 12 && q < 27 ? -10918307 : -10984878));
                    guiGraphics.m_280509_(o - 1, p - 1, o + 17, p + 17, r);
                    guiGraphics.m_280509_(o, p, o + 16, p + 16, -15327976);
                }
            }
        }
    }

    private void section(GuiGraphics guiGraphics, VehicleLootLayout.Box box, String string, int i) {
        int j = this.f_97735_ + box.x();
        int k = this.f_97736_ + box.y();
        TerminalUi.panel(guiGraphics, j, k, box.w(), box.h(), -232773857, i);
        TerminalUi.label(guiGraphics, this.f_96547_, string, j + 3, k + 1, box.w() - 6, -4274505);
    }

    private void gear(GuiGraphics guiGraphics, int i, int j) {
        VehicleLootLayout.Box box = this.layout.gear;
        int k = i + box.x();
        int l = j + box.y();
        TerminalUi.panel(guiGraphics, k, l, box.w(), box.h(), -232773857, -10984878);
        LocalPlayer localPlayer = this.f_96541_ == null ? null : this.f_96541_.f_91074_;
        int m = this.f_96541_ == null ? 0 : FieldUiState.packSlots(this.f_96541_);
        boolean bl = box.w() >= 129;
        String string = bl ? "РЮКЗАК " + (m > 0 ? m : "—") : (m > 0 ? "Р " + m : "Р —");
        int n = bl ? 58 : 30;
        TerminalUi.label(guiGraphics, this.f_96547_, bl ? "ЭКИПИРОВКА" : "ОБЗОР", k + 3, l + 1, box.w() - n - 7, -4274505);
        TerminalUi.label(guiGraphics, this.f_96547_, string, k + box.w() - n, l + 1, n - 3, -4274505);
        if (localPlayer != null) {
            for (int o = 0; o < 5; o++) {
                int p = k + 2 + o * this.layout.cell;
                int q = l + 10;
                guiGraphics.m_280509_(p - 1, q - 1, p + 17, q + 17, -12891327);
                guiGraphics.m_280509_(p, q, p + 16, q + 16, -15394025);
                ItemStack itemStack = o < 4 ? localPlayer.m_6844_(WORN[o]) : localPlayer.m_21206_();
                if (!itemStack.m_41619_()) {
                    guiGraphics.m_280480_(itemStack, p, q);
                }
            }
        }
    }

    private void region(GuiGraphics guiGraphics, VehicleLootLayout.Box box, String string) {
        int i = this.f_97735_ + box.x();
        int j = this.f_97736_ + box.y();
        TerminalUi.panel(guiGraphics, i, j, box.w(), box.h(), -232773857, -10984878);
        TerminalUi.label(guiGraphics, this.f_96547_, string, i + 6, j + 5, box.w() - 12, -4274505);
    }
}
