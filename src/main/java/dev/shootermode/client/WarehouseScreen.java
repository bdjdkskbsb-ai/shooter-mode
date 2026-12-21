package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import dev.shootermode.net.Net;
import dev.shootermode.survival.WarehouseGrid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

final class WarehouseScreen extends SelectScreen {
    static final String[] TARGETS = new String[]{"equipment", "pockets", "rig", "cargo", "backpack"};
    private static final String[] TITLES = new String[]{"ЭКИПИРОВКА", "КАРМАНЫ", "РАЗГРУЗКА", "ГРУЗ", "РЮКЗАК"};
    private static final int PAPER = -987416;
    private static final int MUTED = -4274505;
    private static final int AMBER = -614066;
    private static final int LINE = -10984878;
    private static final int PANEL = -232773857;
    private static final int DARK = -233497833;
    private static final int CELL = -14406106;
    private static final int DARK_CELL = -15327976;
    private static final int EDGE = -9931417;
    private static final int[][] DEST = new int[][]{
        {36, 37, 38, 39, 0, 1, 2, 3, 4, 5, 6, 7, 8, 40},
        {9, 10, 11, 12},
        {13, 14, 15, 16, 17, 18, 19, 20},
        {21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35},
        new int[0]
    };
    private final SurvivalShopScreen shop;
    private final LinkedHashMap<String, WarehouseScreen.Pick> plan = new LinkedHashMap<>();
    private final ArrayList<Button> widgets = new ArrayList<>();
    private final List<WarehouseScreen.PackCell> packed = new ArrayList<>();
    private final LinkedHashMap<String, Button> buttonAt = new LinkedHashMap<>();
    private final ArrayList<WarehouseScreen.StockRow> stockRows = new ArrayList<>();
    private FieldInventoryLayout layout;
    private Map<String, WarehouseGrid.Pos> positions = Map.of();
    private int gx;
    private int gy;
    private int box;
    private int mouseX;
    private int mouseY;
    private String moving;
    private boolean turn;
    private int x;
    private int y;
    private int w;
    private int h;
    private int body;
    private int foot;
    private int px;
    private int py;
    private int pw;
    private int ph;
    private int sx;
    private int sw;
    private int offset;
    private int visible;
    private int target;
    private boolean narrow;
    private boolean stockTab = true;
    private boolean compact;
    private boolean armed;
    private boolean showPack;
    private long askedAt;
    private String item;
    private String status = "";
    private ItemStack tooltip;

    WarehouseScreen(SurvivalShopScreen survivalShopScreen) {
        super(SurvivalShopScreen.legacyHeader(), survivalShopScreen.rules);
        this.shop = survivalShopScreen;
        this.readPack();
        this.readGrid();
    }

    private void readGrid() {
        LinkedHashMap<String, WarehouseGrid.Pos> linkedHashMap = new LinkedHashMap<>();
        if (this.shop.stockGrid.size() > 0) {
            for (Entry entry : this.shop.stockCounts.entrySet()) {
                String string = (String)entry.getKey();
                WarehouseGrid.Pos pos = WarehouseGrid.Pos.decode(num(this.shop.stockGrid, string, 0, 1, 108));
                if (pos != null && num(this.shop.stockCounts, string, 0, 1, 999) > 0 && string.length() <= 16) {
                    linkedHashMap.put(string, pos);
                }
            }
        }

        this.positions = (linkedHashMap.size() == this.shop.stockCounts.size() && WarehouseGrid.valid(linkedHashMap)
            ? linkedHashMap
            : Map.of());
    }

    private void readPack() {
        this.packed.clear();
        if (this.shop.packSlots == 27 || this.shop.packSlots == 36) {
            long l = 0L;

            for (JsonElement jsonElement : this.shop.packItems) {
                if (jsonElement.isJsonObject()) {
                    JsonObject jsonObject = jsonElement.getAsJsonObject();
                    int i = num(jsonObject, "x", -1, 0, 8);
                    int j = num(jsonObject, "y", -1, 0, 3);
                    int k = num(jsonObject, "w", 0, 1, 9);
                    int m = num(jsonObject, "h", 0, 1, 4);
                    if (i >= 0 && j >= 0 && k > 0 && m > 0 && i + k <= 9 && j + m <= this.shop.packSlots / 9) {
                        long n = 0L;

                        for (int o = j; o < j + m; o++) {
                            for (int p = i; p < i + k; p++) {
                                n |= 1L << o * 9 + p;
                            }
                        }

                        if ((l & n) == 0L) {
                            String string = SurvivalShopScreen.value(jsonObject, "stack", "", 8000);
                            if (!string.isEmpty()) {
                                try {
                                    ItemStack itemStack = KitUtil.decode(string);
                                    if (itemStack != null && !itemStack.m_41619_()) {
                                        this.packed.add(new WarehouseScreen.PackCell(itemStack, i, j, k, m));
                                        l |= n;
                                    }
                                } catch (RuntimeException runtimeException) {
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static int num(JsonObject jsonObject, String string, int i, int j, int k) {
        return SurvivalShopScreen.number(jsonObject, string, i, j, k);
    }

    void receive(JsonObject jsonObject) {
        this.askedAt = 0L;
        this.status = SurvivalShopScreen.value(jsonObject, "error", "", 400);
        if (this.status.isEmpty() || jsonObject.has("stockGrid") && jsonObject.has("catalog")) {
            this.shop.readOffers(jsonObject);
            this.readPack();
            this.readGrid();
            this.plan.entrySet().removeIf(entry -> this.shop.stock.getOrDefault(entry.getKey(), 0) < entry.getValue().amount());
        }

        this.moving = null;
        this.armed = false;
        this.refresh(null);
    }

    @Override
    public void update(JsonObject jsonObject) {
        if (!"survival".equals(SurvivalShopScreen.value(jsonObject, "phase", "", 32))) {
            Minecraft.m_91087_().m_91152_(new SelectScreen(jsonObject));
        }
    }

    @Override
    public void m_7379_() {
        if (this.askedAt == 0L) {
            if (this.moving != null) {
                this.moving = null;
                this.status = "";
                this.refresh(null);
            } else if (this.armed) {
                this.armed = false;
                this.status = "";
                this.refresh("depart");
            } else {
                Minecraft.m_91087_().m_91152_(this.shop);
            }
        }
    }

    @Override
    void launchError(String string) {
        this.status = string == null ? "" : string;
        this.armed = false;
    }

    private String chosenName() {
        SurvivalShopScreen.Offer offer = this.item == null ? null : this.shop.offers.get(this.item);
        return offer == null ? "" : offer.name();
    }

    private boolean intendedPack() {
        if (this.shop.packSlots != 27 && this.shop.packSlots != 36) {
            for (Entry entry : this.plan.entrySet()) {
                SurvivalShopScreen.Offer offer = this.shop.offers.get(entry.getKey());
                if (offer != null && ((WarehouseScreen.Pick)entry.getValue()).group() == 0 && offer.slot().equals("backpack")) {
                    return true;
                }
            }

            return false;
        } else {
            return true;
        }
    }

    private boolean appropriate(SurvivalShopScreen.Offer offer, int i) {
        if (i != 4 || this.intendedPack() && !offer.slot().equals("backpack")) {
            return i != 0 ? true : !offer.slot().isEmpty() || "equipment".equals(offer.kind()) || "devices".equals(offer.kind());
        } else {
            return false;
        }
    }

    private boolean canPut(int i) {
        if (this.askedAt != 0L) {
            return false;
        } else {
            SurvivalShopScreen.Offer offer = this.item == null ? null : this.shop.offers.get(this.item);
            if (offer != null && this.shop.stock.getOrDefault(offer.id(), 0) != 0 && this.appropriate(offer, i)) {
                WarehouseScreen.Pick pick = this.plan.get(offer.id());
                return pick == null || pick.group() != i || pick.amount() < this.shop.stock.getOrDefault(offer.id(), 0);
            } else {
                return false;
            }
        }
    }

    private void choose(String string) {
        this.item = string;
        this.armed = false;
        this.status = "";
        if (this.narrow) {
            this.stockTab = false;
        }

        this.refresh(this.narrow ? "place" + this.target : "pick:" + string);
    }

    private void put(int i) {
        if (this.canPut(i)) {
            WarehouseScreen.Pick pick = this.plan.get(this.item);
            int j = pick == null ? 1 : (pick.group() == i ? pick.amount() + 1 : pick.amount());
            this.plan.put(this.item, new WarehouseScreen.Pick(j, i));
            this.target = i;
            this.showPack = i == 4;
            this.armed = false;
            this.status = "";
            this.refresh("place" + i);
        }
    }

    private void undo() {
        WarehouseScreen.Pick pick = this.item == null ? null : this.plan.get(this.item);
        if (pick != null) {
            if (pick.amount() <= 1) {
                this.plan.remove(this.item);
            } else {
                this.plan.put(this.item, new WarehouseScreen.Pick(pick.amount() - 1, pick.group()));
            }

            this.armed = false;
            this.status = "";
            this.refresh("undo");
        }
    }

    private String validate() {
        if (!this.intendedPack() && this.plan.values().stream().anyMatch(pick -> pick.group() == 4)) {
            return "Для рюкзака: сначала наденьте его.";
        } else {
            for (Entry entry : this.plan.entrySet()) {
                SurvivalShopScreen.Offer offer = this.shop.offers.get(entry.getKey());
                int i = ((WarehouseScreen.Pick)entry.getValue()).amount();
                if (offer == null || i <= 0 || i > this.shop.stock.getOrDefault(entry.getKey(), 0)) {
                    return "Количество на складе изменилось.";
                }
            }

            return "";
        }
    }

    private void depart() {
        if (this.askedAt == 0L && this.moving == null && this.validate().isEmpty()) {
            if (this.plan.isEmpty() && !this.armed) {
                this.armed = true;
                this.status = "Выйти без вещей со склада? Купленное останется на складе.";
                this.refresh("depart");
            } else {
                JsonObject jsonObject = this.shop.request("depart");
                JsonObject jsonObject1 = new JsonObject();
                this.plan.forEach((string, pick) -> {
                    JsonObject jsonObject3 = new JsonObject();
                    jsonObject3.addProperty("n", pick.amount());
                    jsonObject3.addProperty("target", TARGETS[pick.group()]);
                    jsonObject1.add(string, jsonObject3);
                });
                jsonObject.add("take", jsonObject1);
                Minecraft.m_91087_().m_91152_(new SurvivalSetupScreen.Transition(this, "class", this.shop.channel(), jsonObject));
            }
        }
    }

    private void refresh(String string) {
        this.m_232761_();
        Button button = this.buttonAt.get(string);
        if (button != null && button.f_93623_) {
            this.m_7522_(button);
        }
    }

    private Button btn(String string, int i, int j, int k, int l, String string1, boolean bl, boolean bl1, boolean bl2, Runnable runnable) {
        Button button = this.m_142416_(TerminalUi.button(i, j, k, l, string1, bl, bl1, runnable));
        button.f_93623_ = bl2;
        this.widgets.add(button);
        this.buttonAt.put(string, button);
        return button;
    }

    @Override
    protected void m_7856_() {
        this.widgets.clear();
        this.buttonAt.clear();
        this.stockRows.clear();
        this.layout = null;
        this.box = 0;
        this.w = Math.min(860, this.f_96543_ - 12);
        this.h = Math.min(361, this.f_96544_ - 12);
        this.x = (this.f_96543_ - this.w) / 2;
        this.y = (this.f_96544_ - this.h) / 2;
        if (this.w >= 178 && this.h >= 154) {
            this.narrow = this.w < 392;
            this.body = this.y + (this.narrow ? 44 : 25);
            this.foot = this.y + this.h - 31;
            if (this.narrow) {
                int i = (this.w - 20) / 2;
                this.btn("tabInventory", this.x + 8, this.y + 24, i, 16, "ПОЛЕВОЙ КОМПЛЕКТ", !this.stockTab, false, true, () -> {
                    this.stockTab = false;
                    this.moving = null;
                    this.refresh("tabInventory");
                });
                this.btn("tabStock", this.x + 12 + i, this.y + 24, i, 16, "СКЛАД", this.stockTab, false, true, () -> {
                    this.stockTab = true;
                    this.refresh("tabStock");
                });
            }

            this.ph = this.foot - this.body;
            this.pw = this.narrow ? this.w - 16 : Math.min(354, Math.max(201, (this.w - 20) * 58 / 100));
            this.px = this.x + 8;
            this.py = this.body;
            this.sw = this.narrow ? this.pw : this.w - this.pw - 22;
            this.sx = this.narrow ? this.px : this.px + this.pw + 6;
            if (!this.narrow || !this.stockTab) {
                int o = this.ph - 41;
                int j = this.pw - 8;
                this.layout = FieldInventoryLayout.forViewport(j, o);
                this.compact = this.layout == null;
                int k = this.foot - 19;
                int l = (this.pw - 18) / 5;

                for (int m = 0; m < 5; m++) {
                    int n = m;
                    String[] strings = new String[]{"ЭКИП.", "КАРМ.", "РАЗГР.", "ГРУЗ", "РЮКЗ."};
                    this.btn("place" + m, this.px + 5 + m * (l + 2), k, l, 15, this.pw >= 330 ? TITLES[m] : strings[m], this.target == m, true, true, () -> {
                        this.target = n;
                        this.showPack = n == 4;
                        if (this.canPut(n)) {
                            this.put(n);
                        } else {
                            this.refresh("place" + n);
                        }
                    });
                }

                if (this.item != null && this.plan.containsKey(this.item)) {
                    int t = this.px + this.pw - 71;
                    int u = this.foot - 36;
                    this.btn("undo", t, u, 66, 14, "Вернуть −1", false, false, true, this::undo);
                }
            }

            if (!this.narrow || this.stockTab) {
                this.btn(
                    "refresh",
                    this.sx + this.sw - 51,
                    this.body + 3,
                    45,
                    13,
                    this.askedAt == 0L ? "Сверить" : "…",
                    false,
                    false,
                    this.askedAt == 0L,
                    this::fetch
                );
                if (!this.positions.isEmpty()) {
                    this.box = Math.max(0, Math.min(24, Math.min((this.sw - 12) / 9, (this.ph - 30) / 6)));
                    if (this.box < 7) {
                        this.box = 0;
                    }

                    this.gx = this.sx + (this.sw - 9 * this.box) / 2;
                    this.gy = this.body + 18;
                }

                if (this.box == 0) {
                    ArrayList arrayList = new ArrayList<>(this.shop.stock.keySet());
                    this.visible = Math.max(1, (this.ph - 39) / 22);
                    this.offset = Math.max(0, Math.min(this.offset, Math.max(0, arrayList.size() - this.visible)));

                    for (int q = 0; q < this.visible && q + this.offset < arrayList.size(); q++) {
                        String string = (String)arrayList.get(q + this.offset);
                        int s = this.body + 18 + q * 22;
                        this.stockRows.add(new WarehouseScreen.StockRow(string, this.sx + 5, s, this.sw - 10));
                        this.btn(
                            "pick:" + string,
                            this.sx + this.sw - 27,
                            s + 2,
                            21,
                            16,
                            Objects.equals(this.item, string) ? "✓" : "›",
                            Objects.equals(this.item, string),
                            false,
                            true,
                            () -> this.choose(string)
                        );
                    }

                    if (arrayList.size() > this.visible) {
                        this.btn("prev", this.sx + 5, this.foot - 16, 22, 13, "‹", false, false, this.offset > 0, () -> this.scroll(-this.visible));
                        this.btn(
                            "next",
                            this.sx + this.sw - 27,
                            this.foot - 16,
                            22,
                            13,
                            "›",
                            false,
                            false,
                            this.offset + this.visible < arrayList.size(),
                            () -> this.scroll(this.visible)
                        );
                    }
                }
            }

            int p = Math.min(108, this.w / 2 - 14);
            int r = Math.min(160, this.w - p - 18);
            this.btn("back", this.x + 8, this.foot + 2, p, 16, "К ЗАКУПКЕ", false, false, this.askedAt == 0L, this::m_7379_);
            String string1 = this.armed ? (this.w < 240 ? "БЕЗ ВЕЩЕЙ" : "ВЫЙТИ БЕЗ ВЕЩЕЙ") : "ВЫСАДКА";
            this.btn(
                "depart",
                this.x + this.w - r - 8,
                this.foot + 2,
                r,
                16,
                string1,
                false,
                true,
                this.askedAt == 0L && this.moving == null && this.validate().isEmpty(),
                this::depart
            );
        }
    }

    private void fetch() {
        if (this.askedAt == 0L) {
            this.moving = null;
            this.askedAt = System.nanoTime();
            this.status = "Запрашиваю остатки склада…";
            this.refresh(null);
            Net.toServer(this.shop.channel(), this.shop.request("warehouse").toString());
        }
    }

    @Override
    public void m_86600_() {
        if (this.askedAt != 0L && System.nanoTime() - this.askedAt > 8500000000L) {
            this.askedAt = 0L;
            this.status = "Нет ответа. Склад не обновлён.";
            this.refresh(null);
        }
    }

    private void scroll(int i) {
        this.offset += i;
        this.refresh(null);
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        if (this.box == 0
            && (!this.narrow || this.stockTab)
            && d >= this.sx
            && d < this.sx + this.sw
            && e >= this.body
            && e < this.foot
            && Double.isFinite(f)
            && f != 0.0) {
            this.scroll(f < 0.0 ? 1 : -1);
            return true;
        } else {
            return false;
        }
    }

    private WarehouseGrid.Pos mouseCell(double d, double e, boolean bl) {
        return this.box != 0 && !(d < this.gx) && !(e < this.gy) && !(d >= this.gx + 9 * this.box) && !(e >= this.gy + 6 * this.box)
            ? new WarehouseGrid.Pos((int)((d - this.gx) / this.box), (int)((e - this.gy) / this.box), bl)
            : null;
    }

    private String hovered(double d, double e) {
        WarehouseGrid.Pos pos = this.mouseCell(d, e, false);
        if (pos == null) {
            return null;
        } else {
            for (Entry entry : this.positions.entrySet()) {
                WarehouseGrid.Pos pos1 = (WarehouseGrid.Pos)entry.getValue();
                WarehouseGrid.Size size = WarehouseGrid.size((String)entry.getKey(), pos1.rotated());
                if (pos.x() >= pos1.x() && pos.x() < pos1.x() + size.w() && pos.y() >= pos1.y() && pos.y() < pos1.y() + size.h()) {
                    return (String)entry.getKey();
                }
            }

            return null;
        }
    }

    private void beginMove(String string, boolean bl) {
        this.moving = string;
        this.turn = this.positions.get(string).rotated() ^ bl;
        this.status = "";
        this.armed = false;
        this.refresh(null);
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        if (i == 82 && k == 0 && this.box > 0 && this.askedAt == 0L) {
            if (this.moving != null) {
                this.turn = !this.turn;
                return true;
            }

            String string = this.hovered(this.mouseX, this.mouseY);
            if (string == null && this.positions.containsKey(this.item)) {
                string = this.item;
            }

            if (string != null) {
                this.beginMove(string, true);
                return true;
            }
        }

        return super.m_7933_(i, j, k);
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        if (super.m_6375_(d, e, i)) {
            return true;
        } else {
            if (this.box > 0 && this.askedAt == 0L) {
                WarehouseGrid.Pos pos = this.mouseCell(d, e, this.turn);
                String string = this.hovered(d, e);
                if (i == 1 && pos != null) {
                    if (this.moving != null) {
                        this.moving = null;
                        this.status = "";
                        this.refresh(null);
                        return true;
                    }

                    if (string != null) {
                        this.beginMove(string, false);
                        return true;
                    }
                }

                if (i == 0 && pos != null && this.moving != null) {
                    if (!WarehouseGrid.canMove(this.positions, this.moving, pos)) {
                        this.status = "Предмет не помещается сюда.";
                        return true;
                    }

                    JsonObject jsonObject = this.shop.request("warehouse");
                    JsonObject jsonObject1 = new JsonObject();
                    jsonObject1.addProperty("id", this.moving);
                    jsonObject1.addProperty("from", this.positions.get(this.moving).encode());
                    jsonObject1.addProperty("to", pos.encode());
                    jsonObject1.addProperty("n", num(this.shop.stockCounts, this.moving, 0, 1, 999));
                    jsonObject.add("move", jsonObject1);
                    this.moving = null;
                    this.askedAt = System.nanoTime();
                    this.status = "Перемещаю предмет…";
                    this.refresh(null);
                    Net.toServer(this.shop.channel(), jsonObject.toString());
                    return true;
                }

                if (i == 0 && string != null) {
                    if (this.shop.stock.containsKey(string)) {
                        this.choose(string);
                    } else {
                        this.status = "Куплено, но предмет сейчас недоступен.";
                    }

                    return true;
                }
            }

            if (i == 0 && this.askedAt == 0L) {
                for (WarehouseScreen.StockRow stockRow : this.stockRows) {
                    if (d >= stockRow.x() && d < stockRow.x() + stockRow.w() && e >= stockRow.y() && e < stockRow.y() + 21) {
                        this.choose(stockRow.id());
                        return true;
                    }
                }

                return false;
            } else {
                return false;
            }
        }
    }

    private void drawStockGrid(GuiGraphics guiGraphics, int i, int j) {
        for (int k = 0; k < 6; k++) {
            for (int l = 0; l < 9; l++) {
                int m = this.gx + l * this.box;
                int n = this.gy + k * this.box;
                guiGraphics.m_280509_(m, n, m + this.box - 1, n + this.box - 1, -9931417);
                guiGraphics.m_280509_(m + 1, n + 1, m + this.box - 2, n + this.box - 2, -15327976);
            }
        }

        for (Entry entry : this.positions.entrySet()) {
            String string1 = (String)entry.getKey();
            WarehouseGrid.Pos pos1 = (WarehouseGrid.Pos)entry.getValue();
            WarehouseGrid.Size size = WarehouseGrid.size(string1, pos1.rotated());
            int o = this.gx + pos1.x() * this.box;
            int p = this.gy + pos1.y() * this.box;
            int q = o + size.w() * this.box - 1;
            int r = p + size.h() * this.box - 1;
            WarehouseScreen.Pick pick = this.plan.get(string1);
            SurvivalShopScreen.Offer offer = this.shop.offers.get(string1);
            int s = !Objects.equals(string1, this.item) && !Objects.equals(string1, this.moving) ? -9931417 : -614066;
            guiGraphics.m_280509_(o, p, q, r, s);
            guiGraphics.m_280509_(o + 1, p + 1, q - 1, r - 1, -14406106);
            guiGraphics.m_280588_(o + 1, p + 1, q - 1, r - 1);

            try {
                if (offer != null) {
                    ItemStack itemStack = offer.icon();
                    guiGraphics.m_280480_(itemStack, o + Math.max(1, (q - o - 16) / 2), p + Math.max(1, (r - p - 16) / 2));
                    int t = (num(this.shop.stockCounts, string1, 0, 1, 999) - (pick == null ? 0 : pick.amount())) * offer.units();
                    if ((t != 1 || pick != null) && q - o >= 19) {
                        this.label(guiGraphics, Integer.toString(t), q - 17, r - 9, 16, pick == null ? -987416 : -614066);
                    }

                    if (i >= o && i <= q && j >= p && j <= r) {
                        this.tooltip = itemStack;
                    }
                } else {
                    this.label(guiGraphics, "?", o + 2, p + 2, q - o - 3, -4274505);
                }
            } finally {
                guiGraphics.m_280618_();
            }
        }

        if (this.moving != null) {
            WarehouseGrid.Pos pos = this.mouseCell(i, j, this.turn);
            if (pos != null) {
                WarehouseGrid.Size size1 = WarehouseGrid.size(this.moving, this.turn);
                int u = this.gx + pos.x() * this.box;
                int v = this.gy + pos.y() * this.box;
                int wx = this.gx + Math.min(pos.x() + size1.w(), 9) * this.box - 1;
                int xx = this.gy + Math.min(pos.y() + size1.h(), 6) * this.box - 1;
                guiGraphics.m_280509_(u, v, wx, xx, WarehouseGrid.canMove(this.positions, this.moving, pos) ? -2142529182 : -1866647508);
            }
        }

        String string = this.hovered(i, j);
        SurvivalShopScreen.Offer offer1 = string == null ? null : this.shop.offers.get(string);
        WarehouseScreen.Pick pick1 = string == null ? null : this.plan.get(string);
        String string2 = this.moving != null
            ? "ЛКМ: положить  /  R: повернуть  /  ПКМ: отменить"
            : (pick1 != null && offer1 != null ? offer1.name() + " → " + pick1.amount() + " " + TITLES[pick1.group()] : "ПКМ: переместить  /  R: повернуть");
        this.label(guiGraphics, string2, this.sx + 8, this.gy + 6 * this.box + 3, this.sw - 16, -4274505);
    }

    private void label(GuiGraphics guiGraphics, String string, int i, int j, int k, int l) {
        if (k > 0) {
            TerminalUi.label(guiGraphics, this.f_96547_, string, i, j, k, l);
        }
    }

    private ItemStack at(int i) {
        LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
        return localPlayer == null ? null : localPlayer.m_150109_().m_8020_(i);
    }

    private static int inventorySlot(int i) {
        if (i >= 5 && i <= 8) {
            return 44 - i;
        } else if (i >= 36 && i <= 44) {
            return i - 36;
        } else {
            return i == 45 ? 40 : i;
        }
    }

    private void cell(GuiGraphics guiGraphics, ItemStack itemStack, int i, int j, int k, int l, boolean bl) {
        guiGraphics.m_280509_(i - 1, j - 1, i + 17, j + 17, bl ? -614066 : -9931417);
        guiGraphics.m_280509_(i, j, i + 16, j + 16, bl ? -12569052 : -15327976);
        if (itemStack != null && !itemStack.m_41619_()) {
            guiGraphics.m_280480_(itemStack, i, j);
            if (!bl) {
                guiGraphics.m_280370_(this.f_96547_, itemStack, i, j);
            }

            if (k >= i && k < i + 16 && l >= j && l < j + 16) {
                this.tooltip = itemStack;
            }
        }
    }

    private void region(GuiGraphics guiGraphics, FieldInventoryLayout.Region region, int i, int j, String string) {
        TerminalUi.panel(guiGraphics, i + region.x(), j + region.y(), region.w(), region.h(), -232773857, -10984878);
        if (string != null) {
            this.label(
                guiGraphics,
                string,
                i + region.x() + 5,
                j + region.y() + (region != this.layout.pockets && region != this.layout.rig ? 3 : 1),
                region.w() - 11,
                -4274505
            );
        }
    }

    private Map<Integer, ItemStack> ghosts() {
        HashMap hashMap = new HashMap();
        int[] i = new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8};

        for (Entry entry : this.plan.entrySet()) {
            SurvivalShopScreen.Offer offer = this.shop.offers.get(entry.getKey());
            WarehouseScreen.Pick pick = (WarehouseScreen.Pick)entry.getValue();
            if (offer != null && pick.group() != 4) {
                int j = -1;
                if (pick.group() == 0 && offer.slot().startsWith("armor:")) {
                    try {
                        j = Integer.parseInt(offer.slot().substring(6));
                    } catch (NumberFormatException numberFormatException) {
                    }
                }

                int[] k = pick.group() == 0 ? (j >= 36 && j <= 39 ? new int[]{j} : (offer.slot().equals("backpack") ? new int[0] : i)) : DEST[pick.group()];

                for (int l = 0; l < pick.amount(); l++) {
                    for (int m : k) {
                        ItemStack itemStack = this.at(m);
                        if ((itemStack == null || itemStack.m_41619_()) && !hashMap.containsKey(m)) {
                            hashMap.put(m, offer.icon());
                            break;
                        }
                    }
                }
            }
        }

        return hashMap;
    }

    private void drawLayout(GuiGraphics guiGraphics, int i, int j) {
        FieldInventoryLayout fieldInventoryLayout = this.layout;
        FieldInventoryLayout.Region region = fieldInventoryLayout.preview;
        int k = this.px + (this.pw - fieldInventoryLayout.width) / 2;
        int l = this.py + 3;
        this.region(guiGraphics, fieldInventoryLayout.gear, k, l, "ЭКИПИРОВКА");
        this.region(guiGraphics, fieldInventoryLayout.pockets, k, l, "КАРМАНЫ");
        this.region(guiGraphics, fieldInventoryLayout.rig, k, l, "РАЗГРУЗКА");
        this.region(guiGraphics, fieldInventoryLayout.cargo, k, l, "ГРУЗ");
        this.region(guiGraphics, fieldInventoryLayout.backpack, k, l, "РЮКЗАК");
        this.region(guiGraphics, fieldInventoryLayout.quick, k, l, null);
        this.region(guiGraphics, fieldInventoryLayout.craft, k, l, "ПОЛУЧЕНИЕ");
        int m = this.plannedIn(4);
        this.label(
            guiGraphics,
            this.shop.packSlots > 0 ? this.shop.packSlots + " ячеек  /  +" + m : (this.intendedPack() ? "Будет надет" : "Не надет"),
            k + fieldInventoryLayout.backpack.x() + 5,
            l + fieldInventoryLayout.backpack.y() + 16,
            fieldInventoryLayout.backpack.w() - 10,
            -4274505
        );
        this.label(
            guiGraphics,
            "Со склада",
            k + fieldInventoryLayout.craft.x() + 5,
            l + fieldInventoryLayout.craft.y() + 16,
            fieldInventoryLayout.craft.w() - 10,
            -4274505
        );
        this.label(
            guiGraphics,
            "по секциям",
            k + fieldInventoryLayout.craft.x() + 5,
            l + fieldInventoryLayout.craft.y() + 27,
            fieldInventoryLayout.craft.w() - 10,
            -614066
        );
        guiGraphics.m_280509_(k + region.x(), l + region.y(), k + region.x() + region.w(), l + region.y() + region.h(), -15327976);
        LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
        if (localPlayer != null) {
            guiGraphics.m_280588_(k + region.x() + 1, l + region.y() + 1, k + region.x() + region.w() - 1, l + region.y() + region.h() - 1);

            try {
                int n = k + region.x() + region.w() / 2;
                int o = l + region.y() + region.h() - 3;
                InventoryScreen.m_274545_(guiGraphics, n, o, fieldInventoryLayout.wide ? 42 : 25, n - i, l + region.y() + 15 - j, localPlayer);
            } finally {
                guiGraphics.m_280618_();
            }
        }

        Map map = this.ghosts();

        for (int q = 5; q <= 45; q++) {
            int p = inventorySlot(q);
            ItemStack itemStack = this.at(p);
            boolean bl = (itemStack == null || itemStack.m_41619_()) && map.containsKey(p);
            this.cell(guiGraphics, bl ? (ItemStack)map.get(p) : itemStack, k + fieldInventoryLayout.sx[q], l + fieldInventoryLayout.sy[q], i, j, bl);
        }
    }

    private int plannedIn(int i) {
        return this.plan.values().stream().filter(pick -> pick.group() == i).mapToInt(WarehouseScreen.Pick::amount).sum();
    }

    private void drawCompact(GuiGraphics guiGraphics, int i, int j) {
        this.label(guiGraphics, "ПОЛЕВОЙ ИНВЕНТАРЬ / " + TITLES[this.target], this.px + 7, this.py + 7, this.pw - 14, -987416);
        if (this.showPack || this.target == 4) {
            this.drawPack(guiGraphics, i, j, this.py + 19);
        } else if (this.ph >= 65) {
            Map map = this.ghosts();
            int k = this.px + 8;
            int l = this.py + 22;
            int m = Math.max(1, (this.pw - 14) / 18);
            int n = Math.max(1, (this.ph - 45) / 18);
            int o = 0;

            for (int p : DEST[this.target]) {
                if (o >= m * n) {
                    break;
                }

                ItemStack itemStack = this.at(p);
                boolean bl = (itemStack == null || itemStack.m_41619_()) && map.containsKey(p);
                this.cell(guiGraphics, bl ? (ItemStack)map.get(p) : itemStack, k + o % m * 18, l + o / m * 18, i, j, bl);
                o++;
            }
        }
    }

    private void drawPack(GuiGraphics guiGraphics, int i, int j, int k) {
        int l = this.px + Math.max(8, (this.pw - 162) / 2);
        if (this.shop.packSlots <= 0) {
            this.label(guiGraphics, this.intendedPack() ? "Рюкзак будет надет при высадке." : "Не надет", this.px + 8, k, this.pw - 16, -4274505);
        } else {
            int m = Math.max(6, Math.min(18, (this.foot - k - 38) / Math.max(1, this.shop.packSlots / 9)));
            if (m <= 6) {
                this.label(guiGraphics, this.shop.packSlots + " ячеек  /  +" + this.plannedIn(4) + " из склада", this.px + 8, k, this.pw - 16, -4274505);
            } else {
                l = this.px + Math.max(8, (this.pw - m * 9) / 2);

                for (int n = 0; n < this.shop.packSlots; n++) {
                    int o = l + n % 9 * m;
                    int p = k + n / 9 * m;
                    guiGraphics.m_280509_(o, p, o + m - 1, p + m - 1, -9931417);
                    guiGraphics.m_280509_(o + 1, p + 1, o + m - 2, p + m - 2, -15327976);
                }

                for (WarehouseScreen.PackCell packCell : this.packed) {
                    int t = l + packCell.col() * m;
                    int q = k + packCell.row() * m;
                    int r = packCell.width() * m;
                    int s = packCell.height() * m;
                    guiGraphics.m_280509_(t, q, t + r - 1, q + s - 1, -14406106);
                    guiGraphics.m_280588_(t, q, t + r - 1, q + s - 1);

                    try {
                        guiGraphics.m_280480_(packCell.stack(), t + 1, q + 1);
                    } finally {
                        guiGraphics.m_280618_();
                    }

                    if (i >= t && i < t + r && j >= q && j < q + s) {
                        this.tooltip = packCell.stack();
                    }
                }

                this.label(guiGraphics, "Подготовлено к укладке: " + this.plannedIn(4), this.px + 8, k + this.shop.packSlots / 9 * m + 4, this.pw - 16, -614066);
            }
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.m_280273_(guiGraphics);
        this.tooltip = null;
        this.mouseX = i;
        this.mouseY = j;
        if (this.w >= 178 && this.h >= 154) {
            TerminalUi.panel(guiGraphics, this.x, this.y, this.w, this.h, -232773857, -10984878);
            this.label(
                guiGraphics, this.w < 280 ? "ПОЛУЧЕНИЕ СНАРЯЖЕНИЯ" : "ПОЛЕВОЙ ТЕРМИНАЛ  /  ПОЛУЧЕНИЕ СНАРЯЖЕНИЯ", this.x + 9, this.y + 8, this.w - 18, -987416
            );
            if (!this.narrow || !this.stockTab) {
                TerminalUi.panel(guiGraphics, this.px, this.py, this.pw, this.ph, -233497833, -10984878);
                if (!this.compact && !this.showPack) {
                    this.drawLayout(guiGraphics, i, j);
                } else {
                    this.drawCompact(guiGraphics, i, j);
                }

                String string = this.chosenName();
                if (!string.isEmpty()) {
                    this.label(
                        guiGraphics,
                        string + " → выберите секцию",
                        this.px + 6,
                        this.foot - 32,
                        this.pw - (this.plan.containsKey(this.item) ? 78 : 12),
                        -614066
                    );
                }
            }

            if (!this.narrow || this.stockTab) {
                TerminalUi.panel(guiGraphics, this.sx, this.body, this.sw, this.ph, -233497833, -10984878);
                this.label(guiGraphics, "СКЛАД  /  КУПЛЕНО", this.sx + 8, this.body + 6, this.sw - 64, -614066);
                if (this.box > 0) {
                    this.drawStockGrid(guiGraphics, i, j);
                } else if (this.stockRows.isEmpty()) {
                    this.label(guiGraphics, "Нет купленных предметов", this.sx + 8, this.body + 32, this.sw - 16, -4274505);
                }

                for (WarehouseScreen.StockRow stockRow : this.stockRows) {
                    SurvivalShopScreen.Offer offer = this.shop.offers.get(stockRow.id());
                    if (offer != null) {
                        WarehouseScreen.Pick pick = this.plan.get(stockRow.id());
                        int k = this.shop.stock.getOrDefault(stockRow.id(), 0);
                        int l = pick == null ? 0 : pick.amount();
                        int m = stockRow.x();
                        int n = stockRow.y();
                        int o = stockRow.w();
                        guiGraphics.m_280509_(m, n, m + o, n + 21, Objects.equals(this.item, stockRow.id()) ? -14406106 : -15327976);
                        guiGraphics.m_280480_(offer.icon(), m + 2, n + 2);
                        this.label(guiGraphics, offer.name(), m + 22, n + 2, o - 48, -987416);
                        String string1 = "×" + (long)(k - l) * offer.units() + (pick == null ? "" : "  →  " + l + " " + TITLES[pick.group()]);
                        this.label(guiGraphics, string1, m + 22, n + 12, o - 47, pick == null ? -4274505 : -614066);
                        if (i >= m && i < m + 19 && j >= n && j < n + 21) {
                            this.tooltip = offer.icon();
                        }
                    }
                }
            }

            String string2 = this.status.isEmpty() ? this.validate() : this.status;
            if (string2.isEmpty() && !this.narrow) {
                string2 = "Выберите вещь справа, затем секцию слева.";
            }

            if (!string2.isEmpty()) {
                this.label(guiGraphics, string2, this.x + 9, this.foot + 20, this.w - 18, -614066);
            }

            for (Button button : this.widgets) {
                button.m_88315_(guiGraphics, i, j, f);
            }

            if (this.tooltip != null) {
                guiGraphics.m_280153_(this.f_96547_, this.tooltip, i, j);
            }
        } else {
            this.label(guiGraphics, "Уменьшите масштаб. Esc — назад", 4, 6, this.f_96543_ - 8, -987416);
        }
    }

    private record PackCell(ItemStack stack, int col, int row, int width, int height) {
    }

    private record Pick(int amount, int group) {
    }

    private record StockRow(String id, int x, int y, int w) {
    }
}
