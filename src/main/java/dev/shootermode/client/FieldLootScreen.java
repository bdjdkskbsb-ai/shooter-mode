package dev.shootermode.client;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class FieldLootScreen extends AbstractContainerScreen<AbstractContainerMenu> {
    private static final int PAPER = -987416;
    private static final int MUTED = -4274505;
    private static final int AMBER = -614066;
    private static final int LINE = -10984878;
    private static final int PANEL = -232773857;
    private static final int DARK = -233497833;
    private static final int[] GROUP_EDGE = new int[]{-5597078, -7698320, -10918307, -8416641};
    private static final String[] GROUP_LABEL = new String[]{"КАРМАНЫ", "РАЗГРУЗКА", "ГРУЗ", "БЫСТРЫЕ СЛОТЫ"};
    private static final EquipmentSlot[] WORN = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND
    };
    private static final int CELL = -14406106;
    private static final int EMPTY = -15327976;
    private static final int EDGE = -10128797;
    private final Component title;
    private final int count;
    private final int kind;
    private LootLayout layout;
    private LootProjection projection;
    private boolean projected;

    private FieldLootScreen(AbstractContainerMenu abstractContainerMenu, Inventory inventory, Component component, int i, int j, LootProjection lootProjection) {
        super(abstractContainerMenu, inventory, component);
        this.title = component;
        this.count = i;
        this.kind = j;
        this.projection = lootProjection;
    }

    static Screen wrap(Screen screen) {
        if (screen == null) {
            return null;
        } else {
            Class class_ = screen.getClass();
            int i = class_ == ContainerScreen.class
                ? 0
                : (class_ == ShulkerBoxScreen.class ? 1 : (class_ == HopperScreen.class ? 2 : (class_ == DispenserScreen.class ? 3 : -1)));
            if (i < 0) {
                return screen;
            } else {
                Minecraft minecraft = Minecraft.m_91087_();
                LocalPlayer localPlayer = minecraft.f_91074_;
                if (localPlayer != null && FieldUiState.enabled(minecraft)) {
                    AbstractContainerMenu abstractContainerMenu = ((AbstractContainerScreen)screen).m_6262_();
                    if (abstractContainerMenu == null) {
                        return screen;
                    } else {
                        int j = abstractContainerMenu.f_38839_.size() - 36;
                        if (LootLayout.fit(minecraft.m_91268_().m_85445_(), minecraft.m_91268_().m_85446_(), j, i) == null) {
                            return screen;
                        } else {
                            Inventory inventory = localPlayer.m_150109_();
                            LootProjection lootProjection = LootProjection.attach(abstractContainerMenu.f_38839_, inventory, j, i);
                            return (Screen)(lootProjection == null
                                ? screen
                                : new FieldLootScreen(abstractContainerMenu, inventory, screen.m_96636_(), j, i, lootProjection));
                        }
                    }
                } else {
                    return screen;
                }
            }
        }
    }

    private List<Slot> slots() {
        return this.f_97732_.f_38839_;
    }

    private int vanillaHeight() {
        return this.kind == 2 ? 133 : (this.kind == 0 ? 114 + this.count / 9 * 18 : 166);
    }

    @Override
    protected void m_7856_() {
        this.layout = this.projection == null ? null : LootLayout.fit(this.f_96543_, this.f_96544_, this.count, this.kind);
        this.f_97726_ = this.layout == null ? 176 : this.layout.width;
        this.f_97727_ = this.layout == null ? this.vanillaHeight() : this.layout.height;
        super.m_7856_();
    }

    private <T> T atSlots(Supplier<T> supplier) {
        return (T)(this.layout != null && this.projection != null ? this.projection.with(this.slots(), this.layout, () -> {
            boolean bl = this.projected;
            this.projected = true;

            Object object;
            try {
                object = supplier.get();
            } finally {
                this.projected = bl;
            }

            return (T)object;
        }, () -> {
            this.layout = null;
            this.projection = null;
            this.f_97726_ = 176;
            this.f_97727_ = this.vanillaHeight();
            this.f_97735_ = (this.f_96543_ - this.f_97726_) / 2;
            this.f_97736_ = (this.f_96544_ - this.f_97727_) / 2;
            return (T)supplier.get();
        }) : supplier.get());
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.atSlots(() -> {
            FieldInk.dim(guiGraphics);
            super.m_88315_(guiGraphics, i, j, f);
            this.m_280072_(guiGraphics, i, j);
            if (this.projected) {
                this.wornTooltip(guiGraphics, i, j);
            }

            return null;
        });
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        return this.atSlots(() -> super.m_6375_(d, e, i));
    }

    @Override
    public boolean m_6348_(double d, double e, int i) {
        return this.atSlots(() -> super.m_6348_(d, e, i));
    }

    @Override
    public boolean m_7979_(double d, double e, int i, double f, double g) {
        return this.atSlots(() -> super.m_7979_(d, e, i, f, g));
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        return this.atSlots(() -> super.m_7933_(i, j, k));
    }

    @Override
    protected void m_280003_(GuiGraphics guiGraphics, int i, int j) {
    }

    @Override
    protected void m_7286_(GuiGraphics guiGraphics, float f, int r, int s) {
        int i = this.f_97735_;
        int j = this.f_97736_;
        TerminalUi.panel(guiGraphics, i, j, this.f_97726_, this.f_97727_, -233497833, -10984878);
        if (!this.projected) {
            this.label(guiGraphics, this.title.getString(), 8, 6, 158, -987416);
            this.label(guiGraphics, "ИНВЕНТАРЬ ИГРОКА", 8, this.vanillaHeight() - 94, 158, -4274505);

            for (Slot slot : this.slots()) {
                if (slot.m_6659_()) {
                    this.cell(guiGraphics, slot, -10128797);
                }
            }
        } else {
            LootLayout lootLayout = this.layout;
            TerminalUi.panel(guiGraphics, i + 5, j + 4, lootLayout.width - 10, 15, -232773857, -10984878);
            guiGraphics.m_280509_(i + 7, j + 6, i + 9, j + 17, -614066);
            this.label(guiGraphics, "ПОЛЕВОЙ ТЕРМИНАЛ / ОБЫСК", 13, 7, lootLayout.width - 20, -987416);
            byte b = 23;
            int k = lootLayout.height - 23 - (lootLayout.compact ? 3 : 12);
            TerminalUi.panel(guiGraphics, i + 6, j + b, lootLayout.leftWidth, k, -232773857, -10984878);
            TerminalUi.panel(guiGraphics, i + lootLayout.rightX, j + b, lootLayout.rightWidth, k, -232773857, -10984878);
            this.label(guiGraphics, "ЭКИПИРОВКА / ОБЗОР", 12, 25, lootLayout.leftWidth - 12, -614066);
            this.label(guiGraphics, this.title.getString(), lootLayout.rightX + 6, 25, lootLayout.rightWidth - 12, -614066);
            this.drawWorn(guiGraphics, lootLayout);
            if (lootLayout.compact) {
                String[] strings = new String[]{"КАРМ.", "РАЗГ.", "ГРУЗ", "БЫСТР."};
                int l = (lootLayout.leftWidth - 9) / 4;

                for (int m = 0; m < 4; m++) {
                    this.label(guiGraphics, strings[m], lootLayout.gearX + m * l, lootLayout.legendY, l - 1, GROUP_EDGE[m]);
                }
            } else {
                for (int o = 0; o < lootLayout.zones.length; o++) {
                    LootLayout.Zone zone = lootLayout.zones[o];
                    TerminalUi.panel(guiGraphics, i + zone.x(), j + zone.y(), zone.w(), zone.h(), -233497833, GROUP_EDGE[o]);
                    this.label(guiGraphics, GROUP_LABEL[o], zone.x() + 4, zone.y() + 2, zone.w() - 8, -4274505);
                }

                this.label(guiGraphics, "Shift + ЛКМ: быстрый перенос", 11, lootLayout.height - 11, lootLayout.width - 26, -4274505);
            }

            int p = this.f_96541_.f_91074_ == null ? -1 : this.f_96541_.f_91074_.m_150109_().f_35977_;

            for (int q = 0; q < this.slots().size(); q++) {
                Slot slot1 = this.slots().get(q);
                if (slot1.m_6659_()) {
                    int n = q < this.count
                        ? -10128797
                        : (q >= this.count + 27 && q - this.count - 27 == p ? -614066 : GROUP_EDGE[LootLayout.group(q - this.count)]);
                    this.cell(guiGraphics, slot1, n);
                }
            }
        }
    }

    private void drawWorn(GuiGraphics guiGraphics, LootLayout lootLayout) {
        LocalPlayer localPlayer = this.f_96541_.f_91074_;
        if (localPlayer != null) {
            int i = this.f_97735_ + lootLayout.gearX;
            int j = this.f_97736_ + lootLayout.gearY;

            for (int k = 0; k < WORN.length; k++) {
                int l = i + k * 18;
                guiGraphics.m_280509_(l - 1, j - 1, l + 17, j + 17, -10128797);
                guiGraphics.m_280509_(l, j, l + 16, j + 16, -233497833);
                ItemStack itemStack = localPlayer.m_6844_(WORN[k]);
                if (!itemStack.m_41619_()) {
                    guiGraphics.m_280480_(itemStack, l, j);
                }
            }

            int m = FieldUiState.packSlots(this.f_96541_);
            String string = lootLayout.compact ? (m > 0 ? "Р:" + m : "Р:—") : (m > 0 ? "РЮКЗАК: " + m + " ЯЧ." : "РЮКЗАК НЕ НАДЕТ");
            this.label(guiGraphics, string, lootLayout.packX, lootLayout.packY, lootLayout.leftWidth - 9 - (lootLayout.packX - lootLayout.gearX), -4274505);
        }
    }

    private void wornTooltip(GuiGraphics guiGraphics, int i, int j) {
        if (this.f_96541_.f_91074_ != null && this.f_97732_.m_142621_().m_41619_()) {
            int k = i - this.f_97735_ - this.layout.gearX;
            int l = j - this.f_97736_ - this.layout.gearY;
            if (k >= 0 && l >= 0 && l < 16 && k < WORN.length * 18 && k % 18 < 16) {
                ItemStack itemStack = this.f_96541_.f_91074_.m_6844_(WORN[k / 18]);
                if (!itemStack.m_41619_()) {
                    guiGraphics.m_280153_(this.f_96547_, itemStack, i, j);
                }
            }
        }
    }

    private void label(GuiGraphics guiGraphics, String string, int i, int j, int k, int l) {
        TerminalUi.label(guiGraphics, this.f_96547_, string, this.f_97735_ + i, this.f_97736_ + j, k, l);
    }

    private void cell(GuiGraphics guiGraphics, Slot slot, int i) {
        int j = this.f_97735_ + slot.f_40220_;
        int k = this.f_97736_ + slot.f_40221_;
        guiGraphics.m_280509_(j - 1, k - 1, j + 17, k + 17, i);
        guiGraphics.m_280509_(j, k, j + 16, k + 16, slot.m_6657_() ? -14406106 : -15327976);
    }

    // This screen projects slots independently of the inherited container rectangle.
    // Tell Forge recipe overlays that both screen columns belong to the inventory.
    @Override public int getGuiLeft() { return 0; }
    @Override public int getGuiTop() { return 0; }
    @Override public int getXSize() { return this.f_96543_; }
    @Override public int getYSize() { return this.f_96544_; }
}
