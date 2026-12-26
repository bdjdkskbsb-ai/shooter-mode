package dev.shootermode.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.DeviceTransfers;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

final class BoardScreen extends AbstractContainerScreen<AbstractContainerMenu> {
    private final Player player;
    private final BoardMenu menu;
    private final Component title;
    private final boolean personalField;
    private final boolean centeredPersonal;
    BoardPanel.State state = new BoardPanel.State();
    private BoardPanel.Box drag;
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
    private boolean pendingSharedMove;
    private boolean sharedRejectNotice;
    private boolean sharedReplyAmbiguous;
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

    /** Ordinary shared native menu state may change while this screen stays open,
     * independent of whether it uses incremental search. Personal boards do not. */
    private boolean sharedMenu() {
        return !this.menu.personal();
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
            InventoryInk.icon(guiGraphics,active?FieldAtlas.SEARCH:FieldAtlas.LOCK,cell.x()+pad,cell.y()+pad,
                          size,active?InventoryInk.GOLD:0xff697869);
            if (active) InventoryInk.rect(guiGraphics,cell.x()+2,cell.y()+cell.size()-3,
                         (cell.size()-4)*(this.searched%5+1)/5,1,InventoryInk.GOLD);
        }
}

    BoardScreen(Player player, AbstractContainerMenu abstractContainerMenu, BoardMenu boardMenu, Component component) {
        super(abstractContainerMenu, player.m_150109_(), component);
        this.player = player;
        this.menu = boardMenu;
        this.title = component;
        // Freeze layout for this screen: a transient UI-sync timeout must not move hit targets mid-drag.
        this.personalField = boardMenu.personal() && FieldUiState.activeGame(Minecraft.m_91087_());
        // Presentation only; never grant a match the Survival outside-drop policy.
        this.centeredPersonal = this.personalField || boardMenu.personal() && ClientState.inMatch()
            && "ALIVE".equals(ClientState.status()) && !"ENDING".equals(ClientState.str("st"));
    }

    @Override
    protected void m_7856_() {
        super.m_7856_();
        this.cancelDrag();
        this.request();
    }

    @Override
    public void m_7861_() {
        this.cancelDrag();
        this.searched = 0;
        this.state = new BoardPanel.State();
        this.notice = 0;
        this.waiting = false;
        this.pendingSharedMove = false;
        this.sharedRejectNotice = false;
        this.sharedReplyAmbiguous = false;
        this.ticks = 0;
        if (this.f_96541_ != null && this.f_96541_.m_91403_() != null) {
            Net.toServer("fieldBoard", "close");
        }

        super.m_7861_();
    }

    private void request() {
        // The existing protocol has no request ID and can omit a reply. Once a
        // second view is requested while waiting, we cannot prove which newer
        // accepted reply belongs to a later move. Conservatively keep rejection
        // feedback on its ordinary timer for this screen, even after a view reply.
        if(this.sharedMenu() && this.waiting) this.sharedReplyAmbiguous=true;
        this.ticks = 0;
        this.waiting = true;
        // A view/recovery reply alone cannot prove a pending transfer succeeded.
        this.pendingSharedMove = false;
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

            ++this.ticks;
            // Another viewer can change an ordinary shared container before the next board
            // refresh, even on a native cargo menu without incremental search. Coalesce only
            // idle native changes: never replace an active drag or carried stack's ticket.
            boolean idle=this.drag==null && (!this.sharedMenu() || this.f_97732_.m_142621_().m_41619_());
            boolean changed = this.sharedMenu() && idle && !this.waiting && this.ticks >= 4
                && this.viewedMenuState != this.f_97732_.m_182424_();
            if (idle && (changed || this.ticks >= (this.waiting ? 12 : 240))) {
                this.request();
            }
        }
    }

    void update(JsonObject jsonObject) {
        if (this.player.f_36096_ == this.f_97732_ && jsonObject.get("menu").getAsInt() == this.f_97732_.f_38840_) {
            BoardPanel.State statex = BoardPanel.State.read(jsonObject);
            if (statex.rev > this.state.rev) {
                boolean completedSharedMove=this.pendingSharedMove && !this.sharedReplyAmbiguous;
                this.pendingSharedMove=false;
                this.state = statex;
                this.viewedMenuState = this.f_97732_.m_182424_();
                this.waiting = false;
                this.ticks = 0;
                this.cancelDrag();
                if (statex.reject) {
                    this.warn("Нет места или предмет уже забрали");
                    this.sharedRejectNotice=completedSharedMove;
                } else if (completedSharedMove && this.sharedRejectNotice) {
                    // A subsequent real acknowledged ordinary transfer supersedes the old
                    // transient denial. Periodic refreshes and unrelated warnings do not.
                    this.sharedRejectNotice=false;
                    this.notice=0;
                    this.status="";
                }

            }
        }
    }

    void recoveryDeployResult(String result) {
        if (this.personalField && ("ok".equals(result) || "invalid".equals(result) || "no_ground".equals(result))) {
            this.warn(Component.m_237115_("gui.shootermode.recovery.deploy."+result).getString());
            this.request();
        }
    }

    private void warn(String string) {
        this.status = string;
        this.notice = 55;
        this.sharedRejectNotice=false;
    }

    private BoardPanel.Fit fit() {
        return this.centeredPersonal
            ? BoardPanel.Fit.personalAt(this.f_96543_, this.f_96544_)
            : BoardPanel.Fit.at(this.f_96543_, this.f_96544_);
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

    /** Empty space inside the inventory/headers is not outside the inventory. */
    private boolean outsidePersonal(double mouseX,double mouseY) {
        if(!this.personalField || !this.menu.personal() || this.player.f_36096_!=this.f_97732_
                || !this.menu.equals(BoardMenu.inspect(this.player,this.f_97732_))) return false;
        BoardPanel.Fit fit=this.fit();
        int x=fit.x(mouseX), y=fit.y(mouseY);
        return x<0 || y<0 || x>=BoardPanel.PERSONAL_W || y>=BoardPanel.H;
    }

    private void submitOutside(String source,int button) {
        if(!this.state.outsideDropV1) {
            this.warn("Выброс недоступен в этом режиме или на этой версии сервера");
            return;
        }
        if(this.state.rev<1L || this.waiting) {
            this.warn("Дождитесь ответа сервера");
            return;
        }
        this.waiting=true;
        this.ticks=0;
        Net.toServer("fieldBoard",this.state.rev+" drop "+source+" "+button);
    }

    private void submit(int i, int j, boolean bl) {
        if (this.state.rev >= 1L && !this.waiting) {
            this.waiting = true;
            this.ticks = 0;
            this.pendingSharedMove=this.sharedMenu() && this.menu.movable(i) && this.menu.movable(j)
                && (this.menu.cargoCell(i) || this.menu.cargoCell(j));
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
            {
                BoardPanel.Box box = this.at(d, e);
                if (box != null && box.editable()) {
                    if (this.personalField && i==1 && !m_96638_() && this.f_97732_.m_142621_().m_41619_()
                            && this.menu.movable(box.id())
                            && dev.shootermode.survival.SealedRecoveryBackpack.is(box.stack())) {
                        var carry=dev.shootermode.survival.SealedRecoveryBackpack.carryId(box.stack());
                        int raw=this.menu.raw(box.id());
                        if (!this.waiting && carry!=null && raw>=0 && raw<=40) {
                            JsonObject deploy=new JsonObject();
                            deploy.addProperty("raw",raw);
                            deploy.addProperty("carry",carry.toString());
                            Net.toServer("recoveryDeploy",deploy.toString());
                            this.warn("Разложение рюкзака...");
                        }
                        return true;
                    }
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
                    // A real native carried stack is already in the server menu. Left click
                    // drops the carried amount; right click drops one. Do not select or move
                    // anything on a blank area within the panel.
                    if (box==null && outsidePersonal(d,e) && !this.f_97732_.m_142621_().m_41619_())
                        this.submitOutside("cursor",i);
                    return true;
                }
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
                BoardPanel.Box box1 = this.at(d, e);
                if (box1 == null || !box1.editable()) {
                    if(box1==null && this.moved && outsidePersonal(d,e))
                        this.submitOutside(Integer.toString(box.id()),0);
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
            if (i == 82 && !this.waiting) {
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
            InventoryInk.dim(guiGraphics);
            fit.start(guiGraphics);

            try {
                boardPanel.left(guiGraphics, font, k, l, this.centeredPersonal);
                if (!this.centeredPersonal) this.header(guiGraphics, boardPanel);
                boardPanel.draw(guiGraphics, font, box, this.drag, this.can(box), this.turn);
                this.progress(guiGraphics, boardPanel);
                if (this.centeredPersonal) {
                    this.personalFooter(guiGraphics, box);
                } else {
                    this.inspect(guiGraphics,this.drag==null?box:this.drag);
                    if (this.notice > 0) {
                        BoardPanel.label(guiGraphics, font, this.status, 226, 264, 208, -31629);
                    } else if (this.waiting) {
                        BoardPanel.label(guiGraphics, font, "Синхронизация…", 226, 264, 208, -5918561);
                    } else if (this.drag != null) {
                        BoardPanel.label(
                            guiGraphics, font, this.can(box) ? "Можно положить" : "Перенос отменится", 226, 264, 208, this.can(box) ? -7549294 : -31629
                        );
                    } else if (this.revealed() < this.menu.cargo()) {
                        BoardPanel.label(guiGraphics, font, "Можно брать из открытых рядов", 226, 264, 208, -5918561);
                    } else if (!this.menu.personal()) {
                        BoardPanel.label(guiGraphics, font, "Броня и левая рука только для просмотра", 226, 264, 208, -5918561);
                    }
                }

                if (this.drag != null) {
                    InventoryInk.cursor(guiGraphics, font, this.drag.stack(), k, l, this.turn);
                    boolean bl = box != null && BoardMenu.pack(box.target());
                    int p = bl ? BoardMenu.width(this.drag.stack(), this.turn) : FieldGrid.width(this.drag.stack(), this.turn);
                    int q = bl ? BoardMenu.height(this.drag.stack(), this.turn) : FieldGrid.height(this.drag.stack(), this.turn);
                    BoardPanel.label(guiGraphics, font, p + "×" + q, k + (FieldLoadout.gun(this.drag.stack()) ? p * 9 + 2 : 10), l - 6, 32, -19887);
                } else if (!itemStack.m_41619_()) {
                    InventoryInk.cursor(guiGraphics, font, itemStack, k, l, FieldGrid.turned(itemStack));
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

    /** Small status/context strip below the last backpack cell (exclusive end y=290). */
    private void personalFooter(GuiGraphics g, BoardPanel.Box cell) {
        String detail = "";
        String name = "";
        int color = InventoryInk.QUIET;
        if (this.notice > 0) {
            detail = this.status;
            color = InventoryInk.ALERT;
        } else if (this.waiting) {
            detail = "Синхронизация…";
        } else if (this.drag != null) {
            boolean allowed = this.can(cell);
            detail = allowed ? "Можно положить" : "Перенос отменится";
            color = allowed ? InventoryInk.VALID : InventoryInk.ALERT;
        } else if (cell != null && !cell.stack().m_41619_()) {
            int w = cell.width(), h = cell.height();
            if(this.personalField && this.menu.movable(cell.id())
                    && dev.shootermode.survival.SealedRecoveryBackpack.is(cell.stack())) {
                detail="ПКМ — разложить";
                color=InventoryInk.GOLD;
            } else if(cell.raw()==2 && FieldLoadout.ordinaryThirdMismatch(cell.stack())) {
                detail=Component.m_237115_("gui.shootermode.reserved.recovery_short").getString();
                color=InventoryInk.ALERT;
            } else if (cell.compressed(this.menu)) {
                detail = "Нужно место   " + FieldGrid.width(cell.stack(), cell.rotated()) + " × " + FieldGrid.height(cell.stack(), cell.rotated());
                color = InventoryInk.GOLD;
            } else {
                name = cell.stack().m_41786_().getString();
                detail = cell.stack().m_41613_() + " шт.";
                if (BoardMenu.grid(cell.raw()) || BoardMenu.pack(cell.target()) || FieldLoadout.pocket(cell.raw()))
                    detail += "   ·   " + w + " × " + h;
                if (FieldLoadout.pocket(cell.raw())) detail += "   ·   " + PocketActions.label(cell.raw());
            }
        } else if (cell != null && FieldLoadout.pocket(cell.raw())) {
            detail = "Карман   ·   " + PocketActions.label(cell.raw());
        }
        if (!detail.isEmpty()) {
            float max = BoardPanel.PERSONAL_W-20;
            if (name.isEmpty()) InventoryInk.type(g, detail, 10, 291.5f, max, 6f, color, true);
            else {
                float infoWidth = Math.min(max/2, InventoryInk.width(detail,6f,true));
                this.personalName(g,name,max-infoWidth-5);
                InventoryInk.right(g,detail,BoardPanel.PERSONAL_W-10,291.5f,infoWidth,6f,color,true);
            }
        }
        String hints = "ЛКМ перенос · ПКМ ½ · R поворот · Shift+ЛКМ быстро · Esc";
        float max = BoardPanel.PERSONAL_W-20;
        float cap = Math.min(5.2f, 5.2f*max/Math.max(1f, InventoryInk.width(hints,5.2f,false)));
        InventoryInk.center(g,hints,BoardPanel.PERSONAL_W/2f,298,max,cap,InventoryInk.QUIET,false);
    }

    /** Preserve ordinary hover naming, including non-atlas scripts, within the compact line. */
    private void personalName(GuiGraphics g, String name, float width) {
        if (name.chars().allMatch(c -> FieldAtlas.CHARS.indexOf(c)>=0)) {
            InventoryInk.type(g,name,10,291.5f,width,6f,InventoryInk.PAPER,true);
            return;
        }
        g.m_280262_();
        var pose = g.m_280168_();
        pose.m_85836_();
        try {
            pose.m_85837_(10,291.5,0);
            pose.m_85841_(.65f,.65f,1f);
            g.m_280056_(this.f_96547_,this.f_96547_.m_92834_(name,(int)(width/.65f)),0,0,InventoryInk.PAPER,false);
            g.m_280262_();
        } finally {
            pose.m_85849_();
        }
    }

    private void header(GuiGraphics g, BoardPanel panel) {
        boolean own=this.menu.personal();
        int symbol=own?FieldAtlas.PACK:this.menu.vehicle()?FieldAtlas.CHEST:FieldAtlas.SEARCH;
        String title=own?"СНАРЯЖЕНИЕ":this.menu.vehicle()?"ОТСЕК":"ОБЫСК";
        InventoryInk.icon(g,symbol,225,4,13,InventoryInk.GOLD);
        InventoryInk.head(g,title,242,7,130,InventoryInk.PAPER);
        InventoryInk.rect(g,226,17,208,1,0x73536052);
        if (own) {
            InventoryInk.panel(g,225,29,210,134,0x95101814,InventoryInk.LINE);
            InventoryInk.icon(g,FieldAtlas.PACK,318,47,24,InventoryInk.OLIVE);
            InventoryInk.center(g,"ВЫЛАЗКА",330,77,190,7.5f,InventoryInk.PAPER,true);
            InventoryInk.center(g,"Торговля доступна до выхода в мир",330,94,190,6.6f,InventoryInk.QUIET,false);
            InventoryInk.center(g,"Переносите вещи между секциями",330,109,194,6.5f,InventoryInk.QUIET,false);
            return;
        }
        int opened=this.revealed(), total=this.menu.cargo(), found=0;
        // Native chests/barrels count exactly the items shown by the already-masked
        // panel, not a raw anchor whose larger footprint still crosses a hidden row.
        if (this.f_97732_.getClass() == ChestMenu.class && this.survey()) {
            for (BoardPanel.Box cell : panel.cells) {
                if (cell.first() && this.menu.cargoCell(cell.target()) && cell.id() == cell.target()
                    && !cell.stack().m_41619_()) found++;
            }
        } else {
            // Preserve the existing count in other container contexts.
            for (int slot=0;slot<opened;slot++) {
                if (!this.f_97732_.m_38853_(slot).m_7993_().m_41619_()) found++;
            }
        }
        boolean busy=opened<total;
        InventoryInk.right(g,this.title.getString(),434,7,128,6.8f,InventoryInk.QUIET,false);
        String status=busy?(this.state.rev==0L?"Ожидание данных":"Ряд "+(opened/this.menu.cols()+1)+" / "+this.menu.rows()):
            this.menu.vehicle()?"Доступно":found==0?"Пусто":"Обследовано";
        InventoryInk.text(g,status,226,22,116,busy?InventoryInk.GOLD:InventoryInk.OLIVE);
        InventoryInk.right(g,(this.menu.vehicle()?"Занято  ":"Найдено  ")+found,434,22,90,6.8f,InventoryInk.PAPER,true);
        InventoryInk.rect(g,226,33,208,2,InventoryInk.LINE);
        InventoryInk.rect(g,226,33,208*opened/Math.max(total,1),2,busy?InventoryInk.GOLD:InventoryInk.OLIVE);
    }

    private void inspect(GuiGraphics g, BoardPanel.Box cell) {
        InventoryInk.panel(g,225,172,210,33,0xb0111813,InventoryInk.LINE);
        boolean full=cell!=null && !cell.stack().m_41619_();
        if (full) {
            boolean gun = FieldLoadout.gun(cell.stack());
            int preview = gun ? 82 : 22;
            InventoryInk.draw(g,this.f_96547_,cell.stack(),228,174,preview,29,false);
            int textX = 234 + preview;
            InventoryInk.head(g,cell.stack().m_41786_().getString(),textX,179,428-textX,InventoryInk.PAPER);
            int w = gun ? FieldGrid.width(cell.stack(), cell.rotated()) : cell.width();
            int h = gun ? FieldGrid.height(cell.stack(), cell.rotated()) : cell.height();
            String line=cell.stack().m_41613_()+" шт.   ·   "+w+" × "+h;
            if (FieldLoadout.pocket(cell.raw())) line += "   ·   " + PocketActions.label(cell.raw());
            if (cell.compressed(menu)) {
                line = "Нужно место   " + FieldGrid.width(cell.stack(), cell.rotated()) + " × "
                    + FieldGrid.height(cell.stack(), cell.rotated());
            }
            InventoryInk.text(g,line,textX,192,428-textX,cell.compressed(menu) ? InventoryInk.GOLD : InventoryInk.QUIET);
        } else if (cell != null && FieldLoadout.pocket(cell.raw())) {
            InventoryInk.icon(g,FieldAtlas.HEALTH,233,179,18,InventoryInk.OLIVE);
            InventoryInk.head(g,"Карман   ·   "+PocketActions.label(cell.raw()),257,179,170,InventoryInk.PAPER);
            InventoryInk.text(g,"Пластина, аптечка или граната",257,192,172,InventoryInk.QUIET);
        } else {
            boolean hidden=cell!=null && this.concealed(cell.target());
            InventoryInk.icon(g,hidden?FieldAtlas.LOCK:FieldAtlas.SEARCH,233,179,18,InventoryInk.SOFT);
            InventoryInk.text(g,hidden?"Идёт обыск ряда":"Наведите курсор на предмет",258,185,168,InventoryInk.QUIET);
        }
        InventoryInk.hint(g,226,213,97,"ЛКМ","Перенести");
        InventoryInk.hint(g,328,213,107,"ПКМ","Разделить");
        InventoryInk.hint(g,226,231,97,"R","Повернуть");
        InventoryInk.hint(g,328,231,107,"Shift + ЛКМ","Быстро");
        InventoryInk.rect(g,226,253,208,1,InventoryInk.LINE);
        InventoryInk.hint(g,226,282,100,"Esc",this.drag!=null?"Отменить":"Закрыть");
        if (full && this.drag == null && FieldLoadout.gun(cell.stack())) {
            InventoryInk.hint(g,328,282,106,"Shift","Свойства");
        }
    }

    // This screen projects slots independently of the inherited container rectangle.
    // Tell Forge recipe overlays that both screen columns belong to the inventory.
    @Override public int getGuiLeft() { return 0; }
    @Override public int getGuiTop() { return 0; }
    @Override public int getXSize() { return this.f_96543_; }
    @Override public int getYSize() { return this.f_96544_; }
}
