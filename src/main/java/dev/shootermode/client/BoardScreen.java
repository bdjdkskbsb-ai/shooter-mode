package dev.shootermode.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.FieldGrid;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

final class BoardScreen extends AbstractContainerScreen<AbstractContainerMenu> {
    private final Player player;
    private final BoardMenu menu;
    private final Component title;
    BoardPanel.State state = new BoardPanel.State();
    private BoardPanel.Box drag;
    private final TradeBox trade = new TradeBox();
    private boolean selling;
    private ItemStack initial = ItemStack.f_41583_;
    private double px;
    private double py;
    private int mx;
    private int my;
    private int ticks;
    private int notice;
    private boolean moved;
    private boolean turn;
    private boolean waiting;
    private String status = "";
    private static final int ROW_TICKS = 5;
    private int searched;

    private void cancelDrag() {
        this.drag = null;
        this.initial = ItemStack.f_41583_;
    }

    private void refreshDrag() {
        if (this.drag != null) {
            if (this.player.f_36096_ != this.f_97732_) {
                this.cancelDrag();
            } else {
                int i = this.drag.id();
                if (!this.f_97732_.m_142621_().m_41619_()) {
                    this.cancelDrag();
                } else if (i < 1000) {
                    if (this.menu.movable(i) && i < this.f_97732_.f_38839_.size()) {
                        Slot slot = this.f_97732_.m_38853_(i);
                        ItemStack itemStack = slot.m_7993_();
                        if (slot.m_6659_()
                            && slot.m_8010_(this.player)
                            && !itemStack.m_41619_()
                            && itemStack.m_41613_() == this.initial.m_41613_()
                            && ItemStack.m_150942_(itemStack, this.initial)) {
                            return;
                        }
                    }

                    this.cancelDrag();
                    this.warn("Содержимое ячейки изменилось");
                    this.request();
                }
            }
        }
    }

    private boolean survey() {
        return !this.menu.personal() && !this.menu.vehicle();
    }

    private int revealed() {
        return this.survey() ? Math.min(this.menu.rows(), this.searched / 5) * this.menu.cols() : this.menu.cargo();
    }

    private boolean concealed(int i) {
        return i >= this.revealed() && i < this.menu.cargo();
    }

    private void veil(BoardPanel boardPanel) {
        if (this.revealed() < this.menu.cargo()) {
            for (int i = 0; i < boardPanel.cells.size(); i++) {
                BoardPanel.Box box = boardPanel.cells.get(i);
                if (this.concealed(box.target())) {
                    boardPanel.cells
                        .set(i, new BoardPanel.Box(-1, box.target(), -1, box.x(), box.y(), box.size(), ItemStack.f_41583_, 1, 1, false, false, false));
                }
            }
        }
    }

    private void progress(GuiGraphics guiGraphics, BoardPanel boardPanel) {
        int i = this.revealed();
        if (i < this.menu.cargo()) {
            for (BoardPanel.Box box : boardPanel.cells) {
                if (box.target() >= i && box.target() < this.menu.cargo()) {
                    boolean bl = this.state.rev > 0L && box.target() < i + this.menu.cols();
                    BoardPanel.label(
                        guiGraphics,
                        this.f_96547_,
                        bl ? "…" : "?",
                        box.x() + box.size() / 2 - 2,
                        box.y() + box.size() / 2 - 4,
                        box.size() - 3,
                        bl ? -19887 : -5918561
                    );
                    if (bl) {
                        int j = box.x() + 2 + (box.size() - 4) * (this.searched % 5 + 1) / 5;
                        guiGraphics.m_280509_(box.x() + 2, box.y() + box.size() - 3, j, box.y() + box.size() - 2, -19887);
                    }
                }
            }
        }
    }

    BoardScreen(Player player, AbstractContainerMenu abstractContainerMenu, BoardMenu boardMenu, Component component) {
        super(abstractContainerMenu, player.m_150109_(), component);
        this.player = player;
        this.menu = boardMenu;
        this.title = component;
    }

    @Override
    protected void m_7856_() {
        super.m_7856_();
        this.cancelDrag();
        this.trade.reset();
        this.selling = false;
        this.request();
    }

    @Override
    public void m_7861_() {
        this.cancelDrag();
        this.trade.reset();
        this.selling = false;
        this.searched = 0;
        this.state = new BoardPanel.State();
        this.notice = 0;
        this.waiting = false;
        this.ticks = 0;
        if (this.f_96541_ != null && this.f_96541_.m_91403_() != null) {
            Net.toServer("fieldBoard", "close");
        }

        super.m_7861_();
    }

    private void request() {
        this.ticks = 0;
        this.waiting = true;
        Net.toServer("fieldBoard", "view");
    }

    @Override
    protected void m_181908_() {
        super.m_181908_();
        if (this.notice > 0) {
            this.notice--;
        }

        if (this.player.f_36096_ != this.f_97732_) {
            this.cancelDrag();
        } else {
            if (this.survey() && this.state.rev > 0L && this.searched < this.menu.rows() * 5) {
                this.searched++;
            }

            if (this.trade.pending() && !this.trade.valid(this.f_97732_)) {
                this.trade.clear();
                this.warn("Предмет изменился");
                this.request();
            }

            if (++this.ticks >= (this.waiting ? 12 : 240) && this.drag == null && !this.trade.pending()) {
                this.request();
            }
        }
    }

    void update(JsonObject jsonObject) {
        if (this.player.f_36096_ == this.f_97732_ && jsonObject.get("menu").getAsInt() == this.f_97732_.f_38840_) {
            BoardPanel.State statex = BoardPanel.State.read(jsonObject);
            if (statex.rev > this.state.rev) {
                this.state = statex;
                this.waiting = false;
                this.ticks = 0;
                this.cancelDrag();
                if (this.menu.personal()) {
                    this.trade.read(jsonObject, statex.rev);
                }

                if (statex.reject) {
                    this.warn(this.selling ? "Продажа отклонена. Проверьте вещи" : "Нет места или предмет уже забрали");
                } else if (this.selling) {
                    this.notice = 0;
                }

                this.selling = false;
            }
        }
    }

    private void warn(String string) {
        this.status = string;
        this.notice = 55;
    }

    private BoardPanel.Fit fit() {
        return BoardPanel.Fit.at(this.f_96543_, this.f_96544_);
    }

    private BoardPanel panel() {
        BoardPanel boardPanel = new BoardPanel(this.player, this.menu, this.state);
        boardPanel.context();
        this.veil(boardPanel);
        return boardPanel;
    }

    private BoardPanel.Box at(double d, double e) {
        if (!this.menu.equals(BoardMenu.inspect(this.player, this.f_97732_))) {
            return null;
        } else {
            BoardPanel.Fit fit = this.fit();
            return this.panel().hit(fit.x(d), fit.y(e));
        }
    }

    private boolean can(BoardPanel.Box box) {
        if (box != null && this.drag != null && box.editable() && !this.drag.stack().m_41619_()) {
            int i = this.drag.id();
            int j = box.target();
            ItemStack itemStack = this.drag.stack();
            if (j == 1100) {
                if (this.menu.personal() && i != 1100 && !BoardMenu.pack(i) && !this.state.icons.containsKey(1100)) {
                    ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
                    return resourceLocation != null
                        && ("shootermode:field_pack".equals(resourceLocation.toString()) || "shootermode:expedition_pack".equals(resourceLocation.toString()));
                } else {
                    return false;
                }
            } else if (BoardMenu.pack(j)) {
                return i != 1100
                    && (BoardMenu.pack(i) || BoardMenu.nestable(itemStack))
                    && this.state.fits(j, BoardMenu.width(itemStack, this.turn), BoardMenu.height(itemStack, this.turn), i);
            } else if (!this.menu.movable(j)) {
                return false;
            } else {
                Slot slot = this.f_97732_.m_38853_(j);
                return !slot.m_7993_().m_41619_() && i != j
                    ? !BoardMenu.pack(i)
                        && i != 1100
                        && slot.m_5857_(itemStack)
                        && ItemStack.m_150942_(itemStack, slot.m_7993_())
                        && slot.m_7993_().m_41613_() < slot.m_5866_(itemStack)
                    : BoardMenu.canPlace(this.player, this.menu, j, itemStack, this.turn, i);
            }
        } else {
            return false;
        }
    }

    private void submit(int i, int j, boolean bl) {
        if (this.state.rev >= 1L && !this.waiting) {
            this.waiting = true;
            this.ticks = 0;
            Net.toServer("fieldBoard", this.state.rev + " " + i + " " + j + " " + (bl ? 1 : 0));
        }
    }

    private void nativeClick(BoardPanel.Box box, int i, boolean bl) {
        if (box != null
            && box.editable()
            && box.target() >= 0
            && box.target() < this.f_97732_.f_38839_.size()
            && this.f_96541_.f_91072_ != null
            && this.player.f_36096_ == this.f_97732_) {
            int j = box.id() >= 0 ? box.id() : box.target();
            ItemStack itemStack = this.f_97732_.m_142621_();
            if (!bl && BoardMenu.grid(box.raw()) && !itemStack.m_41619_()) {
                ItemStack itemStack1 = this.f_97732_.m_38853_(j).m_7993_();
                if (itemStack1.m_41619_() && !FieldGrid.fits(this.player.m_150109_(), itemStack, box.raw(), FieldGrid.turned(itemStack), -1)
                    || !itemStack1.m_41619_()
                        && (
                            FieldGrid.width(itemStack, false) > 1
                                || FieldGrid.height(itemStack, false) > 1
                                || FieldGrid.width(itemStack1, false) > 1
                                || FieldGrid.height(itemStack1, false) > 1
                        )) {
                    this.warn("Сначала освободите место");
                    return;
                }
            }

            this.f_96541_.f_91072_.m_171799_(this.f_97732_.f_38840_, j, i, bl ? ClickType.QUICK_MOVE : ClickType.PICKUP, this.player);
            this.request();
        }
    }

    private void quickOut(BoardPanel.Box box) {
        if (!box.stack().m_41619_()) {
            for (int i = 9; i < 45; i++) {
                int j = this.menu.slot(i % 36);

                for (boolean bl : new boolean[]{false, true}) {
                    if (BoardMenu.canPlace(this.player, this.menu, j, box.stack(), bl, box.id())) {
                        this.submit(box.id(), j, bl);
                        return;
                    }
                }
            }

            this.warn("Нет свободного места");
        }
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        this.cancelDrag();
        if (i != 0 && i != 1) {
            return true;
        } else {
            BoardPanel.Fit fit = this.fit();
            int j = fit.x(d);
            int k = fit.y(e);
            if (!this.menu.personal() || !this.trade.hit(j, k)) {
                this.trade.clear();
                BoardPanel.Box box = this.at(d, e);
                if (box != null && box.editable()) {
                    if (box.target() == 1100 && this.state.blocked && this.menu.personal()) {
                        if (this.f_97732_.m_142621_().m_41619_()) {
                            ClientBootstrap.sendPack("open");
                        }

                        return true;
                    } else {
                        boolean bl = BoardMenu.pack(box.target()) || box.target() == 1100;
                        if (!this.f_97732_.m_142621_().m_41619_()) {
                            if (!bl) {
                                this.nativeClick(box, i, false);
                            } else {
                                this.warn("Сначала положите предмет в свободный слот");
                            }

                            return true;
                        } else if (this.waiting || this.state.rev == 0L) {
                            this.warn("Дождитесь ответа сервера");
                            return true;
                        } else if (m_96638_()) {
                            if (bl) {
                                this.quickOut(box);
                            } else if (this.revealed() < this.menu.cargo() && box.target() >= this.menu.cargo()) {
                                this.warn("Перетащите в открытую ячейку");
                            } else {
                                this.nativeClick(box, i, true);
                            }

                            return true;
                        } else if (i != 1 && (this.menu.movable(box.id()) || bl)) {
                            if (!box.stack().m_41619_() && (bl || this.f_97732_.m_38853_(box.id()).m_8010_(this.player))) {
                                this.drag = box;
                                this.initial = box.stack().m_41777_();
                                this.px = d;
                                this.py = e;
                                this.moved = false;
                                this.turn = box.rotated();
                                return true;
                            } else {
                                return true;
                            }
                        } else {
                            if (!bl) {
                                this.nativeClick(box, i, false);
                            }

                            return true;
                        }
                    }
                } else {
                    return true;
                }
            } else if (this.waiting || !this.trade.pending()) {
                return true;
            } else if (this.trade.valid(this.f_97732_) && this.player.f_36096_ == this.f_97732_) {
                String string = this.trade.click(j, k, i);
                if (!string.isEmpty()) {
                    this.selling = true;
                    this.waiting = true;
                    this.ticks = 0;
                    Net.toServer("fieldBoard", string);
                }

                return true;
            } else {
                this.trade.clear();
                this.request();
                return true;
            }
        }
    }

    @Override
    public boolean m_7979_(double d, double e, int i, double f, double g) {
        if (this.drag != null && i == 0 && Math.abs(d - this.px) + Math.abs(e - this.py) >= 2.0) {
            this.moved = true;
        }

        return true;
    }

    @Override
    public boolean m_6348_(double d, double e, int i) {
        this.refreshDrag();
        BoardPanel.Box box = this.drag;
        if (box != null && i == 0) {
            boolean bl;
            try {
                if (this.menu.personal() && this.trade.hit(this.fit().x(d), this.fit().y(e))) {
                    if (!this.waiting && this.trade.stage(box)) {
                        this.notice = 0;
                    } else {
                        this.warn("Нет предложения или баланс полон");
                    }

                    return true;
                }

                BoardPanel.Box box1 = this.at(d, e);
                if (box1 == null || !box1.editable()) {
                    return true;
                }

                if (this.moved || box.target() != box1.target() || this.turn != box.rotated()) {
                    if (this.can(box1)) {
                        this.submit(box.id(), box1.target(), this.turn);
                        return true;
                    }

                    this.warn("Предмет здесь не помещается");
                    return true;
                }

                if (box.id() < 1000) {
                    this.nativeClick(box, 0, false);
                }

                bl = true;
            } finally {
                this.cancelDrag();
            }

            return bl;
        } else {
            this.cancelDrag();
            return true;
        }
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        if (i != 256 && (!SurvivalControls.BAG.m_90832_(i, j) || !SurvivalControls.BAG.isConflictContextAndModifierActive())) {
            if (this.trade.pending()) {
                if (i == 61 || i == 334 || i == 262) {
                    this.trade.adjust(1);
                }

                if (i == 45 || i == 333 || i == 263) {
                    this.trade.adjust(-1);
                }

                return true;
            } else if (i == 82 && !this.waiting) {
                BoardPanel.Box box = this.drag != null ? this.drag : this.at(this.mx, this.my);
                if (box != null && box.editable() && !box.stack().m_41619_() && box.id() != 1100) {
                    ItemStack itemStack = box.stack();
                    if (FieldGrid.width(itemStack, false) == FieldGrid.height(itemStack, false)
                        && BoardMenu.width(itemStack, false) == BoardMenu.height(itemStack, false)) {
                        return true;
                    } else if (this.drag != null) {
                        this.turn = !this.turn;
                        this.moved = true;
                        return true;
                    } else {
                        if (BoardMenu.pack(box.id())) {
                            BoardPanel.Icon icon = this.state.icons.get(box.id());
                            if (icon != null && this.state.fits(icon.cell(), icon.h(), icon.w(), icon.id())) {
                                this.submit(icon.id(), icon.cell(), !icon.rotated());
                            } else {
                                this.warn("Нет места для поворота");
                            }
                        } else if (BoardMenu.grid(box.raw())) {
                            this.submit(box.id(), box.id(), !box.rotated());
                        }

                        return true;
                    }
                } else {
                    return true;
                }
            } else {
                return true;
            }
        } else if (this.trade.pending()) {
            this.trade.clear();
            return true;
        } else if (this.drag != null) {
            this.cancelDrag();
            return true;
        } else {
            this.m_7379_();
            return true;
        }
    }

    @Override
    protected void m_7286_(GuiGraphics guiGraphics, float f, int i, int j) {
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.mx = i;
        this.my = j;
        if (!this.menu.equals(BoardMenu.inspect(this.player, this.f_97732_))) {
            this.cancelDrag();
            if (this.player.f_36096_ == this.f_97732_) {
                this.m_7379_();
            }
        } else {
            this.refreshDrag();
            Font font = this.f_96547_;
            BoardPanel.Fit fit = this.fit();
            BoardPanel boardPanel = this.panel();
            int k = fit.x(this.mx);
            int l = fit.y(this.my);
            BoardPanel.Box box = boardPanel.hit(k, l);
            ItemStack itemStack = this.f_97732_.m_142621_();
            this.m_280273_(guiGraphics);
            fit.start(guiGraphics);

            try {
                boardPanel.left(guiGraphics, font, k, l);
                BoardPanel.label(
                    guiGraphics,
                    font,
                    this.menu.personal() ? "ЛИЧНОЕ  /  СОЗДАНИЕ" : (this.menu.vehicle() ? "ОТСЕК  /  " : "ОБЫСК  /  ") + this.title.getString(),
                    226,
                    6,
                    208,
                    -19887
                );
                if (this.menu.personal()) {
                    BoardPanel.label(guiGraphics, font, "2 × 2                 →", 234, 25, 183, -5918561);
                } else {
                    int m = this.revealed();
                    int n = 0;

                    for (int o = 0; o < m; o++) {
                        if (!this.f_97732_.m_38853_(o).m_7993_().m_41619_()) {
                            n++;
                        }
                    }

                    String string = this.menu.vehicle()
                        ? "Занято  " + n + " / " + this.menu.cargo()
                        : (
                            this.state.rev == 0L
                                ? "Не обследовано"
                                : (
                                    m < this.menu.cargo()
                                        ? "Обыск  " + (m / this.menu.cols() + 1) + "/" + this.menu.rows() + "   Найдено  " + n
                                        : (n == 0 ? "Обследовано   Пусто" : "Найдено  " + n + " / " + this.menu.cargo())
                                )
                        );
                    BoardPanel.label(guiGraphics, font, string, 226, 22, 204, m < this.menu.cargo() ? -19887 : -5918561);
                }

                boardPanel.draw(guiGraphics, font, box, this.drag, this.can(box));
                this.progress(guiGraphics, boardPanel);
                if (this.menu.personal()) {
                    this.trade.draw(guiGraphics, font, this.drag, box, k, l, this.waiting);
                }

                BoardPanel.tile(guiGraphics, 225, 171, 210, 85, -12036541, -15459562);
                BoardPanel.label(guiGraphics, font, "Удерживайте ЛКМ для переноса", 232, 178, 197, -1447206);
                BoardPanel.label(guiGraphics, font, "Shift + ЛКМ   Быстрый перенос", 232, 192, 197, -5918561);
                BoardPanel.label(guiGraphics, font, "ПКМ   Разделить стопку", 232, 206, 197, -5918561);
                BoardPanel.label(guiGraphics, font, "R   Повернуть в сетке", 232, 220, 197, -5918561);
                BoardPanel.label(guiGraphics, font, "Esc   Отмена или выход", 232, 234, 197, -5918561);
                if (this.notice > 0) {
                    BoardPanel.label(guiGraphics, font, this.status, 226, 264, 208, -31629);
                } else if (this.waiting) {
                    BoardPanel.label(guiGraphics, font, "Синхронизация…", 226, 264, 208, -5918561);
                } else if (this.trade.pending()) {
                    BoardPanel.label(guiGraphics, font, "Проверьте количество   ·   Esc отмена", 226, 264, 208, -19887);
                } else if (this.drag != null && this.trade.hit(k, l)) {
                    BoardPanel.label(guiGraphics, font, "Отпустите для оценки", 226, 264, 208, -19887);
                } else if (this.drag != null) {
                    BoardPanel.label(
                        guiGraphics, font, this.can(box) ? "Можно положить" : "Перенос отменится", 226, 264, 208, this.can(box) ? -7549294 : -31629
                    );
                } else if (this.revealed() < this.menu.cargo()) {
                    BoardPanel.label(guiGraphics, font, "Можно брать из открытых рядов", 226, 264, 208, -5918561);
                } else if (!this.menu.personal()) {
                    BoardPanel.label(guiGraphics, font, "Броня и левая рука только для просмотра", 226, 264, 208, -5918561);
                }

                if (this.drag != null) {
                    BoardPanel.item(guiGraphics, font, this.drag.stack(), k - 9, l - 9, 18);
                    boolean bl = box != null && BoardMenu.pack(box.target());
                    int p = bl ? BoardMenu.width(this.drag.stack(), this.turn) : FieldGrid.width(this.drag.stack(), this.turn);
                    int q = bl ? BoardMenu.height(this.drag.stack(), this.turn) : FieldGrid.height(this.drag.stack(), this.turn);
                    BoardPanel.label(guiGraphics, font, p + "×" + q, k + 10, l - 6, 32, -19887);
                } else if (!itemStack.m_41619_()) {
                    BoardPanel.item(guiGraphics, font, itemStack, k - 9, l - 9, 18);
                }
            } finally {
                fit.end(guiGraphics);
            }

            if (this.drag == null && itemStack.m_41619_() && box != null && !box.stack().m_41619_()) {
                guiGraphics.m_280153_(font, box.stack(), this.mx, this.my);
            }
        }
    }
}
