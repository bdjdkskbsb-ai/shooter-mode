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
        if (this.visible()) {
            boolean bl1 = this.hit(i, j);
            int k = this.price(box == null ? box1 : box);
            BoardPanel.tile(guiGraphics, 225, 87, 210, 79, bl1 ? (k <= 0 && !this.pending() ? -31629 : -19887) : -12036541, -15459562);
            BoardPanel.label(guiGraphics, font, "СБЫТ", 232, 94, 75, -19887);
            BoardPanel.label(guiGraphics, font, "Баланс  " + this.balance, 311, 94, 117, -1447206);
            if (!this.pending()) {
                BoardPanel.label(guiGraphics, font, "Перетащите припасы сюда", 232, 111, 196, -1447206);
                BoardPanel.label(guiGraphics, font, "Хлеб, стейк, бинт, аптечка, факел", 232, 129, 196, -5918561);
                BoardPanel.label(
                    guiGraphics,
                    font,
                    bl ? "Синхронизация…" : (this.room == 0 ? "Баланс полон" : (k > 0 ? "За единицу   +" + k : "Обычные вещи без изменений")),
                    232,
                    146,
                    196,
                    k > 0 ? -7549294 : -5918561
                );
            } else {
                BoardPanel.item(guiGraphics, font, this.shown.m_255036_(this.amount), 231, 109, 18);
                BoardPanel.label(guiGraphics, font, this.shown.m_41786_().getString(), 255, 111, 111, -1447206);
                BoardPanel.label(guiGraphics, font, "Цена " + this.unit, 368, 111, 61, -5918561);
                BoardPanel.tile(guiGraphics, 230, 138, 24, 24, -12036541, -199482338);
                BoardPanel.tile(guiGraphics, 281, 138, 24, 24, -12036541, -199482338);
                BoardPanel.tile(guiGraphics, 308, 138, 123, 24, -19887, -13028570);
                BoardPanel.label(guiGraphics, font, "−", 238, 146, 11, -1447206);
                BoardPanel.label(guiGraphics, font, String.valueOf(this.amount), 258, 146, 23, -1447206);
                BoardPanel.label(guiGraphics, font, "+", 289, 146, 11, -1447206);
                BoardPanel.label(guiGraphics, font, "Продать  +" + this.unit * this.amount, 317, 146, 109, -19887);
            }
        }
    }
}
