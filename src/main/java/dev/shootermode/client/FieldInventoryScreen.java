package dev.shootermode.client;

import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldPacks;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class FieldInventoryScreen extends AbstractContainerScreen<InventoryMenu> {
    private static final int PAPER = -987416;
    private static final int MUTED = -4274505;
    private static final int AMBER = -614066;
    private static final int LINE = -11511221;
    private static final int PANEL = -232904929;
    private static final int DARK = -233694955;
    private static final int CELL = -14406106;
    private static final int DARK_CELL = -15327976;
    private static final int EDGE = -9931417;
    private static final int CRAFT_EDGE = -10456199;
    private static final int POCKET_EDGE = -5597078;
    private static final int RIG_EDGE = -7698320;
    private static final int CARGO_EDGE = -10918307;
    private static final int GRID_ITEM = -13217724;
    private static final int GRID_OVERFLOW = -10335690;
    private static final int GRID_HOVER = -11901619;
    private static final int GRID_GREEN = -10912441;
    private static final int GRID_RED = -7387837;
    private static final int GRID_KEY = 82;
    private FieldInventoryLayout layout;
    private FieldInventoryLayout hiddenLayout;
    private Inventory grid;
    private int mouseX = -10000;
    private int mouseY = -10000;
    private int gridButtons;
    private boolean cursorRotated;
    private boolean pickRotated;
    private String pendingGridOp;
    private int pendingSlot = -1;
    private boolean pendingRotation;
    private int pressSlot = -1;
    private int pressCell = -1;
    private double pressX;
    private double pressY;
    private boolean dragging;
    private boolean dragTurn;
    private ItemStack dragBefore = ItemStack.f_41583_;
    private ItemStack waitingSource = ItemStack.f_41583_;
    private long gridWaitUntil;
    private ItemStack observedCursor = ItemStack.f_41583_;
    private FieldSlotProjection projection;
    private boolean projected;
    private int iconKind;
    private ItemStack cachedIcon = ItemStack.f_41583_;
    private long blockedUntil;
    private int backpackButtons;
    private ItemStack gridCursorBefore = ItemStack.f_41583_;

    public FieldInventoryScreen(Player player) {
        super(player.f_36095_, player.m_150109_(), Component.m_237113_("Полевой инвентарь"));
    }

    public static boolean fits(int i, int j) {
        return FieldInventoryLayout.fits(i, j);
    }

    static boolean vanillaSlotPosition(int i, int j, int k) {
        return FieldInventoryLayout.original(i, j, k);
    }

    private List<Slot> slots() {
        return this.f_97732_.f_38839_;
    }

    @Override
    protected void m_7856_() {
        this.backpackButtons = 0;
        this.gridButtons = 0;
        this.mouseX = this.mouseY = -10000;
        this.resetDrag();
        this.layout = FieldInventoryLayout.forViewport(this.f_96543_, this.f_96544_);
        this.projection = this.layout == null ? null : FieldSlotProjection.attach(this.slots());
        if (this.projection == null) {
            this.layout = null;
        }

        this.hiddenLayout = this.layout == null ? null : this.layout.hideNativeGrid();
        this.f_97726_ = this.layout == null ? 176 : this.layout.width;
        this.f_97727_ = this.layout == null ? 166 : this.layout.height;
        super.m_7856_();
    }

    private int carriedKind(ItemStack itemStack) {
        if (!itemStack.m_41619_() && itemStack.m_41613_() == 1) {
            Item item = itemStack.m_41720_();
            return item == FieldPacks.FIELD.get() ? 27 : (item == FieldPacks.EXPEDITION.get() ? 36 : 0);
        } else {
            return 0;
        }
    }

    private ItemStack icon(int i) {
        if (i != this.iconKind) {
            this.iconKind = i;
            this.cachedIcon = i == 27 ? new ItemStack(FieldPacks.FIELD.get()) : (i == 36 ? new ItemStack(FieldPacks.EXPEDITION.get()) : ItemStack.f_41583_);
        }

        return this.cachedIcon;
    }

    private boolean overRegion(FieldInventoryLayout.Region region, double d, double e) {
        d -= this.f_97735_;
        e -= this.f_97736_;
        return d >= region.x() && e >= region.y() && d < region.x() + region.w() && e < region.y() + region.h();
    }

    private boolean overPack(double d, double e) {
        return this.projected && this.layout != null && this.overRegion(this.layout.packSlot, d, e);
    }

    private boolean packOpenEnabled() {
        return FieldUiState.activeGame(this.f_96541_) && FieldUiState.packSlots(this.f_96541_) > 0;
    }

    private boolean openFromPanel(int i) {
        if (i == 0
            && this.packOpenEnabled()
            && this.f_97732_.m_142621_().m_41619_()
            && (this.blockedUntil == 0L || System.nanoTime() - this.blockedUntil >= 0L)) {
            this.blockedUntil = System.nanoTime() + 350000000L;
            ClientBootstrap.sendPack("open");
        }

        return true;
    }

    private boolean backpackAction(int i) {
        if (i == 0 && FieldUiState.activeGame(this.f_96541_)) {
            int j = FieldUiState.packSlots(this.f_96541_);
            ItemStack itemStack = this.f_97732_.m_142621_();
            boolean bl = m_96638_();
            if (this.blockedUntil != 0L && System.nanoTime() - this.blockedUntil < 0L) {
                return true;
            } else {
                if (j > 0) {
                    if (!itemStack.m_41619_()) {
                        return true;
                    }

                    if (bl) {
                        this.sendSlot("slotTake", j);
                    } else {
                        ClientBootstrap.sendPack("open");
                    }
                } else {
                    int k = this.carriedKind(itemStack);
                    if (k > 0) {
                        this.sendSlot("slotEquip", k);
                    }
                }

                return true;
            }
        } else {
            return true;
        }
    }

    private void sendSlot(String string, int i) {
        this.blockedUntil = System.nanoTime() + 350000000L;
        Net.toServer("survivalPack", "{\"a\":\"" + string + "\",\"k\":" + i + "}");
    }

    private void packHint(GuiGraphics guiGraphics, int i, int j) {
        if (this.overPack(i, j)) {
            int k = FieldUiState.packSlots(this.f_96541_);
            ItemStack itemStack = this.f_97732_.m_142621_();
            String string = !FieldUiState.activeGame(this.f_96541_)
                ? "Слот доступен в режиме выживания"
                : (
                    k == 0
                        ? (this.carriedKind(itemStack) > 0 ? "ЛКМ: надеть рюкзак" : "Возьмите рюкзак курсором и нажмите на слот")
                        : (!itemStack.m_41619_() ? "Сначала освободите курсор" : "ЛКМ: открыть · Shift + ЛКМ: снять")
                );
            guiGraphics.m_280557_(this.f_96547_, Component.m_237113_(string), i, j);
        }
    }

    private <T> T withLayout(Supplier<T> supplier) {
        if (this.layout != null && this.projection != null) {
            Inventory inventory = FieldUiState.activeGame(this.f_96541_) && this.f_96541_.f_91074_ != null ? this.f_96541_.f_91074_.m_150109_() : null;
            return this.projection.with(this.slots(), inventory == null ? this.layout : this.hiddenLayout, () -> {
                boolean bl = this.projected;
                Inventory inventory2 = this.grid;
                this.projected = true;
                this.grid = inventory;

                Object object;
                try {
                    if (this.grid != null) {
                        this.tickGridCursor();
                    }

                    object = supplier.get();
                } finally {
                    this.projected = bl;
                    this.grid = inventory2;
                }

                return (T)object;
            }, () -> {
                this.layout = null;
                this.projection = null;
                this.f_97726_ = 176;
                this.f_97727_ = 166;
                this.f_97735_ = (this.f_96543_ - 176) / 2;
                this.f_97736_ = (this.f_96544_ - 166) / 2;
                return (T)supplier.get();
            });
        } else {
            return (T)supplier.get();
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.mouseX = i;
        this.mouseY = j;
        this.withLayout(() -> {
            this.m_280273_(guiGraphics);
            super.m_88315_(guiGraphics, i, j, f);
            this.m_280072_(guiGraphics, i, j);
            this.packHint(guiGraphics, i, j);
            if (this.grid != null && this.dragging && this.pressSlot >= 0 && !this.dragBefore.m_41619_()) {
                guiGraphics.m_280480_(this.dragBefore, i - 8, j - 8);
                guiGraphics.m_280370_(this.f_96547_, this.dragBefore, i - 8, j - 8);
            } else {
                this.gridHint(guiGraphics, i, j);
            }

            return null;
        });
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        return this.withLayout(() -> {
            int k = i >= 0 && i < 31 ? 1 << i : 0;
            this.gridButtons &= ~k;
            int l = this.gridAt(d, e);
            if (this.grid != null && i == 0 && !m_96638_() && this.carried().m_41619_() && this.pendingGridOp == null) {
                int m = l >= 0 ? FieldGrid.owner(this.grid, l) : this.playerSlotAt(d, e);
                if (m >= 5 && !this.stackAt(m).m_41619_()) {
                    this.pressSlot = m;
                    this.pressCell = l;
                    this.pressX = d;
                    this.pressY = e;
                    this.dragging = false;
                    this.dragTurn = l >= 0 && FieldGrid.rotated(this.grid, m);
                    this.dragBefore = this.stackAt(m).m_41777_();
                    return true;
                }
            }

            if (this.grid != null && (l >= 0 || this.pendingGridOp != null)) {
                this.gridButtons |= k;
                if ((i == 0 || i == 1) && l >= 0 && this.pendingGridOp == null) {
                    this.clickGrid(l, i);
                }

                return true;
            } else if (this.overPack(d, e)) {
                this.backpackButtons |= k;
                return this.backpackAction(i);
            } else if (this.projected && this.packOpenEnabled() && this.overRegion(this.layout.packOpen, d, e)) {
                this.backpackButtons |= k;
                return this.openFromPanel(i);
            } else {
                this.backpackButtons &= ~k;
                return super.m_6375_(d, e, i);
            }
        });
    }

    @Override
    public boolean m_6348_(double d, double e, int i) {
        int j = i >= 0 && i < 31 ? 1 << i : 0;
        if (i == 0 && this.pressSlot >= 0) {
            return this.withLayout(() -> this.finishDrag(d, e));
        } else if ((this.gridButtons & j) != 0) {
            this.gridButtons &= ~j;
            return true;
        } else if ((this.backpackButtons & j) != 0) {
            this.backpackButtons &= ~j;
            return true;
        } else {
            return this.withLayout(() -> super.m_6348_(d, e, i));
        }
    }

    @Override
    public boolean m_7979_(double d, double e, int i, double f, double g) {
        int j = i >= 0 && i < 31 ? 1 << i : 0;
        if (i == 0 && this.pressSlot >= 0) {
            if (Math.abs(d - this.pressX) + Math.abs(e - this.pressY) >= 3.0) {
                this.dragging = true;
            }

            return true;
        } else {
            return ((this.gridButtons | this.backpackButtons) & j) != 0 ? true : this.withLayout(() -> super.m_7979_(d, e, i, f, g));
        }
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        return this.withLayout(() -> {
            if (this.grid != null && i == 82 && k == 0) {
                if (this.pressSlot >= 0) {
                    if (FieldGrid.width(this.dragBefore, false) != FieldGrid.height(this.dragBefore, false)) {
                        this.dragTurn = !this.dragTurn;
                        this.dragging = true;
                    }

                    return true;
                }

                int o = this.gridAt(this.mouseX, this.mouseY);
                ItemStack itemStack = this.carried();
                if (!itemStack.m_41619_()) {
                    if (this.pendingGridOp == null && FieldGrid.width(itemStack, false) != FieldGrid.height(itemStack, false)) {
                        this.cursorRotated = !this.cursorRotated;
                    }

                    return true;
                }

                if (o >= 0) {
                    int p = FieldGrid.owner(this.grid, o);
                    if (p >= 0 && this.pendingGridOp == null) {
                        ItemStack itemStack1 = this.grid.m_8020_(p);
                        boolean bl = !FieldGrid.rotated(this.grid, p);
                        if (FieldGrid.width(itemStack1, false) != FieldGrid.height(itemStack1, false) && FieldGrid.fits(this.grid, itemStack1, p, bl, p)) {
                            this.sendGrid("rotate", p, bl);
                        }
                    }

                    return true;
                }
            }

            return super.m_7933_(i, j, k);
        });
    }

    private static int inventoryIndex(int i) {
        return i <= 8 ? 44 - i : (i <= 35 ? i : (i <= 44 ? i - 36 : 40));
    }

    private ItemStack stackAt(int i) {
        return this.grid.m_8020_(inventoryIndex(i));
    }

    private int playerSlotAt(double d, double e) {
        if (this.grid == null) {
            return -1;
        } else {
            double f = d - this.f_97735_;
            double g = e - this.f_97736_;

            for (int i = 5; i <= 45; i++) {
                if (this.slots().get(i).m_6659_()
                    && f >= this.layout.sx[i]
                    && f < this.layout.sx[i] + 16
                    && g >= this.layout.sy[i]
                    && g < this.layout.sy[i] + 16) {
                    return i;
                }
            }

            return -1;
        }
    }

    private void resetDrag() {
        this.pressSlot = this.pressCell = -1;
        this.dragging = this.dragTurn = false;
        this.dragBefore = ItemStack.f_41583_;
    }

    private boolean finishDrag(double d, double e) {
        int i = this.pressSlot;
        int j = this.pressCell;
        boolean bl = this.dragging;
        boolean bl1 = this.dragTurn;
        double f = this.pressX;
        double g = this.pressY;
        ItemStack itemStack = this.dragBefore;
        this.resetDrag();
        if (this.grid != null && i >= 5 && this.carried().m_41619_() && this.pendingGridOp == null && ItemStack.m_41728_(itemStack, this.stackAt(i))) {
            int k = this.playerSlotAt(d, e);
            if (!bl && k == (j >= 0 ? j : i)) {
                if (j >= 0) {
                    this.clickGrid(j, 0);
                    return true;
                } else {
                    boolean bl2 = super.m_6375_(f, g, 0);
                    return super.m_6348_(d, e, 0) || bl2;
                }
            } else {
                if (k >= 5 && k != i) {
                    this.waitingSource = itemStack;
                    this.pendingGridOp = "drag";
                    this.pendingSlot = i;
                    this.gridWaitUntil = System.nanoTime() + 650000000L;
                    Net.toServer("fieldGrid", "{\"op\":\"drag\",\"slot\":" + i + ",\"dst\":" + k + ",\"rot\":" + (bl1 ? 1 : 0) + "}");
                }

                return true;
            }
        } else {
            return true;
        }
    }

    private ItemStack carried() {
        return this.f_97732_.m_142621_();
    }

    private int gridAt(double d, double e) {
        return this.grid == null ? -1 : this.layout.gridAt(d - this.f_97735_, e - this.f_97736_);
    }

    private void tickGridCursor() {
        ItemStack itemStack = this.carried();
        if (itemStack.m_41619_()) {
            this.cursorRotated = false;
        }

        if (!ItemStack.m_41728_(itemStack, this.observedCursor)) {
            this.cursorRotated = !itemStack.m_41619_() && "pick".equals(this.pendingGridOp) && this.pickRotated;
            this.observedCursor = itemStack;
        }

        if (this.pendingGridOp != null) {
            String string = this.pendingGridOp;

            boolean bl = switch (string) {
                case "pick" -> !itemStack.m_41619_();
                case "put" -> itemStack.m_41619_();
                case "drag" -> !ItemStack.m_41728_(this.stackAt(this.pendingSlot), this.waitingSource);
                case "smallLeft", "smallRight" -> !ItemStack.m_41728_(itemStack, this.gridCursorBefore);
                case "rotate" -> FieldGrid.rotated(this.grid, this.pendingSlot) == this.pendingRotation;
                default -> true;
            };
            if (bl || System.nanoTime() - this.gridWaitUntil >= 0L) {
                this.pendingGridOp = null;
                this.pendingSlot = -1;
            }
        }
    }

    private void sendGrid(String string, int i, boolean bl) {
        this.gridCursorBefore = this.carried().m_41777_();
        this.pendingGridOp = string;
        this.pendingSlot = i;
        this.pendingRotation = bl;
        this.gridWaitUntil = System.nanoTime() + 650000000L;
        Net.toServer("fieldGrid", "{\"op\":\"" + string + "\",\"slot\":" + i + ",\"rot\":" + (bl ? 1 : 0) + "}");
    }

    private void clickGrid(int i, int j) {
        ItemStack itemStack = this.carried();
        int k = FieldGrid.owner(this.grid, i);
        ItemStack itemStack1 = this.grid.m_8020_(i);
        if (j != 1 && (itemStack1.m_41619_() || itemStack.m_41619_())
            || k != -1 && k != i
            || FieldGrid.width(itemStack, false) != 1
            || FieldGrid.height(itemStack, false) != 1
            || FieldGrid.width(itemStack1, false) != 1
            || FieldGrid.height(itemStack1, false) != 1
            || itemStack1.m_41619_() && itemStack.m_41619_()
            || !itemStack1.m_41619_() && !itemStack.m_41619_() && !ItemStack.m_150942_(itemStack1, itemStack)) {
            if (j == 0) {
                if (itemStack.m_41619_()) {
                    if (k >= 0) {
                        this.pickRotated = FieldGrid.rotated(this.grid, k);
                        this.sendGrid("pick", k, false);
                    }
                } else if (FieldGrid.fits(this.grid, itemStack, i, this.cursorRotated, -1)) {
                    this.sendGrid("put", i, this.cursorRotated);
                }
            }
        } else {
            this.sendGrid(j == 1 ? "smallRight" : "smallLeft", i, false);
        }
    }

    private void drawGrid(GuiGraphics guiGraphics, int i, int j) {
        int k = this.gridAt(i, j);
        int l = k < 0 ? -1 : FieldGrid.owner(this.grid, k);
        ItemStack itemStack = this.carried();

        for (int m = 9; m <= 35; m++) {
            ItemStack itemStack1 = this.grid.m_8020_(m);
            if (!itemStack1.m_41619_()) {
                boolean bl = FieldGrid.isOverflow(this.grid, m);
                boolean bl1 = FieldGrid.rotated(this.grid, m);
                int n = bl ? 1 : FieldGrid.width(itemStack1, bl1);
                int o = bl ? 1 : FieldGrid.height(itemStack1, bl1);
                int p = this.f_97735_ + this.layout.sx[m];
                int q = this.f_97736_ + this.layout.sy[m];
                int r = p + 18 * n - 2;
                int s = q + 18 * o - 2;
                int t = m != l && !bl ? -9931417 : -614066;
                guiGraphics.m_280509_(p - 1, q - 1, r + 1, s + 1, t);
                guiGraphics.m_280509_(p, q, r, s, bl ? -10335690 : (m == l ? -11901619 : -13217724));
                int u = p + (n - 1) * 9;
                int v = q + (o - 1) * 9;
                guiGraphics.m_280480_(itemStack1, u, v);
                guiGraphics.m_280370_(this.f_96547_, itemStack1, u, v);
            }
        }

        boolean bl2 = this.dragging && this.pressSlot >= 0;
        ItemStack itemStack2 = bl2 ? this.dragBefore : itemStack;
        boolean bl3 = bl2 ? this.dragTurn : this.cursorRotated;
        if (k >= 0 && !itemStack2.m_41619_()) {
            boolean bl4 = FieldGrid.fits(this.grid, itemStack2, k, bl3, bl2 ? inventoryIndex(this.pressSlot) : -1);
            if (!bl4 && l == k && FieldGrid.width(itemStack2, false) == 1 && FieldGrid.height(itemStack2, false) == 1) {
                ItemStack itemStack3 = this.grid.m_8020_(k);
                bl4 = !itemStack3.m_41619_() && itemStack3.m_41613_() < itemStack3.m_41741_() && ItemStack.m_150942_(itemStack3, itemStack2);
            }

            int w = bl4 ? FieldGrid.width(itemStack2, bl3) : 1;
            int x = bl4 ? FieldGrid.height(itemStack2, bl3) : 1;
            int y = this.f_97735_ + this.layout.sx[k] - 1;
            int z = this.f_97736_ + this.layout.sy[k] - 1;
            int ba = y + 18 * w;
            int bb = z + 18 * x;
            int bc = bl4 ? -10912441 : -7387837;
            guiGraphics.m_280509_(y, z, ba, z + 2, bc);
            guiGraphics.m_280509_(y, bb - 2, ba, bb, bc);
            guiGraphics.m_280509_(y, z, y + 2, bb, bc);
            guiGraphics.m_280509_(ba - 2, z, ba, bb, bc);
        }
    }

    private void gridHint(GuiGraphics guiGraphics, int i, int j) {
        int k = this.gridAt(i, j);
        if (k >= 0 && this.carried().m_41619_()) {
            int l = FieldGrid.owner(this.grid, k);
            if (l >= 0) {
                ItemStack itemStack = this.grid.m_8020_(l);
                if (!itemStack.m_41619_()) {
                    if (FieldGrid.isOverflow(this.grid, l)) {
                        guiGraphics.m_280557_(this.f_96547_, Component.m_237113_("Не помещается. Возьмите и переложите в свободную секцию."), i, j);
                    } else {
                        guiGraphics.m_280153_(this.f_96547_, itemStack, i, j);
                    }
                }
            }
        }
    }

    @Override
    protected void m_7286_(GuiGraphics guiGraphics, float f, int i, int j) {
        int k = this.f_97735_;
        int l = this.f_97736_;
        TerminalUi.panel(guiGraphics, k, l, this.f_97726_, this.f_97727_, -233694955, -11511221);
        if (!this.projected) {
            TerminalUi.label(guiGraphics, this.f_96547_, "СНАРЯЖЕНИЕ", k + 29, l + 8, 60, -987416);
            TerminalUi.label(guiGraphics, this.f_96547_, "СБОРКА", k + 100, l + 6, 63, -4274505);

            for (Slot slot1 : this.slots()) {
                if (slot1.m_6659_()) {
                    this.cell(guiGraphics, k + slot1.f_40220_, l + slot1.f_40221_, -9931417, -15327976);
                }
            }
        } else {
            FieldInventoryLayout fieldInventoryLayout = this.layout;
            this.drawHeader(guiGraphics, fieldInventoryLayout);
            this.region(guiGraphics, fieldInventoryLayout.gear, "ЭКИПИРОВКА", -11511221);
            this.region(guiGraphics, fieldInventoryLayout.pockets, "КАРМАНЫ", -5597078);
            this.region(guiGraphics, fieldInventoryLayout.rig, "РАЗГРУЗКА", -7698320);
            this.region(guiGraphics, fieldInventoryLayout.cargo, "ГРУЗ", -10918307);
            this.region(
                guiGraphics,
                fieldInventoryLayout.craft,
                fieldInventoryLayout.wide ? "СБОРКА 2 × 2" : (fieldInventoryLayout.compact ? "СБОРКА" : "2 × 2"),
                -10456199
            );
            this.region(guiGraphics, fieldInventoryLayout.backpack, !fieldInventoryLayout.compact && !fieldInventoryLayout.wide ? "РЮКЗ." : "РЮКЗАК", -11511221);
            this.region(guiGraphics, fieldInventoryLayout.quick, null, -11511221);
            if (fieldInventoryLayout.wide) {
                TerminalUi.label(guiGraphics, this.f_96547_, "БЫСТРЫЕ", k + 12, l + 189, 68, -614066);
                TerminalUi.label(guiGraphics, this.f_96547_, "СЛОТЫ", k + 12, l + 198, 68, -4274505);
            }

            FieldInventoryLayout.Region region = fieldInventoryLayout.preview;
            guiGraphics.m_280509_(k + region.x(), l + region.y(), k + region.x() + region.w(), l + region.y() + region.h(), -15327976);
            guiGraphics.m_280509_(
                k + region.x() + 5, l + region.y() + region.h() - 3, k + region.x() + region.w() - 5, l + region.y() + region.h() - 2, -11511221
            );
            this.drawBackpack(guiGraphics, fieldInventoryLayout, i, j);
            if (fieldInventoryLayout.wide) {
                TerminalUi.label(guiGraphics, this.f_96547_, "ДОП. РУКА", k + 101, l + 147, 43, -4274505);
            }

            if (!fieldInventoryLayout.compact) {
                guiGraphics.m_280509_(
                    k + fieldInventoryLayout.arrowX + 4,
                    l + fieldInventoryLayout.arrowY,
                    k + fieldInventoryLayout.arrowX + 5,
                    l + fieldInventoryLayout.arrowY + 7,
                    -4274505
                );
                guiGraphics.m_280509_(
                    k + fieldInventoryLayout.arrowX + 2,
                    l + fieldInventoryLayout.arrowY + 5,
                    k + fieldInventoryLayout.arrowX + 7,
                    l + fieldInventoryLayout.arrowY + 6,
                    -4274505
                );
            }

            int m = k + fieldInventoryLayout.arrowX;
            int n = l + fieldInventoryLayout.arrowY;
            if (fieldInventoryLayout.compact) {
                guiGraphics.m_280509_(m, n, m + 10, n + 1, -4274505);
                guiGraphics.m_280509_(m + 7, n - 2, m + 9, n + 3, -4274505);
            }

            int o = this.f_96541_.f_91074_ == null ? -1 : this.f_96541_.f_91074_.m_150109_().f_35977_;

            for (int p = 0; p < 46; p++) {
                Slot slot = this.slots().get(p);
                if (slot.m_6659_()) {
                    int q = p <= 4 ? -10456199 : (p > 8 && p != 45 ? (p <= 12 ? -5597078 : (p <= 20 ? -7698320 : -10918307)) : -9931417);
                    if (p >= 36 && p < 45 && p - 36 == o) {
                        q = -614066;
                    }

                    this.cell(guiGraphics, k + fieldInventoryLayout.sx[p], l + fieldInventoryLayout.sy[p], q, p >= 36 && p < 45 ? -14406106 : -15327976);
                }
            }

            if (this.grid != null) {
                this.drawGrid(guiGraphics, i, j);
            }

            if (this.f_96541_.f_91074_ != null) {
                guiGraphics.m_280588_(k + region.x() + 1, l + region.y() + 1, k + region.x() + region.w() - 1, l + region.y() + region.h() - 1);

                try {
                    int r = k + region.x() + region.w() / 2;
                    int s = l + region.y() + region.h() - 3;
                    InventoryScreen.m_274545_(guiGraphics, r, s, fieldInventoryLayout.actorScale, r - i, l + region.y() + 15 - j, this.f_96541_.f_91074_);
                } finally {
                    guiGraphics.m_280618_();
                }
            }
        }
    }

    private void drawBackpack(GuiGraphics guiGraphics, FieldInventoryLayout fieldInventoryLayout, int i, int j) {
        FieldInventoryLayout.Region region = fieldInventoryLayout.backpack;
        FieldInventoryLayout.Region region1 = fieldInventoryLayout.packSlot;
        int k = this.f_97735_;
        int l = this.f_97736_;
        int m = k + region1.x();
        int n = l + region1.y();
        int o = FieldUiState.packSlots(this.f_96541_);
        boolean bl = FieldUiState.activeGame(this.f_96541_);
        boolean bl1 = this.overPack(i, j);
        guiGraphics.m_280509_(m, n, m + region1.w(), n + region1.h(), bl1 && bl ? -614066 : -9931417);
        guiGraphics.m_280509_(m + 1, n + 1, m + region1.w() - 1, n + region1.h() - 1, -15327976);
        if (o > 0) {
            guiGraphics.m_280480_(this.icon(o), m + 2, n + 2);
        } else {
            int p = bl ? -7825534 : -11445936;
            guiGraphics.m_280509_(m + 6, n + 5, m + 14, n + 6, p);
            guiGraphics.m_280509_(m + 5, n + 7, m + 15, n + 9, p);
            guiGraphics.m_280509_(m + 5, n + 9, m + 6, n + 15, p);
            guiGraphics.m_280509_(m + 14, n + 9, m + 15, n + 15, p);
            guiGraphics.m_280509_(m + 5, n + 15, m + 15, n + 16, p);
            guiGraphics.m_280509_(m + 7, n + 11, m + 13, n + 12, p);
        }

        if (!fieldInventoryLayout.compact) {
            TerminalUi.label(guiGraphics, this.f_96547_, "РК", m + 2, n + 22, 16, -4274505);
        }

        FieldInventoryLayout.Region region2 = fieldInventoryLayout.packOpen;
        int q = fieldInventoryLayout.wide ? region.y() + 14 : (fieldInventoryLayout.compact ? region.y() + 13 : region.y() + 23);
        String string = !bl ? "—" : (o == 0 ? "ПУСТО" : o + " ЯЧ.");
        TerminalUi.label(guiGraphics, this.f_96547_, string, k + region.x() + 5, l + q, region.w() - 10, o > 0 ? -614066 : -4274505);
        boolean bl2 = this.packOpenEnabled() && this.f_97732_.m_142621_().m_41619_();
        TerminalUi.panel(
            guiGraphics, k + region2.x(), l + region2.y(), region2.w(), region2.h(), -233694955, bl2 && this.overRegion(region2, i, j) ? -614066 : -9931417
        );
        TerminalUi.label(
            guiGraphics,
            this.f_96547_,
            !fieldInventoryLayout.wide && !fieldInventoryLayout.compact ? "ОТКР." : "ОТКРЫТЬ",
            k + region2.x() + 3,
            l + region2.y() + Math.max(1, (region2.h() - 8) / 2),
            region2.w() - 6,
            bl2 ? -614066 : -4274505
        );
    }

    private void drawHeader(GuiGraphics guiGraphics, FieldInventoryLayout fieldInventoryLayout) {
        int i = this.f_97735_;
        int j = this.f_97736_;
        TerminalUi.panel(guiGraphics, i + 5, j + 4, fieldInventoryLayout.width - 10, 15, -232904929, -11511221);
        guiGraphics.m_280509_(i + 7, j + 6, i + 9, j + 17, -614066);
        TerminalUi.label(guiGraphics, this.f_96547_, "ПОЛЕВОЙ ИНВЕНТАРЬ", i + 13, j + 8, fieldInventoryLayout.width - 27, -987416);
        if (this.grid != null) {
            TerminalUi.label(
                guiGraphics,
                this.f_96547_,
                fieldInventoryLayout.compact ? "R  ↻" : "R · ПОВОРОТ",
                i + fieldInventoryLayout.width - (fieldInventoryLayout.compact ? 34 : 73),
                j + 8,
                fieldInventoryLayout.compact ? 27 : 66,
                -614066
            );
        } else if (fieldInventoryLayout.wide) {
            TerminalUi.label(guiGraphics, this.f_96547_, ClientState.inMatch() ? "МАТЧ" : "ВЫЖИВАНИЕ", i + fieldInventoryLayout.width - 85, j + 8, 75, -614066);
        }
    }

    private void region(GuiGraphics guiGraphics, FieldInventoryLayout.Region region, String string, int i) {
        int j = this.f_97735_ + region.x();
        int k = this.f_97736_ + region.y();
        TerminalUi.panel(guiGraphics, j, k, region.w(), region.h(), -232904929, i);
        if (string != null) {
            int l = k + 3;
            if (this.layout.compact && (region == this.layout.pockets || region == this.layout.rig)
                || !this.layout.compact && !this.layout.wide && region == this.layout.craft) {
                l = k + 1;
            }

            TerminalUi.label(guiGraphics, this.f_96547_, string, j + 5, l, region.w() - 11, -4274505);
        }
    }

    private void cell(GuiGraphics guiGraphics, int i, int j, int k, int l) {
        guiGraphics.m_280509_(i - 1, j - 1, i + 17, j + 17, k);
        guiGraphics.m_280509_(i, j, i + 16, j + 16, l);
    }

    @Override
    protected void m_280003_(GuiGraphics guiGraphics, int i, int j) {
    }
}
