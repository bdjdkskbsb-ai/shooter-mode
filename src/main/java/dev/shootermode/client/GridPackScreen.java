package dev.shootermode.client;

import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.survival.pack.GridPackMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** The B menu uses its own synchronized pack slots. Share the G panel and keep the original grid packet. */
final class GridPackScreen extends AbstractContainerScreen<GridPackMenu> {
    private static final BoardMenu PERSONAL = new BoardMenu(0, 0, false);
    private final Inventory inventory;
    private final boolean ground;
    private int searched;

    private BoardSurvey survey(){
        return new BoardSurvey(new BoardMenu(9,f_97732_.rows(),false),f_97732_,searched,1,m_96636_(),f_96547_,source,BoardMenu.BAG);
    }
    private BoardPanel.Box source;
    private ItemStack initial = ItemStack.f_41583_;
    private int revision;
    private int mouseX, mouseY;
    private boolean turn, picked;
    private String notice = "";
    private int noticeTicks;

    GridPackScreen(GridPackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.inventory = inventory;
        ground=GridPackMenu.GROUND_TITLE.equals(title.getString());
    }

    private BoardPanel panel() {
        BoardPanel.State state = BoardPanel.State.fromPack(f_97732_);
        if (source != null) {
            ItemStack now = BoardMenu.pack(source.id()) ? f_97732_.inPack(source.id() - BoardMenu.BAG)
                : inventory.m_8020_(PERSONAL.raw(source.id()));
            if (state.blocked || f_97732_.revision() != revision || !ItemStack.m_41728_(now, initial)) {
                cancel();
                warn("Содержимое изменилось");
            }
        }
        if(!ground)return new BoardPanel(inventory.f_35978_, PERSONAL, state);
        BoardPanel board=new BoardPanel(inventory.f_35978_,PERSONAL,state,true);
        board.groundCells(state);
        survey().veil(board);
        return board;
    }

    private BoardPanel.Fit fit() {
        return BoardPanel.Fit.at(f_96543_, f_96544_);
    }

    private void cancel() {
        source = null;
        initial = ItemStack.f_41583_;
        picked = false;
        turn = false;
    }

    private void warn(String message) {
        notice = message;
        noticeTicks = 35;
    }

    private boolean can(BoardPanel.State state, BoardPanel.Box to) {
        if (state.blocked || to == null || !to.editable() || source == null || f_97732_.revision() != revision) return false;
        if (BoardMenu.pack(to.target())) {
            if(ground && (to.target()-BoardMenu.BAG+(BoardMenu.height(initial,turn)-1)*9
                    +BoardMenu.width(initial,turn)>survey().revealed()))return false;
            return (BoardMenu.pack(source.id()) || BoardMenu.nestable(initial))
                && state.fits(to.target(), BoardMenu.width(initial, turn), BoardMenu.height(initial, turn), source.id());
        }
        if (to.raw() < 0 || to.raw() >= 36) return false;
        if (!BoardMenu.pack(source.id())) {
            // The B screen displays the same personal inventory sections as G.
            return f_97732_.canMovePersonal(PERSONAL.raw(source.id()), to.raw(), turn);
        }
        return to.stack().m_41619_() && FieldLoadout.accepts(to.raw(), initial)
            && (!BoardMenu.grid(to.raw()) || FieldGrid.fits(inventory, initial, to.raw(), turn, -1));
    }

    private void submit(BoardPanel.Box to) {
        boolean fromBag = BoardMenu.pack(source.id()), toBag = BoardMenu.pack(to.target());
        int from = fromBag ? source.id() - BoardMenu.BAG : PERSONAL.raw(source.id());
        int dst = toBag ? to.target() - BoardMenu.BAG : to.raw();
        int op = fromBag ? (toBag ? 2 : 1) : (toBag ? 0 : 3);
        Net.toServer("survivalPack", "{\"a\":\"grid\",\"id\":" + f_97732_.f_38840_ + ",\"rev\":" + revision
            + ",\"op\":" + op + ",\"src\":" + from + ",\"dst\":" + dst + ",\"rot\":" + (turn ? 1 : 0) + "}");
        cancel();
    }

    private void start(BoardPanel.Box from) {
        source = from;
        initial = from.stack().m_41777_();
        turn = from.rotated();
        revision = f_97732_.revision();
        noticeTicks = 0;
    }

    private void quick(BoardPanel board) {
        boolean bag = BoardMenu.pack(source.id());
        for (int pass = 0; pass < (bag ? 3 : 1); pass++) {
            for (BoardPanel.Box target : board.cells) {
                if (bag == BoardMenu.pack(target.target())) continue;
                if (bag) {
                    int raw = target.raw();
                    boolean preferred = FieldLoadout.pocket(raw) && FieldLoadout.supply(initial)
                        || raw >= 0 && raw < 3 && FieldLoadout.weapon(initial);
                    // Keep the existing supply and grid priorities. Try other pockets last.
                    if (pass == 0 && !preferred) continue;
                    if (pass == 1 && !BoardMenu.grid(raw)) continue;
                    if (pass == 2 && (preferred || !FieldLoadout.pocket(raw))) continue;
                }
                for (int i = 0; i < 2; i++) {
                    if (can(board.state, target)) {
                        submit(target);
                        return;
                    }
                    turn = !turn;
                }
            }
        }
        cancel();
        warn("Нет подходящего места");
    }

    @Override public boolean m_6375_(double x, double y, int button) {
        if (button != 0) {
            cancel();
            return true;
        }
        BoardPanel board = panel();
        BoardPanel.Fit fit = fit();
        BoardPanel.Box from = board.hit(fit.x(x), fit.y(y));
        if (picked) return m_6348_(x, y, button);
        if (!board.state.blocked && from != null && from.editable() && !from.stack().m_41619_()) {
            start(from);
            if (m_96638_()) quick(board);
        }
        return true;
    }

    @Override public boolean m_7979_(double x, double y, int button, double dx, double dy) {
        return true;
    }

    @Override public boolean m_6348_(double x, double y, int button) {
        BoardPanel board = panel();
        if (source == null || button != 0) return true;
        BoardPanel.Fit fit = fit();
        BoardPanel.Box to = board.hit(fit.x(x), fit.y(y));
        if (!picked && to != null && source.target() == to.target() && source.rotated() == turn) {
            picked = true;
        } else if (can(board.state, to)) {
            submit(to);
        } else {
            if (to != null && to.id() != source.id()) warn("Предмет здесь не помещается");
            cancel();
        }
        return true;
    }

    @Override public boolean m_7933_(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE || ClientBootstrap.OPEN_PACK.m_90832_(key, scan)
                || SurvivalControls.BAG.m_90832_(key, scan) || f_96541_.f_91066_.f_92092_.m_90832_(key, scan)) {
            if (source != null) cancel();
            else m_7379_();
        } else if (key == GLFW.GLFW_KEY_R) {
            BoardPanel board = panel();
            if (source != null) {
                turn = !turn;
            } else {
                BoardPanel.Fit fit = fit();
                BoardPanel.Box box = board.hit(fit.x(mouseX), fit.y(mouseY));
                if (box != null && BoardMenu.pack(box.id()) && box.width() != box.height()) {
                    start(box);
                    turn = !turn;
                    BoardPanel.Icon icon = board.state.icons.get(box.id());
                    for (BoardPanel.Box to : board.cells) {
                        if (to.target() == icon.cell() && can(board.state, to)) {
                            submit(to);
                            return true;
                        }
                    }
                    cancel();
                    warn("Нет места для поворота");
                }
            }
        }
        return true;
    }

    @Override protected void m_181908_() {
        super.m_181908_();
        if (noticeTicks > 0) noticeTicks--;
        if(ground && searched<f_97732_.rows()*BoardSurvey.ROW_TICKS && !BoardPanel.State.fromPack(f_97732_).blocked)searched++;
    }

    @Override protected void m_7286_(GuiGraphics g, float partial, int x, int y) {}

    @Override public void m_88315_(GuiGraphics g, int x, int y, float partial) {
        mouseX = x;
        mouseY = y;
        BoardPanel board = panel();
        BoardPanel.Fit fit = fit();
        int localX = fit.x(x), localY = fit.y(y);
        BoardPanel.Box hover = board.hit(localX, localY);
        boolean valid = can(board.state, hover);
        InventoryInk.dim(g);
        fit.start(g);
        try {
            board.left(g, f_96547_, localX, localY);
            board.draw(g, f_96547_, hover, source, valid, turn);
            if(ground){
                BoardSurvey view=survey();
                view.header(g,board);
                view.progress(g,board);
                view.inspect(g,source==null?hover:source);
                String status=noticeTicks>0?notice:board.state.recovery?"Только извлечение":
                    source!=null?(valid?"Можно положить":"Перенос отменится"):
                    view.revealed()<f_97732_.packedCells()?"Можно брать из открытых рядов":"Броня и левая рука только для просмотра";
                BoardPanel.label(g,f_96547_,status,226,264,208,noticeTicks>0?BoardPanel.RED:BoardPanel.DIM);
                if(source!=null)InventoryInk.cursor(g,f_96547_,initial,localX,localY,turn);
                return;
            }
            InventoryInk.icon(g, FieldAtlas.PACK, 225, 4, 13, InventoryInk.GOLD);
            InventoryInk.head(g, m_96636_().getString(), 242, 7, 146, InventoryInk.PAPER);
            InventoryInk.right(g, "9 × " + f_97732_.rows(), 434, 7, 44, 6.7f, InventoryInk.OLIVE, true);
            InventoryInk.rect(g, 226, 17, 208, 1, InventoryInk.LINE);
            InventoryInk.panel(g, 226, 30, 208, 112, 0x9d0c130f, InventoryInk.LINE);
            InventoryInk.contours(g, 227, 31, 206, 110, 0x56657c60);
            BoardPanel.Box show = source == null ? hover : source;
            if (show == null || show.stack().m_41619_()) {
                InventoryInk.icon(g, FieldAtlas.SEARCH, 313, 59, 34, InventoryInk.OLIVE);
                InventoryInk.center(g, "Наведите курсор на предмет", 330, 107, 193, 6.75f, InventoryInk.QUIET, false);
            } else {
                ItemStack item = show.stack();
                boolean rotated = source != null ? turn : show.rotated();
                InventoryInk.draw(g, f_96547_, item, 231, 35, 198, 102, rotated);
                InventoryInk.type(g, item.m_41786_().getString(), 226, 150, 161, 7, InventoryInk.PAPER, true);
                InventoryInk.right(g, BoardMenu.width(item, rotated) + " × " + BoardMenu.height(item, rotated),
                    434, 150, 43, 6.7f, InventoryInk.OLIVE, true);
            }
            InventoryInk.text(g, "Перенос предметов между ячейками", 226, 179, 208, InventoryInk.QUIET);
            InventoryInk.hint(g, 226, 199, 100, "ЛКМ", "Перенести");
            InventoryInk.hint(g, 328, 199, 106, "ПКМ", "Отменить");
            InventoryInk.hint(g, 226, 217, 100, "R", "Повернуть");
            InventoryInk.hint(g, 328, 217, 106, "Shift + ЛКМ", "Быстро");
            InventoryInk.rect(g, 226, 246, 208, 1, InventoryInk.LINE);
            if (board.state.blocked) InventoryInk.text(g, "Синхронизация…", 226, 260, 208, InventoryInk.QUIET);
            else if (noticeTicks > 0) InventoryInk.text(g, notice, 226, 260, 208, InventoryInk.ALERT);
            else if (source != null) InventoryInk.text(g, valid ? "Можно положить" : "Перенос отменится",
                226, 260, 208, valid ? InventoryInk.VALID : InventoryInk.ALERT);
            else if (board.state.recovery) InventoryInk.text(g, "Освободите место для новой сетки", 226, 260, 208, InventoryInk.GOLD);
            else if (show != null && show.compressed(PERSONAL)) {
                InventoryInk.text(g, "Мало места. Переложите предмет", 226, 260, 208, InventoryInk.GOLD);
            }
            InventoryInk.hint(g, 226, 282, 100, "Esc", source == null ? "Закрыть" : "Отменить");
            InventoryInk.hint(g, 328, 282, 106, "Shift", "Свойства");
            if (source != null) InventoryInk.cursor(g, f_96547_, initial, localX, localY, turn);
        } finally {
            fit.end(g);
        }
        if (source == null && hover != null && !hover.stack().m_41619_() && m_96638_()) g.m_280153_(f_96547_, hover.stack(), x, y);
    }

    @Override public int getGuiLeft() { return 0; }
    @Override public int getGuiTop() { return 0; }
    @Override public int getXSize() { return f_96543_; }
    @Override public int getYSize() { return f_96544_; }
}
