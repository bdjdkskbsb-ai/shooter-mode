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


/** Same progressive mask, counters, preview and typography for shared containers and ground packs. */
record BoardSurvey(BoardMenu menu, AbstractContainerMenu container, int searched, long revision,
                   Component title, Font font, BoardPanel.Box drag, int offset) {
    static final int ROW_TICKS=5;
    private boolean cargo(int id){return id>=offset && id-offset<menu.cargo();}
    private int anchor(BoardPanel panel,BoardPanel.Box box){
        if(offset==0)return box.id();
        BoardPanel.Icon icon=panel.ground.icons.get(box.id());
        return (icon==null?box.target():icon.cell())-offset;
    }
    int revealed() {
        return !menu.personal() && !menu.vehicle() ? Math.min(this.menu.rows(), this.searched / ROW_TICKS) * this.menu.cols() : this.menu.cargo();
    }

    boolean concealed(int i) {
        return cargo(i) && i-offset>=revealed();
    }

    void veil(BoardPanel boardPanel) {
        if (this.revealed() < this.menu.cargo()) {
            for (int i = 0; i < boardPanel.cells.size(); i++) {
                BoardPanel.Box box = boardPanel.cells.get(i);
                if (this.concealed(box.target()) || cargo(box.target())
                        && anchor(boardPanel,box) + (box.height() - 1) * menu.cols() + box.width() > revealed()) {
                    boardPanel.cells
                        .set(i, new BoardPanel.Box(-1, box.target(), -1, box.x(), box.y(), box.size(), ItemStack.f_41583_, 1, 1, false, false, false));
                }
            }
        }
    }

    void progress(GuiGraphics guiGraphics, BoardPanel boardPanel) {
        int first=this.revealed();
        if (first>=this.menu.cargo()) return;
        for (BoardPanel.Box cell:boardPanel.cells) {
            if (!this.concealed(cell.target())) continue;
            boolean active=revision>0 && cell.target()-offset<first+this.menu.cols();
            int size=Math.min(cell.size()-4,11);
            float pad=(cell.size()-size)/2f;
            InventoryInk.icon(guiGraphics,active?FieldAtlas.SEARCH:FieldAtlas.LOCK,cell.x()+pad,cell.y()+pad,
                          size,active?InventoryInk.GOLD:0xff697869);
            if (active) InventoryInk.rect(guiGraphics,cell.x()+2,cell.y()+cell.size()-3,
                         (cell.size()-4)*(this.searched%ROW_TICKS+1)/ROW_TICKS,1,InventoryInk.GOLD);
        }
}

    void header(GuiGraphics g, BoardPanel panel) {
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
        if ((offset!=0 || container.getClass() == ChestMenu.class) && !menu.vehicle()) {
            for (BoardPanel.Box cell : panel.cells) {
                if (cell.first() && cargo(cell.target()) && cell.editable()
                    && !cell.stack().m_41619_()) found++;
            }
        } else {
            // Preserve the existing count in other container contexts.
            for (int slot=0;slot<opened;slot++) {
                if (!container.m_38853_(slot).m_7993_().m_41619_()) found++;
            }
        }
        boolean busy=opened<total;
        InventoryInk.right(g,this.title.getString(),434,7,128,6.8f,InventoryInk.QUIET,false);
        String status=busy?(revision==0L?"Ожидание данных":"Ряд "+(opened/this.menu.cols()+1)+" / "+this.menu.rows()):
            this.menu.vehicle()?"Доступно":found==0?"Пусто":"Обследовано";
        InventoryInk.text(g,status,226,22,116,busy?InventoryInk.GOLD:InventoryInk.OLIVE);
        InventoryInk.right(g,(this.menu.vehicle()?"Занято  ":"Найдено  ")+found,434,22,90,6.8f,InventoryInk.PAPER,true);
        InventoryInk.rect(g,226,33,208,2,InventoryInk.LINE);
        InventoryInk.rect(g,226,33,208*opened/Math.max(total,1),2,busy?InventoryInk.GOLD:InventoryInk.OLIVE);
    }

    void inspect(GuiGraphics g, BoardPanel.Box cell) {
        InventoryInk.panel(g,225,172,210,33,0xb0111813,InventoryInk.LINE);
        boolean full=cell!=null && !cell.stack().m_41619_();
        if (full) {
            boolean gun = FieldLoadout.gun(cell.stack());
            int preview = gun ? 82 : 22;
            InventoryInk.draw(g,font,cell.stack(),228,174,preview,29,false);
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
        InventoryInk.hint(g,328,213,107,"ПКМ",offset==0?"Разделить":container instanceof dev.shootermode.survival.pack.GridPackMenu?"Отменить":"Взять 1");
        InventoryInk.hint(g,226,231,97,"R","Повернуть");
        InventoryInk.hint(g,328,231,107,"Shift + ЛКМ","Быстро");
        InventoryInk.rect(g,226,253,208,1,InventoryInk.LINE);
        InventoryInk.hint(g,226,282,100,"Esc",drag!=null?"Отменить":"Закрыть");
        if (offset==0 && full && drag == null && FieldLoadout.gun(cell.stack())) {
            InventoryInk.hint(g,328,282,106,"Shift","Свойства");
        }
    }

}
