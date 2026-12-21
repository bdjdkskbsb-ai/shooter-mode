package dev.shootermode.client;

import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.GridPackMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class GridPackScreen extends AbstractContainerScreen<GridPackMenu> {
    private static final int PAPER = -987416;
    private static final int MUTED = -4274505;
    private static final int AMBER = -614066;
    private static final int DARK = -233497833;
    private static final int PANEL = -232773857;
    private static final int LINE = -10984878;
    private static final int POCKET = -7698320;
    private static final int CARGO = -10918307;
    private static final int EMPTY = -15327976;
    private static final int ITEM = -13217724;
    private static final int SELECT = -8363199;
    private static final EquipmentSlot[] WORN = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private int src = -1;
    private int rev = -1;
    private boolean bag;
    private boolean rotate;
    private PackFieldLayout l;

    GridPackScreen(GridPackMenu gridPackMenu, Inventory inventory, Component component) {
        super(gridPackMenu, inventory, component);
        this.fit(PackFieldLayout.choose(gridPackMenu.rows(), 0, 0));
    }

    private void fit(PackFieldLayout packFieldLayout) {
        this.l = packFieldLayout;
        this.f_97726_ = this.l.width;
        this.f_97727_ = this.l.height;
        this.f_97731_ = this.l.height - 84;
    }

    @Override
    protected void m_7856_() {
        this.fit(PackFieldLayout.choose(this.f_97732_.rows(), this.f_96543_, this.f_96544_));
        super.m_7856_();
    }

    private int left() {
        return this.f_97735_;
    }

    private int top() {
        return this.f_97736_;
    }

    private void label(GuiGraphics guiGraphics, String string, int i, int j, int k, int l) {
        TerminalUi.label(guiGraphics, this.f_96547_, string, this.left() + i, this.top() + j, k, l);
    }

    private void panel(GuiGraphics guiGraphics, PackFieldLayout.Box box, int i) {
        TerminalUi.panel(guiGraphics, this.left() + box.x(), this.top() + box.y(), box.w(), box.h(), -232773857, i);
    }

    private void region(GuiGraphics guiGraphics, PackFieldLayout.Box box, int i, String string) {
        this.panel(guiGraphics, box, i);
        this.label(guiGraphics, string, box.x() + 3, box.y() + 1, box.w() - 6, -4274505);
    }

    @Override
    protected void m_7286_(GuiGraphics guiGraphics, float f, int ba, int bb) {
        TerminalUi.panel(guiGraphics, this.left(), this.top(), this.l.width, this.l.height, -233497833, -10984878);
        if (this.l.wide) {
            TerminalUi.panel(guiGraphics, this.left() + 5, this.top() + 4, this.l.width - 10, 15, -232773857, -10984878);
            this.fill(guiGraphics, 7, 6, 9, 17, -614066);
            this.label(guiGraphics, "ПОЛЕВОЙ ИНВЕНТАРЬ  /  РЮКЗАК", 13, 7, this.l.width - 23, -987416);
            this.region(guiGraphics, this.l.pockets, -7698320, "КАРМАНЫ");
            this.region(guiGraphics, this.l.rig, -7698320, this.l.rig.w() < 68 ? "РАЗГР." : "РАЗГРУЗКА");
            this.region(guiGraphics, this.l.cargo, -10918307, "ГРУЗ");
            this.region(guiGraphics, this.l.quick, -10984878, "БЫСТРЫЕ СЛОТЫ");
            this.panel(guiGraphics, this.l.gear, -10984878);
            this.label(guiGraphics, "ЭКИПИРОВКА  /  ОБЗОР", this.l.gear.x() + 3, this.l.gear.y() + 1, this.l.gear.w() - 6, -4274505);
            LocalPlayer localPlayer = this.f_96541_ == null ? null : this.f_96541_.f_91074_;

            for (int i = 0; i < 5; i++) {
                int j = this.l.gear.x() + 2 + i * this.l.step;
                int k = this.l.gear.y() + 9;
                this.cell(guiGraphics, j, k, this.l.step, -10984878);
                if (localPlayer != null) {
                    this.drawStack(guiGraphics, i < 4 ? localPlayer.m_6844_(WORN[i]) : localPlayer.m_21206_(), j + 1, k + 1);
                }
            }

            this.region(guiGraphics, this.l.bag, -10984878, "РЮКЗАК  /  " + this.f_97732_.packedCells() + " ЯЧЕЕК");
            this.label(
                guiGraphics,
                this.rotate ? "ПОВОРОТ ВКЛЮЧЁН  ·  ПКМ ОТМЕНА" : "R  ПОВОРОТ  ·  ПКМ  ОТМЕНА",
                8,
                this.l.height - 16,
                this.l.width - 16,
                this.rotate ? -614066 : -4274505
            );
        } else {
            this.label(guiGraphics, this.m_96636_().getString(), 9, 6, this.l.width - 18, -987416);
            guiGraphics.m_280614_(
                this.f_96547_,
                Component.m_237115_(this.rotate ? "gui.shootermode.pack.rotated" : "gui.shootermode.pack.grid_help"),
                this.left() + 9,
                this.top() + 17,
                -614066,
                false
            );
            this.label(guiGraphics, "ПОЛЕВОЙ ИНВЕНТАРЬ", 9, 40 + this.l.rows * 18, this.l.width - 18, -4274505);
        }

        int s = this.f_97732_.packedCells();

        for (int t = 0; t < s; t++) {
            this.cell(guiGraphics, this.l.bx + t % 9 * 18, this.l.by + t / 9 * 18, 18, -10984878);
        }

        for (int u = 0; u < 36; u++) {
            int w = this.l.ix[u];
            int y = this.l.iy[u];
            int lx = u < 9 ? -10984878 : (u < 21 ? -7698320 : -10918307);
            this.cell(guiGraphics, w, y, this.l.step, !this.bag && u == this.src ? -614066 : lx);
            if (!this.bag && u == this.src) {
                this.fill(guiGraphics, w + 1, y + 1, w + this.l.step - 1, y + this.l.step - 1, -8363199);
            }

            this.drawStack(guiGraphics, this.f_97732_.inInventory(u), w + 1, y + 1);
        }

        for (int v = 0; v < s; v++) {
            int x = this.f_97732_.position(v);
            ItemStack itemStack = this.f_97732_.inPack(v);
            if (x >= 0 && !itemStack.m_41619_()) {
                int z = x & 63;
                int m = 1 + (x >> 7 & 3);
                int n = 1 + (x >> 9 & 3);
                int o = z % 9;
                int p = z / 9;
                if (o + m <= 9 && p + n <= this.l.rows) {
                    int q = this.l.bx + o * 18;
                    int r = this.l.by + p * 18;
                    this.fill(guiGraphics, q + 1, r + 1, q + 18 * m - 1, r + 18 * n - 1, this.bag && this.src == v ? -8363199 : -13217724);
                    this.drawStack(guiGraphics, itemStack, q + (18 * m - 16) / 2, r + (18 * n - 16) / 2);
                }
            }
        }
    }

    private void fill(GuiGraphics guiGraphics, int i, int j, int k, int l, int m) {
        guiGraphics.m_280509_(this.left() + i, this.top() + j, this.left() + k, this.top() + l, m);
    }

    private void drawStack(GuiGraphics guiGraphics, ItemStack itemStack, int i, int j) {
        if (!itemStack.m_41619_()) {
            guiGraphics.m_280480_(itemStack, this.left() + i, this.top() + j);
            guiGraphics.m_280370_(this.f_96547_, itemStack, this.left() + i, this.top() + j);
        }
    }

    private void cell(GuiGraphics guiGraphics, int i, int j, int k, int l) {
        this.fill(guiGraphics, i, j, i + k - 1, j + k - 1, l);
        this.fill(guiGraphics, i + 1, j + 1, i + k - 1, j + k - 1, -15327976);
    }

    @Override
    protected void m_280003_(GuiGraphics guiGraphics, int i, int j) {
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        if (this.src >= 0 && this.rev != this.f_97732_.revision()) {
            this.src = -1;
            this.rotate = false;
        }

        FieldInk.dim(guiGraphics);
        super.m_88315_(guiGraphics, i, j, f);
        if (this.src < 0) {
            int k = this.bagAt(i, j);
            int lx = this.l.playerAt(i - this.left(), j - this.top());
            int m = k < 0 ? -1 : this.cover(k);
            ItemStack itemStack = m >= 0 ? this.f_97732_.inPack(m) : (lx >= 0 ? this.f_97732_.inInventory(lx) : ItemStack.f_41583_);
            if (!itemStack.m_41619_()) {
                guiGraphics.m_280153_(this.f_96547_, itemStack, i, j);
            }
        }
    }

    private int bagAt(double d, double e) {
        return this.l.bagAt(d - this.left(), e - this.top());
    }

    private int cover(int i) {
        for (int j = 0; j < this.f_97732_.packedCells(); j++) {
            int k = this.f_97732_.position(j);
            int lx = (k & 63) % 9;
            int m = (k & 63) / 9;
            if (k >= 0 && !this.f_97732_.inPack(j).m_41619_() && i % 9 >= lx && i / 9 >= m && i % 9 <= lx + (k >> 7 & 3) && i / 9 <= m + (k >> 9 & 3)) {
                return j;
            }
        }

        return -1;
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        if (i == 1 && this.src >= 0) {
            this.src = -1;
            this.rotate = false;
            return true;
        } else if (i != 0) {
            return super.m_6375_(d, e, i);
        } else {
            int j = this.bagAt(d, e);
            int k = this.l.playerAt(d - this.left(), e - this.top());
            if (j < 0 && k < 0) {
                return false;
            } else {
                if (this.src < 0 || this.rev != this.f_97732_.revision()) {
                    this.bag = j >= 0;
                    this.src = this.bag ? this.cover(j) : (this.f_97732_.inInventory(k).m_41619_() ? -1 : k);
                    this.rev = this.f_97732_.revision();
                    this.rotate = this.src >= 0 && this.bag && (this.f_97732_.position(this.src) & 64) != 0;
                } else if (!this.bag && j < 0) {
                    this.src = this.f_97732_.inInventory(k).m_41619_() ? -1 : k;
                    this.rotate = false;
                } else {
                    int lx = this.bag ? (j >= 0 ? 2 : 1) : 0;
                    int m = j >= 0 ? j : k;
                    Net.toServer(
                        "survivalPack",
                        "{\"a\":\"grid\",\"id\":"
                            + 19
                            + ",\"rev\":"
                            + this.rev
                            + ",\"op\":"
                            + lx
                            + ",\"src\":"
                            + this.src
                            + ",\"dst\":"
                            + m
                            + ",\"rot\":"
                            + (this.rotate ? 1 : 0)
                            + "}"
                    );
                    this.src = -1;
                    this.rotate = false;
                }

                return true;
            }
        }
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        if (i == 82 && this.src >= 0) {
            this.rotate = !this.rotate;
            return true;
        } else {
            return super.m_7933_(i, j, k);
        }
    }

    // This screen projects slots independently of the inherited container rectangle.
    // Tell Forge recipe overlays that both screen columns belong to the inventory.
    @Override public int getGuiLeft() { return 0; }
    @Override public int getGuiTop() { return 0; }
    @Override public int getXSize() { return this.f_96543_; }
    @Override public int getYSize() { return this.f_96544_; }
}
