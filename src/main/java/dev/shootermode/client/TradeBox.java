package dev.shootermode.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

final class TradeBox {
    private int balance = -1;
    private int room;
    private int slot = -1;
    private int amount;
    private int unit;
    private JsonObject bids = new JsonObject();
    private ItemStack shown = BoardPanel.EMPTY;
    private long revision;

    boolean pending() {
        return this.slot != -1;
    }

    boolean visible() {
        return this.balance >= 0;
    }

    void clear() {
        this.slot = -1;
        this.shown = BoardPanel.EMPTY;
        this.unit = this.amount = 0;
    }

    void reset() {
        this.clear();
        this.balance = -1;
        this.bids = new JsonObject();
    }

    void read(JsonObject jsonObject, long l) {
        this.reset();
        this.revision = l;
        if (jsonObject.has("balance") && jsonObject.has("bids") && jsonObject.has("room")) {
            this.balance = jsonObject.get("balance").getAsInt();
            this.room = jsonObject.get("room").getAsInt();
            this.bids = jsonObject.getAsJsonObject("bids");
        }
    }

    boolean hit(int i, int j) {
        return this.visible() && i >= 225 && i < 435 && j >= 87 && j < 166;
    }

    boolean valid(AbstractContainerMenu abstractContainerMenu) {
        if (this.pending() && this.slot >= 9 && this.slot <= 44 && abstractContainerMenu.m_142621_().m_41619_()) {
            Slot slotx = abstractContainerMenu.m_38853_(this.slot);
            ItemStack itemStack = slotx.m_7993_();
            return slotx.m_6659_() && !itemStack.m_41619_() && itemStack.m_41613_() == this.shown.m_41613_() && ItemStack.m_150942_(itemStack, this.shown);
        } else {
            return false;
        }
    }

    private int price(BoardPanel.Box box) {
        if (box != null && box.id() >= 9 && box.id() <= 44 && !box.stack().m_41619_()) {
            String string = Integer.toString(box.id());
            if (!this.bids.has(string)) {
                return 0;
            } else {
                JsonObject jsonObject = this.bids.getAsJsonObject(string);
                ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(box.stack().m_41720_());
                return resourceLocation != null
                        && jsonObject.get("name").getAsString().equals(resourceLocation.toString())
                        && jsonObject.get("n").getAsInt() == box.stack().m_41613_()
                    ? jsonObject.get("price").getAsInt()
                    : 0;
            }
        } else {
            return 0;
        }
    }

    boolean stage(BoardPanel.Box box) {
        this.clear();
        int i = this.price(box);
        if (i >= 1 && this.room >= i) {
            this.unit = i;
            this.amount = 1;
            this.slot = box.id();
            this.shown = box.stack().m_41777_();
            return true;
        } else {
            return false;
        }
    }

    void adjust(int i) {
        if (this.pending()) {
            this.amount = Math.max(1, Math.min(Math.min(this.shown.m_41613_(), this.room / this.unit), this.amount + i));
        }
    }

    String click(int i, int j, int k) {
        if (!this.pending()) {
            return "";
        } else if (k != 0) {
            this.clear();
            return "";
        } else if (j >= 138 && j < 162) {
            if (i >= 230 && i < 254) {
                this.adjust(-1);
            } else if (i >= 281 && i < 305) {
                this.adjust(1);
            } else if (i >= 308 && i < 431) {
                String string = this.revision + " sell " + this.slot + " " + this.amount;
                this.clear();
                return string;
            }

            return "";
        } else {
            return "";
        }
    }

    void draw(GuiGraphics guiGraphics, Font font, BoardPanel.Box box, BoardPanel.Box box1, int i, int j, boolean bl) {
        if (!this.visible()) return;
        boolean hover=this.hit(i,j);
        int price=this.price(box==null?box1:box);
        boolean canSell=price>0 && this.room>=price;
        int edge=hover && box!=null?(canSell?FieldInk.GOLD:FieldInk.ALERT):FieldInk.LINE;
        FieldInk.panel(guiGraphics,225,87,210,79,0xd5101814,edge);
        FieldInk.icon(guiGraphics,FieldAtlas.TRADE,231,92,12,FieldInk.GOLD);
        FieldInk.head(guiGraphics,"ПРОДАЖА",247,95,67,FieldInk.PAPER);
        FieldInk.right(guiGraphics,"Баланс   "+this.balance,428,95,111,7,FieldInk.OLIVE,true);
        FieldInk.rect(guiGraphics,232,107,196,1,FieldInk.LINE);
        if (!this.pending()) {
            String lead=box!=null?(canSell?"Отпустите для оценки":"Продажа недоступна"):"Перетащите припасы сюда";
            FieldInk.head(guiGraphics,lead,232,115,195,box!=null?(canSell?FieldInk.GOLD:FieldInk.ALERT):FieldInk.PAPER);
            FieldInk.text(guiGraphics,"Хлеб, стейк, бинт, аптечка, факел",232,130,195,FieldInk.QUIET);
            String hint=bl?"Синхронизация…":this.room==0?"Баланс полон":
                price>0?"Цена за штуку   +"+price:"Подтвердите цену перед продажей";
            FieldInk.text(guiGraphics,hint,232,149,195,price>0?FieldInk.OLIVE:FieldInk.QUIET);
            return;
        }
        BoardPanel.item(guiGraphics,font,this.shown.m_255036_(this.amount),231,112,18);
        FieldInk.head(guiGraphics,this.shown.m_41786_().getString(),255,117,112,FieldInk.PAPER);
        FieldInk.right(guiGraphics,this.unit+" / шт.",428,117,59,6.7f,FieldInk.QUIET,false);
        boolean row=j>=138 && j<162;
        FieldInk.action(guiGraphics,230,138,24,24,"−",!bl && this.amount>1,row && i>=230 && i<254,false,false);
        FieldInk.center(guiGraphics,Integer.toString(this.amount),267,146,24,7.5f,FieldInk.PAPER,true);
        boolean more=this.amount<Math.min(this.shown.m_41613_(),this.room/this.unit);
        FieldInk.action(guiGraphics,281,138,24,24,"+",!bl && more,row && i>=281 && i<305,false,false);
        FieldInk.action(guiGraphics,308,138,123,24,"Продать  +"+this.unit*this.amount,!bl,row && i>=308 && i<431,false,true);
}
}
