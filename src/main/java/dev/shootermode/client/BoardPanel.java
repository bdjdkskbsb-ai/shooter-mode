package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.CargoGrid;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.survival.pack.GridPackMenu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

final class BoardPanel {
    static final int W = 444;
    static final int H = 304;
    static final int RIGHT = 216;
    static final int PERSONAL_W = W/2-12;
    static final int S = 18;
    static final int PANEL = -199482338;
    static final int TILE = -15459562;
    static final int LINE = -12036541;
    static final int AMBER = -19887;
    static final int TEXT = -1447206;
    static final int DIM = -5918561;
    static final int GREEN = -7549294;
    static final int RED = -31629;
    static final ItemStack EMPTY = ItemStack.f_41583_;
    final List<BoardPanel.Box> cells = new ArrayList<>();
    final Player p;
    final Inventory view;
    final BoardMenu menu;
    final BoardPanel.State state;
    private final boolean packView;
    State ground;

    BoardPanel(Player player, BoardMenu boardMenu, BoardPanel.State state) {
        this(player, boardMenu, state, player.m_150109_());
    }

    BoardPanel(Player player, BoardMenu boardMenu, BoardPanel.State state, Inventory inventory) {
        this(player,boardMenu,state,inventory,false);
    }

    BoardPanel(Player player,BoardMenu menu,State state,boolean ground){
        this(player,menu,state,player.m_150109_(),ground);
    }

    private BoardPanel(Player player,BoardMenu boardMenu,State state,Inventory inventory,boolean groundView){
        this.p = player;
        this.menu = boardMenu;
        this.state = state;
        this.view = inventory;
        this.packView = player.f_36096_ instanceof GridPackMenu;

        for (int i = 0; i < 4; i++) {
            this.personal(39 - i, 10, 22 + 18 * i);
        }

        this.personal(40, 10, 113);
        if (!ClientState.inMatch() && !packView) {
            this.special(1101, 37, 113);
            this.special(1102, 64, 113);
            this.special(1100, 10, 145);
        }

        for (int j = 0; j < 4; j++) {
            this.personal(9 + j, 110 + 18 * j, 30);
        }

        for (int k = 0; k < 8; k++) {
            this.personal(13 + k, 110 + 18 * (k % 4), 61 + 18 * (k / 4));
        }

        for (int l = 0; l < 15; l++) {
            this.personal(21 + l, 110 + 18 * (l % 5), 110 + 18 * (l / 5));
        }

        this.personal(0, 10, 174);
        this.personal(1, 108, 174);
        this.personal(2, 34, 143);
        for (int pocket = 0; pocket < FieldLoadout.POCKETS; pocket++) {
            this.personal(FieldLoadout.WEAPONS + pocket, 175 + pocket % 2 * 17, 218 + pocket / 2 * 25);
        }

        for (int n = 0; !groundView && n < state.rows * 9; n++) {
            this.special(1000 + n, 10 + n % 9 * 18, 218 + n / 9 * 18);
        }
    }

    void special(int i, int j, int k) {
        int l = this.state.cells.getOrDefault(i, i);
        BoardPanel.Icon icon = this.state.icons.get(l);
        boolean bl = this.state.cells.containsKey(i);
        if (!bl) {
            icon = null;
        }

        this.cells
            .add(
                new BoardPanel.Box(
                    bl ? l : -1,
                    i,
                    -1,
                    j,
                    k,
                    18,
                    icon == null ? EMPTY : icon.item,
                    icon == null ? 1 : icon.w,
                    icon == null ? 1 : icon.h,
                    icon == null || i == icon.cell,
                    BoardMenu.pack(i) || (i == 1100 || i == BoardMenu.ATLAS || i == BoardMenu.RADIO) && this.menu.personal(),
                    icon != null && icon.rotated
                )
            );
    }

    void personal(int i, int j, int k) {
        Inventory inventory = this.view;
        int l = BoardMenu.grid(i) ? FieldGrid.owner(inventory, i) : -1;
        int m = l < 0 ? i : l;
        ItemStack itemStack = inventory.m_8020_(m);
        int n = this.menu.slot(m);
        int o = this.menu.slot(i);
        boolean bl = FieldGrid.rotated(inventory, m);
        boolean bl1 = BoardMenu.grid(i) && !itemStack.m_41619_() && !FieldGrid.isOverflow(inventory, m);
        boolean bl2 = packView ? i < 36 : o >= 0 && o < this.p.f_36096_.f_38839_.size() && this.p.f_36096_.m_38853_(o).m_6659_();
        this.cells
            .add(
                new BoardPanel.Box(
                    n, o, i, j, k, FieldLoadout.pocket(i) ? 16 : 18, itemStack, bl1 ? FieldGrid.width(itemStack, bl) : 1, bl1 ? FieldGrid.height(itemStack, bl) : 1, i == m, bl2, bl
                )
            );
    }

    void nativeCell(int i, int j, int k, int l) {
        Slot slot = this.p.f_36096_.m_38853_(i);
        this.cells.add(new BoardPanel.Box(i, i, -1, j, k, l, slot.m_7993_(), 1, 1, true, slot.m_6659_(), false));
    }

    void groundCells(State cargo) {
        ground=cargo;
        for(int k=0;k<cargo.rows*9;k++){
            int target=BoardMenu.BAG+k, id=cargo.cells.getOrDefault(target,-1);
            Icon icon=cargo.icons.get(id);
            cells.add(new Box(id,target,-1,240+k%9*20,39+k/9*20,20,
                icon==null?EMPTY:icon.item,icon==null?1:icon.w,icon==null?1:icon.h,
                icon==null || icon.cell==target,!cargo.blocked && !cargo.locked.contains(target),icon!=null && icon.rotated));
        }
    }

    void context() {
        if (!this.menu.personal()) {
            int l = Math.min(20, 206 / this.menu.cols());
            int j = 330 - this.menu.cols() * l / 2;

            CargoGrid layout = new CargoGrid(menu, p.f_36096_, -1);
            for (int k = 0; k < this.menu.cargo(); k++) {
                int id = layout.owner(k);
                Slot slot = p.f_36096_.m_38853_(id);
                ItemStack stack = slot.m_7993_();
                cells.add(new Box(id, k, -1, j + k % menu.cols() * l, 39 + k / menu.cols() * l, l,
                    stack, layout.width(k), layout.height(k), id == k, slot.m_6659_(), FieldGrid.turned(stack)));
            }
        }
    }

    BoardPanel.Box hit(int i, int j) {
        for (BoardPanel.Box box : this.cells) {
            if (box.hit(i, j)) {
                return box;
            }
        }

        return null;
    }

    static void label(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k, int l) {
        InventoryInk.text(guiGraphics,string,i,j+0.45f,k,l);
}

    static void tile(GuiGraphics guiGraphics, int i, int j, int k, int l, int m, int n) {
        InventoryInk.cell(guiGraphics,i,j,k,l,m,n);
}

    void left(GuiGraphics guiGraphics, Font font, int i, int j) {
        this.left(guiGraphics, font, i, j, false);
    }

    void left(GuiGraphics guiGraphics, Font font, int i, int j, boolean personalOnly) {
        InventoryInk.column(guiGraphics,0,0,PERSONAL_W,H,true);
        if (!personalOnly) InventoryInk.column(guiGraphics,RIGHT,0,W-RIGHT,H,false);
        InventoryInk.icon(guiGraphics, FieldAtlas.MARK,9,4,13,InventoryInk.GOLD);
        InventoryInk.head(guiGraphics,"СНАРЯЖЕНИЕ",26,7,86,InventoryInk.PAPER);
        InventoryInk.right(guiGraphics,this.p.m_7755_().getString(),200,7,87,6.6f,InventoryInk.OLIVE,false);
        InventoryInk.rect(guiGraphics,10,17,190,1,InventoryInk.LINE);
        InventoryInk.panel(guiGraphics,33,22,65,72,InventoryInk.TILE,InventoryInk.LINE);
        InventoryInk.contours(guiGraphics,34,23,63,70,0x56657c60);
        InventoryInk.rect(guiGraphics,34,23,7,1,InventoryInk.OLIVE);
        InventoryInk.rect(guiGraphics,90,92,7,1,InventoryInk.OLIVE);
        guiGraphics.m_280262_();
        InventoryScreen.m_274545_(guiGraphics,64,90,31,64-i,60-j,this.p);
        InventoryInk.type(guiGraphics,"РУКА",10,103,23,6,InventoryInk.QUIET,true);
        if (!ClientState.inMatch() && !packView) {
            InventoryInk.type(guiGraphics,"КПК",38,103,21,6,InventoryInk.QUIET,true);
            InventoryInk.type(guiGraphics,"РАЦИЯ",63,103,36,6,InventoryInk.QUIET,true);
            for(int index=0;index<2;index++){
                int x=35+index*27;
                int color=this.state.active==index+1?InventoryInk.GOLD:InventoryInk.QUIET;
                String primary=FieldActions.deviceUiPrimary(index), secondary=FieldActions.deviceUiSecondary(index);
                float cap=Math.min(5.3f,5.3f*25f/Math.max(1f,InventoryInk.width(primary,5.3f,true)));
                InventoryInk.center(guiGraphics,primary,x+11,131.8f,26,cap,color,true);
                if(!secondary.isEmpty()){
                    float secondaryCap=Math.min(4.5f,4.5f*25f/Math.max(1f,InventoryInk.width(secondary,4.5f,false)));
                    InventoryInk.center(guiGraphics,secondary,x+11,137.2f,26,secondaryCap,color,false);
                }
            }
        } else if (packView) {
            InventoryInk.icon(guiGraphics,FieldAtlas.PACK,11,145,16,InventoryInk.GOLD);
            InventoryInk.text(guiGraphics,"Рюкзак открыт",34,115,66,InventoryInk.PAPER);
            InventoryInk.text(guiGraphics,"Обзор брони",34,126,66,InventoryInk.QUIET);
        } else {
            InventoryInk.text(guiGraphics,"Снаряжение",34,115,66,InventoryInk.PAPER);
            InventoryInk.text(guiGraphics,"матча",34,126,66,InventoryInk.QUIET);
        }
        InventoryInk.type(guiGraphics,"ПОДСУМОК",110,20,90,6.4f,InventoryInk.OLIVE,true);
        InventoryInk.type(guiGraphics,"РАЗГРУЗКА",110,51,90,6.4f,InventoryInk.OLIVE,true);
        InventoryInk.type(guiGraphics,"ГРУЗ",110,100,90,6.4f,InventoryInk.OLIVE,true);
        InventoryInk.type(guiGraphics,"ОСНОВНОЕ",10,166,68,6.2f,InventoryInk.OLIVE,true);
        InventoryInk.type(guiGraphics,"ВТОРОЕ",108,166,68,6.2f,InventoryInk.OLIVE,true);
        InventoryInk.right(guiGraphics,PocketActions.label(0),100,166,30,6.2f,InventoryInk.GOLD,true);
        InventoryInk.right(guiGraphics,PocketActions.label(1),198,166,30,6.2f,InventoryInk.GOLD,true);
        InventoryInk.type(guiGraphics,"КАРМАНЫ",174,206,35,5.1f,InventoryInk.OLIVE,true);
        if (ClientState.inMatch()) {
            InventoryInk.type(guiGraphics,"В РУКЕ",10,206,150,6.75f,InventoryInk.PAPER,true);
            InventoryInk.panel(guiGraphics,10,218,162,72,0x840c120e,InventoryInk.LINE);
            ItemStack held = view.m_8020_(view.f_35977_);
            if (!held.m_41619_()) {
                InventoryInk.draw(guiGraphics,font,held,14,221,154,51,false);
                InventoryInk.center(guiGraphics,held.m_41786_().getString(),91,277,151,6.75f,InventoryInk.PAPER,false);
            }
            return;
        }
        if(ground!=null)return;
        InventoryInk.icon(guiGraphics,FieldAtlas.PACK,9,203,12,InventoryInk.GOLD);
        InventoryInk.type(guiGraphics,"РЮКЗАК",24,206,55,6.75f,InventoryInk.PAPER,true);
        long occupied=this.state.cells.keySet().stream().filter(BoardMenu::pack).count();
        String status=this.state.recovery?"Только извлечение":this.state.blocked?"Ошибка сетки":this.state.rev==0L?"Синхронизация":
            this.state.rows==0?"Не надет":occupied+" / "+this.state.rows*9;
        InventoryInk.right(guiGraphics,status,166,206,89,6.5f,this.state.blocked?InventoryInk.ALERT:InventoryInk.QUIET,false);
        if (this.state.rows==0) {
            InventoryInk.panel(guiGraphics,10,218,162,72,0x840c120e,InventoryInk.LINE);
            InventoryInk.icon(guiGraphics,FieldAtlas.PACK,79,232,24,0x9eb6c99c);
            String tip=this.menu.personal()?(this.state.blocked?"Нажмите на рюкзак":"Перетащите рюкзак в ячейку"):"Рюкзак не надет";
            InventoryInk.center(guiGraphics,tip,91,264,151,6.75f,InventoryInk.QUIET,false);
        }
}

    static void item(GuiGraphics guiGraphics, Font font, ItemStack itemStack, int i, int j, int k) {
        InventoryInk.draw(guiGraphics, font, itemStack, i, j, k, k, false);
    }

    static void highlight(GuiGraphics g, Box cell, ItemStack stack, boolean turn, boolean allowed) {
        int w = cell.tileW(), h = cell.tileH();
        if (allowed && (BoardMenu.grid(cell.raw) || BoardMenu.pack(cell.target) || cell.x >= RIGHT && cell.raw < 0)) {
            w = cell.size * FieldGrid.width(stack, turn);
            h = cell.size * FieldGrid.height(stack, turn);
        } else if (!allowed && BoardMenu.grid(cell.raw)) {
            // Rejected ordinary-grid targets still show the attempted footprint, clipped
            // to this physical grid group. The chosen anchor and fit result stay unchanged.
            int start=cell.raw<13?9:cell.raw<21?13:21;
            int cols=cell.raw<21?4:5, rows=cell.raw<13?1:cell.raw<21?2:3;
            int index=cell.raw-start;
            w=cell.size*Math.min(FieldGrid.width(stack,turn),cols-index%cols);
            h=cell.size*Math.min(FieldGrid.height(stack,turn),rows-index/cols);
        }
        InventoryInk.rect(g,cell.x,cell.y,w,h,allowed ? InventoryInk.VALID_FILL : InventoryInk.ALERT_FILL);
        InventoryInk.frame(g,cell.x,cell.y,w,h,allowed ? InventoryInk.VALID : InventoryInk.ALERT);
    }

    void draw(GuiGraphics guiGraphics, Font font, Box box, Box box1, boolean bl) {
        draw(guiGraphics, font, box, box1, bl, box1 != null && box1.rotated);
    }

    void draw(GuiGraphics guiGraphics, Font font, Box box, Box box1, boolean bl, boolean turn) {
        for (BoardPanel.Box box2 : this.cells) {
            boolean current=box2.raw>=0 && box2.raw==this.view.f_35977_;
            int edge=current?InventoryInk.PAPER:box2.editable?InventoryInk.LINE:0xff303236;
            int base=current?InventoryInk.SELECTED:!box2.editable?InventoryInk.LOCKED:
                box2.stack.m_41619_()?InventoryInk.TILE:InventoryInk.FILLED;
            boolean mismatch=!FieldLoadout.accepts(box2.raw, box2.stack);
            tile(guiGraphics,box2.x,box2.y,box2.tileW(),box2.tileH(),mismatch?InventoryInk.ALERT:edge,base);
            if (FieldLoadout.pocket(box2.raw)) {
                InventoryInk.center(guiGraphics,PocketActions.label(box2.raw),box2.x+8,box2.y+17,16,5.4f,InventoryInk.GOLD,true);
            } else if (box2.raw==2) {
                InventoryInk.type(guiGraphics,PocketActions.label(2),box2.x+2,box2.y+3,12,5.4f,InventoryInk.GOLD,true);
            }
            if (current) InventoryInk.rect(guiGraphics,box2.x+4,box2.y+box2.tileH()-2,box2.tileW()-8,2,InventoryInk.GOLD);
            if (box2.stack.m_41619_() && box2.x<RIGHT) {
                int glyph=switch (box2.raw) {
                    case 39 -> FieldAtlas.HELMET;
                    case 38 -> FieldAtlas.VEST;
                    case 37 -> FieldAtlas.PANTS;
                    case 36 -> FieldAtlas.BOOTS;
                    case 40 -> FieldAtlas.HAND;
                    default -> switch (box2.target) {
                        case 1100 -> FieldAtlas.PACK;
                        case 1101 -> FieldAtlas.PDA;
                        case 1102 -> FieldAtlas.RADIO;
                        default -> -1;
                    };
                };
                if (glyph>=0) InventoryInk.icon(guiGraphics,glyph,box2.x+2,box2.y+2,14,0xb88b9c8a);
            }
        }
        guiGraphics.m_280262_();

        for (BoardPanel.Box box3 : this.cells) {
            if (box3.first && !box3.stack.m_41619_()) {
                int l = box3.tileW() * box3.width;
                int j = box3.tileH() * box3.height;
                if (box3.width > 1 || box3.height > 1) {
                    tile(guiGraphics,box3.x,box3.y,l,j,AdminInk.STRONG,InventoryInk.FILLED);
                }

                int inset = box3.raw == 2 ? 13 : 0;
                InventoryInk.draw(guiGraphics, font, box3.stack, box3.x + inset, box3.y, l - inset, j, box3.rotated);
                if (box3.compressed(this.menu)) {
                    // A packed Alpha77 save or an external pickup can already occupy the next cell.
                    InventoryInk.rect(guiGraphics, box3.x + l - 5, box3.y + 1, 4, 4, InventoryInk.ALERT);
                }
                if (box1 != null && box3.id == box1.id) {
                    InventoryInk.fill(guiGraphics,box3.x, box3.y, box3.x + l, box3.y + j, InventoryInk.SELECT_FILL);
                }
            }
        }

        if (box != null) {
            if (box1 != null) highlight(guiGraphics,box,box1.stack,turn,bl);
            else {
                Box focus = box;
                if (!box.first) {
                    for (Box other : cells) if (other.first && other.id == box.id && box.id >= 0) { focus = other; break; }
                }
                InventoryInk.frame(guiGraphics,focus.x,focus.y,focus.tileW()*focus.width,focus.tileH()*focus.height,
                    focus.editable ? InventoryInk.GOLD : InventoryInk.SOFT);
            }
        }
    }

    record Box(int id, int target, int raw, int x, int y, int size, ItemStack stack, int width, int height, boolean first, boolean editable, boolean rotated) {
        boolean compressed(BoardMenu menu) {
            return (BoardMenu.grid(raw) || BoardMenu.pack(id) || menu.cargoCell(id))
                && !stack.m_41619_() && width * height < FieldGrid.width(stack, false) * FieldGrid.height(stack, false);
        }
        int tileW() { return raw == 0 || raw == 1 ? 90 : raw == 2 ? 66 : size; }
        int tileH() { return raw == 0 || raw == 1 ? 27 : raw == 2 ? 21 : size; }
        boolean hit(int i, int j) {
            return i >= this.x && i < this.x + tileW() && j >= this.y && j < this.y + tileH();
        }
    }

    record Fit(float scale, int left, int top) {
        static BoardPanel.Fit at(int i, int j) {
            float f = Math.max(0.05F, Math.min(1.5F, Math.min((i - 6.0F) / 444.0F, (j - 6.0F) / 304.0F)));
            return new BoardPanel.Fit(f, Math.round((i - 444.0F * f) / 2.0F), Math.round((j - 304.0F * f) / 2.0F));
        }

        /** Same cell scale and vertical position, only center the existing left column. */
        static BoardPanel.Fit personalAt(int width, int height) {
            BoardPanel.Fit legacy = at(width, height);
            return new BoardPanel.Fit(legacy.scale(), Math.round((width - PERSONAL_W * legacy.scale()) / 2.0F), legacy.top());
        }

        int x(double d) {
            return (int)Math.floor((d - this.left) / this.scale);
        }

        int y(double d) {
            return (int)Math.floor((d - this.top) / this.scale);
        }

        void start(GuiGraphics guiGraphics) {
            guiGraphics.m_280262_();
            PoseStack poseStack = guiGraphics.m_280168_();
            poseStack.m_85836_();
            poseStack.m_85837_(this.left, this.top, 0.0);
            poseStack.m_85841_(this.scale, this.scale, 1.0F);
        }

        void end(GuiGraphics guiGraphics) {
            guiGraphics.m_280262_();
            guiGraphics.m_280168_().m_85849_();
        }
    }

    record Icon(int id, int cell, ItemStack item, int w, int h, boolean rotated) {
    }

    static final class State {
        long rev;
        int rows;
        int active;
        boolean blocked;
        boolean recovery;
        boolean reject;
        boolean outsideDropV1;
        final Map<Integer, BoardPanel.Icon> icons = new HashMap<>();
        final Map<Integer, Integer> cells = new HashMap<>();

        static State fromPack(GridPackMenu pack) {
            State state = new State();
            state.rev = pack.revision() + 1L;
            state.rows = pack.rows();
            for (int slot = 0; slot < pack.packedCells(); slot++) {
                ItemStack stack = pack.inPack(slot);
                int encoded = pack.position(slot);
                if (stack.m_41619_() && encoded < 0) continue;
                int anchor = encoded & 63;
                int w = pack.span(slot), h = 1 + ((encoded >> 9) & 3);
                if (stack.m_41619_() || encoded < 0 || anchor % 9 + w > 9 || anchor / 9 + h > state.rows) {
                    state.blocked = true;
                    continue;
                }
                int id = BoardMenu.BAG + slot, cell = BoardMenu.BAG + anchor;
                Icon icon = new Icon(id, cell, stack, w, h, (encoded & 64) != 0);
                if (!state.add(icon)) state.blocked = true;
            }
            return state;
        }

        final java.util.Set<Integer> locked=new java.util.HashSet<>();
        boolean add(Icon icon) {
            if (BoardMenu.pack(icon.id) && FieldLoadout.gun(icon.item) && icon.w == 1 && icon.h == 1) recovery = true;
            if (icons.putIfAbsent(icon.id, icon) != null) return false;
            for (int y = 0; y < icon.h; y++) {
                for (int x = 0; x < icon.w; x++) {
                    if (cells.putIfAbsent(icon.cell + x + y * 9, icon.id) != null) return false;
                }
            }
            return true;
        }

        static BoardPanel.State read(JsonObject jsonObject) {
            BoardPanel.State state = new BoardPanel.State();
            state.rev = jsonObject.get("rev").getAsLong();
            state.rows = jsonObject.get("rows").getAsInt();
            state.active = jsonObject.get("active").getAsInt();
            state.blocked = jsonObject.get("blocked").getAsBoolean();
            state.reject = jsonObject.has("reject") && jsonObject.get("reject").getAsBoolean();
            state.outsideDropV1 = jsonObject.has("outsideDropV1") && jsonObject.get("outsideDropV1").isJsonPrimitive()
                && jsonObject.get("outsideDropV1").getAsJsonPrimitive().isBoolean() && jsonObject.get("outsideDropV1").getAsBoolean();
            if (state.rows != 0 && state.rows != 3 && state.rows != 4) {
                throw new IllegalArgumentException();
            } else {
                for (JsonElement jsonElement : jsonObject.getAsJsonArray("items")) {
                    JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                    int i = jsonObject1.get("i").getAsInt();
                    int j = jsonObject1.get("p").getAsInt();
                    int k = jsonObject1.get("w").getAsInt();
                    int l = jsonObject1.get("h").getAsInt();
                    int m = jsonObject1.get("n").getAsInt();
                    if (m <= 0 || k < 1 || l < 1 || k > 5 || l > 4 || state.icons.containsKey(i)) {
                        throw new IllegalArgumentException();
                    }

                    if (BoardMenu.pack(i)) {
                        int n = j - 1000;
                        if (n < 0 || n >= state.rows * 9 || n % 9 + k > 9 || n / 9 + l > state.rows) {
                            throw new IllegalArgumentException();
                        }
                    } else if (i < 1100 || i > 1102 || j != i || k != 1 || l != 1) {
                        throw new IllegalArgumentException();
                    }

                    Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(jsonObject1.get("id").getAsString()));
                    ItemStack itemStack = item == null ? BoardPanel.EMPTY : item.m_7968_().m_255036_(m);
                    BoardPanel.Icon icon = new BoardPanel.Icon(i, j, itemStack, k, l, jsonObject1.get("r").getAsBoolean());
                    if (!state.add(icon)) throw new IllegalArgumentException();
                }

                return state;
            }
        }

        boolean fits(int i, int j, int k, int l) {
            int m = i - 1000;
            if (!blocked && !recovery && m >= 0 && m < 9 * this.rows && m % 9 + j <= 9 && m / 9 + k <= this.rows) {
                for (int n = 0; n < j; n++) {
                    for (int o = 0; o < k; o++) {
                        int p = this.cells.getOrDefault(i + n + o * 9, -1);
                        if (p >= 0 && p != l) {
                            return false;
                        }
                    }
                }

                return true;
            } else {
                return false;
            }
        }
    }
}
