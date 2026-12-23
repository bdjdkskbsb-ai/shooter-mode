package dev.shootermode.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.DeviceTransfers;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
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
    private int viewedMenuState;
    private int notice;
    private boolean moved;
    private boolean picked;
    private boolean turn;
    private boolean waiting;
    private String status = "";
    private static final int ROW_TICKS = 5;
    private int searched;

    private void cancelDrag() {
        this.drag = null;
        this.picked = false;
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
                if (this.concealed(box.target()) || menu.cargoCell(box.target())
                        && box.id() + (box.height() - 1) * menu.cols() + box.width() > revealed()) {
                    boardPanel.cells
                        .set(i, new BoardPanel.Box(-1, box.target(), -1, box.x(), box.y(), box.size(), ItemStack.f_41583_, 1, 1, false, false, false));
                }
            }
        }
    }

    private void progress(GuiGraphics guiGraphics, BoardPanel boardPanel) {
        int first=this.revealed();
        if (first>=this.menu.cargo()) return;
        for (BoardPanel.Box cell:boardPanel.cells) {
            if (!this.concealed(cell.target())) continue;
            boolean active=this.state.rev>0 && cell.target()<first+this.menu.cols();
            int size=Math.min(cell.size()-4,11);
            float pad=(cell.size()-size)/2f;
            FieldInk.icon(guiGraphics,active?FieldAtlas.SEARCH:FieldAtlas.LOCK,cell.x()+pad,cell.y()+pad,
                          size,active?FieldInk.GOLD:0xff697869);
            if (active) FieldInk.rect(guiGraphics,cell.x()+2,cell.y()+cell.size()-3,
                         (cell.size()-4)*(this.searched%5+1)/5,1,FieldInk.GOLD);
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

            ++this.ticks;
            // Another viewer can change the vanilla container before the next board refresh.
            // Coalesce changes and keep any in-progress drag bound to its original ticket.
            boolean changed = this.survey() && !this.waiting && this.ticks >= 4
                && this.viewedMenuState != this.f_97732_.m_182424_();
            if ((changed || this.ticks >= (this.waiting ? 12 : 240)) && this.drag == null && !this.trade.pending()) {
                this.request();
            }
        }
    }

    void update(JsonObject jsonObject) {
        if (this.player.f_36096_ == this.f_97732_ && jsonObject.get("menu").getAsInt() == this.f_97732_.f_38840_) {
            BoardPanel.State statex = BoardPanel.State.read(jsonObject);
            if (statex.rev > this.state.rev) {
                this.state = statex;
                this.viewedMenuState = this.f_97732_.m_182424_();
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
            if (!FieldLoadout.accepts(box.raw(), itemStack)) return false;
            if (menu.cargoCell(j) && j + (FieldGrid.height(itemStack, turn) - 1) * menu.cols()
                    + FieldGrid.width(itemStack, turn) > revealed()) return false;
            if (DeviceTransfers.device(j)) {
                return i != j && box.stack().m_41619_() && DeviceTransfers.accepts(j, itemStack);
            }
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
            if (!itemStack.m_41619_()) {
                if (!FieldLoadout.accepts(box.raw(), itemStack) || !box.first()
                        || menu.cargoCell(j) && !BoardMenu.canPlace(player, menu, j, itemStack, FieldGrid.turned(itemStack), -1)
                            && !ItemStack.m_150942_(box.stack(), itemStack)) {
                    warn("Выберите подходящую свободную ячейку");
                    return;
                }
            }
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

    private boolean tryMove(BoardPanel.Box from, int dst) {
        if (from.id() == dst || !menu.movable(dst)) return false;
        ItemStack stack = from.stack();
        if (!FieldLoadout.accepts(menu.raw(dst), stack)) return false;
        Slot target = this.f_97732_.m_38853_(dst);
        if (!BoardMenu.pack(from.id()) && from.id() != BoardMenu.WORN && !target.m_7993_().m_41619_()
                && ItemStack.m_150942_(target.m_7993_(), stack) && target.m_5857_(stack)
                && target.m_7993_().m_41613_() < target.m_5866_(stack)) {
            submit(from.id(), dst, false);
            return true;
        }
        for (boolean rotated : new boolean[]{false, true}) {
            if (menu.cargoCell(dst) && dst + (FieldGrid.height(stack, rotated) - 1) * menu.cols()
                    + FieldGrid.width(stack, rotated) > revealed()) continue;
            if (BoardMenu.canPlace(player, menu, dst, stack, rotated, from.id())) {
                submit(from.id(), dst, rotated);
                return true;
            }
        }
        return false;
    }

    private void quickOut(BoardPanel.Box box) {
        if (box.stack().m_41619_()) return;
        if (!menu.personal() && box.raw() >= 0) {
            for (int i = 0; i < revealed(); i++) if (tryMove(box, i)) return;
        } else {
            if (box.raw() < 0 || BoardMenu.grid(box.raw())) {
                if (FieldLoadout.supply(box.stack())) {
                    for (int i = 3; i < 9; i++) if (tryMove(box, menu.slot(i))) return;
                } else if (FieldLoadout.weapon(box.stack())) {
                    for (int i = 0; i < 3; i++) if (tryMove(box, menu.slot(i))) return;
                }
            }
            if (menu.personal() && BoardMenu.grid(box.raw()) && !BoardMenu.pack(box.id())
                    && BoardMenu.nestable(box.stack())) {
                for (int cell = 1000; cell < 1000 + state.rows * 9; cell++) {
                    for (boolean rotated : new boolean[]{false, true}) {
                        if (state.fits(cell, BoardMenu.width(box.stack(),rotated), BoardMenu.height(box.stack(),rotated), -1)) {
                            submit(box.id(), cell, rotated);
                            return;
                        }
                    }
                }
            }
            for (int i = 9; i < 36; i++) if (tryMove(box, menu.slot(i))) return;
            if (tryMove(box, menu.slot(2))) return;
        }
        warn("Нет свободного места");
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        if (picked && drag != null) {
            moved = true;
            return m_6348_(d, e, i);
        }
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
                        boolean device = DeviceTransfers.device(box.target());
                        boolean bl = device || BoardMenu.pack(box.target()) || box.target() == 1100;
                        if (device && !this.waiting && this.state.rev > 0L) {
                            ItemStack cursor = this.f_97732_.m_142621_();
                            if (!cursor.m_41619_() && box.stack().m_41619_() && DeviceTransfers.accepts(box.target(), cursor)) {
                                this.submit(DeviceTransfers.CURSOR, box.target(), false);
                                return true;
                            }
                            if (cursor.m_41619_() && (box.stack().m_41619_() || i == 1)) {
                                if (!box.stack().m_41619_() || this.state.active == box.target() - 1100) {
                                    this.submit(box.target(), box.target(), false);
                                } else {
                                    this.warn("Перетащите устройство в ячейку");
                                }
                                return true;
                            }
                        }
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
                            if (bl || this.menu.movable(box.id())) {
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
                            if (!bl && (!menu.movable(box.id()) || box.stack().m_41741_() > 1)) {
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

                if (DeviceTransfers.device(box.id())) {
                    this.submit(box.id(), box.id(), false);
                } else if (box.id() >= 1000 || box.stack().m_41741_() == 1) {
                    // Click-to-place uses the same revision-checked transfer as a drag.
                    picked = true;
                } else {
                    this.nativeClick(box, 0, false);
                }
                bl = true;
            } finally {
                if (!picked || moved) this.cancelDrag();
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
                        } else if (menu.rotates(box.id())) {
                            if (menu.cargoCell(box.id()) && box.id() + (FieldGrid.height(itemStack, !box.rotated()) - 1)
                                    * menu.cols() + FieldGrid.width(itemStack, !box.rotated()) > revealed()) {
                                warn("Дождитесь окончания обыска");
                            } else this.submit(box.id(), box.id(), !box.rotated());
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
            FieldInk.dim(guiGraphics);
            fit.start(guiGraphics);

            try {
                boardPanel.left(guiGraphics, font, k, l);
                this.header(guiGraphics);
                boardPanel.draw(guiGraphics, font, box, this.drag, this.can(box), this.turn);
                this.progress(guiGraphics, boardPanel);
                if (this.menu.personal()) {
                    this.trade.draw(guiGraphics, font, this.drag, box, k, l, this.waiting);
                }

                this.inspect(guiGraphics,this.drag==null?box:this.drag);
                if (this.notice > 0) {
                    BoardPanel.label(guiGraphics, font, this.status, 226, 264, 208, -31629);
                } else if (this.waiting) {
                    BoardPanel.label(guiGraphics, font, "Синхронизация…", 226, 264, 208, -5918561);
                } else if (this.trade.pending()) {
                    BoardPanel.label(guiGraphics, font, "Проверьте количество   ·   Esc отмена", 226, 264, 208, -19887);
                } else if (this.menu.personal() && this.drag != null && this.trade.hit(k, l)) {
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
                    FieldItemPreview.cursor(guiGraphics, font, this.drag.stack(), k, l, this.turn);
                    boolean bl = box != null && BoardMenu.pack(box.target());
                    int p = bl ? BoardMenu.width(this.drag.stack(), this.turn) : FieldGrid.width(this.drag.stack(), this.turn);
                    int q = bl ? BoardMenu.height(this.drag.stack(), this.turn) : FieldGrid.height(this.drag.stack(), this.turn);
                    BoardPanel.label(guiGraphics, font, p + "×" + q, k + (FieldLoadout.gun(this.drag.stack()) ? p * 9 + 2 : 10), l - 6, 32, -19887);
                } else if (!itemStack.m_41619_()) {
                    FieldItemPreview.cursor(guiGraphics, font, itemStack, k, l, FieldGrid.turned(itemStack));
                }
            } finally {
                fit.end(guiGraphics);
            }

            if (this.drag == null && itemStack.m_41619_() && box != null && !box.stack().m_41619_()
                    && (!FieldLoadout.gun(box.stack()) || m_96638_())) {
                guiGraphics.m_280153_(font, box.stack(), this.mx, this.my);
            }
        }
    }

    private void header(GuiGraphics g) {
        boolean own=this.menu.personal();
        int symbol=own?FieldAtlas.CRAFT:this.menu.vehicle()?FieldAtlas.CHEST:FieldAtlas.SEARCH;
        String title=own?"ПОЛЕВАЯ СБОРКА":this.menu.vehicle()?"ОТСЕК":"ОБЫСК";
        FieldInk.icon(g,symbol,225,4,13,FieldInk.GOLD);
        FieldInk.head(g,title,242,7,130,FieldInk.PAPER);
        FieldInk.rect(g,226,17,208,1,0x73536052);
        if (own) {
            FieldInk.right(g,"2 × 2",434,7,58,6.7f,FieldInk.OLIVE,true);
            FieldInk.type(g,"МАТЕРИАЛЫ",234,29,59,6.3f,FieldInk.OLIVE,true);
            FieldInk.type(g,"РЕЗУЛЬТАТ",298,29,111,6.3f,FieldInk.OLIVE,true);
            FieldInk.icon(g,FieldAtlas.NEXT,276,55,14,FieldInk.GOLD);
            FieldInk.text(g,"Положите материалы",328,52,100,FieldInk.QUIET);
            FieldInk.text(g,"в сетку слева",328,65,100,FieldInk.QUIET);
            return;
        }
        int opened=this.revealed(), total=this.menu.cargo(), found=0;
        // The summary is derived only from rows whose search has already completed.
        for (int slot=0;slot<opened;slot++) {
            if (!this.f_97732_.m_38853_(slot).m_7993_().m_41619_()) found++;
        }
        boolean busy=opened<total;
        FieldInk.right(g,this.title.getString(),434,7,128,6.8f,FieldInk.QUIET,false);
        String status=busy?(this.state.rev==0L?"Ожидание данных":"Ряд "+(opened/this.menu.cols()+1)+" / "+this.menu.rows()):
            this.menu.vehicle()?"Доступно":found==0?"Пусто":"Обследовано";
        FieldInk.text(g,status,226,22,116,busy?FieldInk.GOLD:FieldInk.OLIVE);
        FieldInk.right(g,(this.menu.vehicle()?"Занято  ":"Найдено  ")+found,434,22,90,6.8f,FieldInk.PAPER,true);
        FieldInk.rect(g,226,33,208,2,FieldInk.LINE);
        FieldInk.rect(g,226,33,208*opened/Math.max(total,1),2,busy?FieldInk.GOLD:FieldInk.OLIVE);
    }

    private void inspect(GuiGraphics g, BoardPanel.Box cell) {
        FieldInk.panel(g,225,172,210,33,0xb0111813,FieldInk.LINE);
        boolean full=cell!=null && !cell.stack().m_41619_();
        if (full) {
            boolean gun = FieldLoadout.gun(cell.stack());
            int preview = gun ? 82 : 22;
            FieldItemPreview.draw(g,this.f_96547_,cell.stack(),228,174,preview,29,false);
            int textX = 234 + preview;
            FieldInk.head(g,cell.stack().m_41786_().getString(),textX,179,428-textX,FieldInk.PAPER);
            int w = gun ? FieldGrid.width(cell.stack(), cell.rotated()) : cell.width();
            int h = gun ? FieldGrid.height(cell.stack(), cell.rotated()) : cell.height();
            String line=cell.stack().m_41613_()+" шт.   ·   "+w+" × "+h;
            if (FieldLoadout.pocket(cell.raw())) line += "   ·   " + PocketActions.label(cell.raw());
            if (cell.compressed(menu)) {
                line = "Нужно место   " + FieldGrid.width(cell.stack(), cell.rotated()) + " × "
                    + FieldGrid.height(cell.stack(), cell.rotated());
            }
            FieldInk.text(g,line,textX,192,428-textX,cell.compressed(menu) ? FieldInk.GOLD : FieldInk.QUIET);
        } else if (cell != null && FieldLoadout.pocket(cell.raw())) {
            FieldInk.icon(g,FieldAtlas.HEALTH,233,179,18,FieldInk.OLIVE);
            FieldInk.head(g,"Карман   ·   "+PocketActions.label(cell.raw()),257,179,170,FieldInk.PAPER);
            FieldInk.text(g,"Пластина, аптечка или граната",257,192,172,FieldInk.QUIET);
        } else {
            boolean hidden=cell!=null && this.concealed(cell.target());
            FieldInk.icon(g,hidden?FieldAtlas.LOCK:FieldAtlas.SEARCH,233,179,18,FieldInk.SOFT);
            FieldInk.text(g,hidden?"Идёт обыск ряда":"Наведите курсор на предмет",258,185,168,FieldInk.QUIET);
        }
        FieldInk.hint(g,226,213,97,"ЛКМ","Перенести");
        FieldInk.hint(g,328,213,107,"ПКМ","Разделить");
        FieldInk.hint(g,226,231,97,"R","Повернуть");
        FieldInk.hint(g,328,231,107,"Shift + ЛКМ","Быстро");
        FieldInk.rect(g,226,253,208,1,FieldInk.LINE);
        FieldInk.hint(g,226,282,100,"Esc",this.trade.pending()||this.drag!=null?"Отменить":"Закрыть");
        if (full && this.drag == null && FieldLoadout.gun(cell.stack())) {
            FieldInk.hint(g,328,282,106,"Shift","Свойства");
        }
    }

    // This screen projects slots independently of the inherited container rectangle.
    // Tell Forge recipe overlays that both screen columns belong to the inventory.
    @Override public int getGuiLeft() { return 0; }
    @Override public int getGuiTop() { return 0; }
    @Override public int getXSize() { return this.f_96543_; }
    @Override public int getYSize() { return this.f_96544_; }
}
