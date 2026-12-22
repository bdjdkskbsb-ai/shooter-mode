package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.FieldGrid;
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

    BoardPanel(Player player, BoardMenu boardMenu, BoardPanel.State state) {
        this(player, boardMenu, state, player.m_150109_());
    }

    BoardPanel(Player player, BoardMenu boardMenu, BoardPanel.State state, Inventory inventory) {
        this.p = player;
        this.menu = boardMenu;
        this.state = state;
        this.view = inventory;

        for (int i = 0; i < 4; i++) {
            this.personal(39 - i, 10, 22 + 18 * i);
        }

        this.personal(40, 10, 113);
        this.special(1101, 37, 113);
        this.special(1102, 64, 113);
        this.special(1100, 10, 145);

        for (int j = 0; j < 4; j++) {
            this.personal(9 + j, 110 + 18 * j, 30);
        }

        for (int k = 0; k < 8; k++) {
            this.personal(13 + k, 110 + 18 * (k % 4), 61 + 18 * (k / 4));
        }

        for (int l = 0; l < 15; l++) {
            this.personal(21 + l, 110 + 18 * (l % 5), 110 + 18 * (l / 5));
        }

        for (int m = 0; m < 9; m++) {
            this.personal(m, 10 + 18 * m + (m >= 3 ? 14 : 0), 181);
        }

        for (int n = 0; n < state.rows * 9; n++) {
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
        boolean bl2 = o >= 0 && o < this.p.f_36096_.f_38839_.size() && this.p.f_36096_.m_38853_(o).m_6659_();
        this.cells
            .add(
                new BoardPanel.Box(
                    n, o, i, j, k, 18, itemStack, bl1 ? FieldGrid.width(itemStack, bl) : 1, bl1 ? FieldGrid.height(itemStack, bl) : 1, i == m, bl2, bl
                )
            );
    }

    void nativeCell(int i, int j, int k, int l) {
        Slot slot = this.p.f_36096_.m_38853_(i);
        this.cells.add(new BoardPanel.Box(i, i, -1, j, k, l, slot.m_7993_(), 1, 1, true, slot.m_6659_(), false));
    }

    void context() {
        if (this.menu.personal()) {
            for (int i = 0; i < 4; i++) {
                this.nativeCell(1 + i, 234 + i % 2 * 18, 45 + i / 2 * 18, 18);
            }

            this.nativeCell(0, 298, 54, 18);
        } else {
            int l = Math.min(20, 206 / this.menu.cols());
            int j = 330 - this.menu.cols() * l / 2;

            for (int k = 0; k < this.menu.cargo(); k++) {
                this.nativeCell(k, j + k % this.menu.cols() * l, 39 + k / this.menu.cols() * l, l);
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
        FieldInk.text(guiGraphics,string,i,j+0.45f,k,l);
}

    static void tile(GuiGraphics guiGraphics, int i, int j, int k, int l, int m, int n) {
        FieldInk.panel(guiGraphics,i,j,k,l,n,m);
}

    void left(GuiGraphics guiGraphics, Font font, int i, int j) {
        FieldInk.column(guiGraphics,0,0,W/2-12,H,true);
        FieldInk.column(guiGraphics,RIGHT,0,W-RIGHT,H,false);
        FieldInk.icon(guiGraphics, FieldAtlas.MARK,9,4,13,FieldInk.GOLD);
        FieldInk.head(guiGraphics,"СНАРЯЖЕНИЕ",26,7,86,FieldInk.PAPER);
        FieldInk.right(guiGraphics,this.p.m_7755_().getString(),200,7,87,6.6f,FieldInk.OLIVE,false);
        FieldInk.rect(guiGraphics,10,17,190,1,0x73536052);
        FieldInk.panel(guiGraphics,33,22,65,72,0x9d0c130f,0xff3b4a40);
        FieldInk.contours(guiGraphics,34,23,63,70,0x56657c60);
        FieldInk.rect(guiGraphics,34,23,7,1,FieldInk.OLIVE);
        FieldInk.rect(guiGraphics,90,92,7,1,FieldInk.OLIVE);
        guiGraphics.m_280262_();
        InventoryScreen.m_274545_(guiGraphics,64,90,31,64-i,60-j,this.p);
        FieldInk.type(guiGraphics,"РУКА",10,103,23,6,FieldInk.QUIET,true);
        FieldInk.type(guiGraphics,"КПК",38,103,21,6,FieldInk.QUIET,true);
        FieldInk.type(guiGraphics,"РАЦИЯ",63,103,36,6,FieldInk.QUIET,true);
        String device=this.state.active==1?"КПК в руке":(this.state.active==2?"Рация в руке":FieldActions.label(0) + " КПК  " + FieldActions.label(1) + " Рация");
        FieldInk.type(guiGraphics,device,10,134,91,6.1f,this.state.active>0?FieldInk.GOLD:FieldInk.QUIET,false);
        FieldInk.text(guiGraphics,"Рюкзак",33,150,65,FieldInk.PAPER);
        FieldInk.type(guiGraphics,"КАРМАНЫ",110,20,90,6.4f,FieldInk.OLIVE,true);
        FieldInk.type(guiGraphics,"РАЗГРУЗКА",110,51,90,6.4f,FieldInk.OLIVE,true);
        FieldInk.type(guiGraphics,"ГРУЗ",110,100,90,6.4f,FieldInk.OLIVE,true);
        for (int slot=0;slot<3;slot++)
            FieldInk.center(guiGraphics,String.valueOf(slot+1),19+18*slot,170,14,6.5f,FieldInk.OLIVE,true);
        FieldInk.type(guiGraphics,"БЫСТРЫЙ ДОСТУП",78,170,122,6.4f,FieldInk.OLIVE,true);
        FieldInk.icon(guiGraphics,FieldAtlas.PACK,9,203,12,FieldInk.GOLD);
        FieldInk.type(guiGraphics,"РЮКЗАК",24,206,55,6.75f,FieldInk.PAPER,true);
        long occupied=this.state.cells.keySet().stream().filter(BoardMenu::pack).count();
        String status=this.state.blocked?"Ошибка сетки":this.state.rev==0L?"Синхронизация":
            this.state.rows==0?"Не надет":occupied+" / "+this.state.rows*9;
        FieldInk.right(guiGraphics,status,172,206,96,6.5f,this.state.blocked?FieldInk.ALERT:FieldInk.QUIET,false);
        if (this.state.rows==0) {
            FieldInk.panel(guiGraphics,10,218,162,72,0x840c120e,FieldInk.LINE);
            FieldInk.icon(guiGraphics,FieldAtlas.PACK,79,232,24,0x9eb6c99c);
            String tip=this.menu.personal()?(this.state.blocked?"Нажмите на рюкзак":"Перетащите рюкзак в ячейку"):"Рюкзак не надет";
            FieldInk.center(guiGraphics,tip,91,264,151,6.75f,FieldInk.QUIET,false);
        }
}

    static void item(GuiGraphics guiGraphics, Font font, ItemStack itemStack, int i, int j, int k) {
        if (!itemStack.m_41619_()) {
            PoseStack poseStack = guiGraphics.m_280168_();
            poseStack.m_85836_();

            try {
                poseStack.m_85837_(i + 1, j + 1, 0.0);
                float f = (k - 2) / 16.0F;
                poseStack.m_85841_(f, f, 1.0F);
                guiGraphics.m_280480_(itemStack, 0, 0);
                guiGraphics.m_280370_(font, itemStack, 0, 0);
            } finally {
                poseStack.m_85849_();
            }
        }
    }

    void draw(GuiGraphics guiGraphics, Font font, BoardPanel.Box box, BoardPanel.Box box1, boolean bl) {
        for (BoardPanel.Box box2 : this.cells) {
            boolean current=box2.raw>=0 && box2.raw==this.view.f_35977_;
            int edge=current?FieldInk.GOLD:box2.editable?FieldInk.LINE:0xff394239;
            int base=current?0xff3a3323:box2.editable?FieldInk.TILE:0xda1b231e;
            tile(guiGraphics,box2.x,box2.y,box2.size,box2.size,edge,base);
            if (current) FieldInk.rect(guiGraphics,box2.x+4,box2.y+box2.size-2,box2.size-8,2,FieldInk.GOLD);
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
                if (glyph>=0) FieldInk.icon(guiGraphics,glyph,box2.x+2,box2.y+2,14,0xb88b9c8a);
            }
        }
        guiGraphics.m_280262_();

        for (BoardPanel.Box box3 : this.cells) {
            if (box3.first && !box3.stack.m_41619_()) {
                int l = box3.size * box3.width;
                int j = box3.size * box3.height;
                if (l > box3.size || j > box3.size) {
                    tile(guiGraphics, box3.x, box3.y, l, j, -10194344, -14274013);
                }

                item(guiGraphics, font, box3.stack, box3.x + (l - box3.size) / 2, box3.y + (j - box3.size) / 2, box3.size);
                if (box1 != null && box3.id == box1.id) {
                    guiGraphics.m_280509_(box3.x, box3.y, box3.x + l, box3.y + j, -1725160424);
                }
            }
        }

        if (box != null) {
            int k = !box.editable ? 1350467705 : (box1 == null ? 1711256145 : (bl ? 2001514070 : -2117319876));
            guiGraphics.m_280509_(box.x, box.y, box.x + box.size, box.y + box.size, k);
        }
    }

    record Box(int id, int target, int raw, int x, int y, int size, ItemStack stack, int width, int height, boolean first, boolean editable, boolean rotated) {
        boolean hit(int i, int j) {
            return i >= this.x && i < this.x + this.size && j >= this.y && j < this.y + this.size;
        }
    }

    record Fit(float scale, int left, int top) {
        static BoardPanel.Fit at(int i, int j) {
            float f = Math.max(0.05F, Math.min(1.5F, Math.min((i - 6.0F) / 444.0F, (j - 6.0F) / 304.0F)));
            return new BoardPanel.Fit(f, Math.round((i - 444.0F * f) / 2.0F), Math.round((j - 304.0F * f) / 2.0F));
        }

        int x(double d) {
            return (int)Math.floor((d - this.left) / this.scale);
        }

        int y(double d) {
            return (int)Math.floor((d - this.top) / this.scale);
        }

        void start(GuiGraphics guiGraphics) {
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
        boolean reject;
        final Map<Integer, BoardPanel.Icon> icons = new HashMap<>();
        final Map<Integer, Integer> cells = new HashMap<>();

        static BoardPanel.State read(JsonObject jsonObject) {
            BoardPanel.State state = new BoardPanel.State();
            state.rev = jsonObject.get("rev").getAsLong();
            state.rows = jsonObject.get("rows").getAsInt();
            state.active = jsonObject.get("active").getAsInt();
            state.blocked = jsonObject.get("blocked").getAsBoolean();
            state.reject = jsonObject.has("reject") && jsonObject.get("reject").getAsBoolean();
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
                    if (m <= 0 || k < 1 || l < 1 || k > 4 || l > 4 || state.icons.containsKey(i)) {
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
                    state.icons.put(i, icon);

                    for (int o = 0; o < k; o++) {
                        for (int p = 0; p < l; p++) {
                            if (state.cells.put(j + o + p * 9, i) != null) {
                                throw new IllegalArgumentException();
                            }
                        }
                    }
                }

                return state;
            }
        }

        boolean fits(int i, int j, int k, int l) {
            int m = i - 1000;
            if (m >= 0 && m < 9 * this.rows && m % 9 + j <= 9 && m / 9 + k <= this.rows) {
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
