package dev.shootermode.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.shootermode.data.KitUtil;
import dev.shootermode.net.Net;
import dev.shootermode.survival.StarterShop;
import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.WarehouseGrid;
import dev.shootermode.survival.OwnedWarehouseView;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.survival.pack.FieldPacks;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class SurvivalShopScreen extends SelectScreen {
    static final int CATALOG_LIMIT = 80;
    static final int LINE_H = 25;
    static final String[] TABS = new String[]{"ВСЁ", "СНАРЯЖ.", "ЗАЩИТА", "ПРИПАСЫ", "СВЯЗЬ", "МЕДИЦИНА", "ЭНЕРГИЯ"};
    enum Section { BUY, CART, STOCK, SELL, ACCOUNT }
    Section section = Section.BUY;
    final PreparationEconomy economy = new PreparationEconomy();
    EditBox searchInput;
    EditBox cashInput;
    String search = "";
    final SurvivalSetupScreen rules;
    final boolean waves;
    final boolean breach;
    final LinkedHashMap<String, SurvivalShopScreen.Offer> offers = new LinkedHashMap<>();
    final LinkedHashMap<String, Integer> basket = new LinkedHashMap<>();
    int limit;
    int category;
    int catalogOffset;
    int focus;
    boolean claimed;
    boolean coherent;
    private long askedAt;
    final LinkedHashMap<String, Integer> stock = new LinkedHashMap<>();
    JsonObject stockGrid = new JsonObject();
    JsonObject stockCounts = new JsonObject();
    int packSlots;
    JsonArray packItems = new JsonArray();
    String status = "";
    BoardPanel.State state = new BoardPanel.State();
    JsonArray placed = new JsonArray();
    Map<String, WarehouseGrid.Pos> positions = Map.of();
    final LinkedHashMap<String, ItemStack> stored = new LinkedHashMap<>();
    boolean locked;
    OwnedWarehouseView warehouseView = OwnedWarehouseView.invalid();
    int startX;
    int startY;
    ItemStack held = BoardPanel.EMPTY;
    Map<String, SurvivalShopScreen.Pick> plan = new LinkedHashMap<>();
    Map<String, SurvivalShopScreen.Pick> proposed;
    String quote = "";
    String selected = "";
    String drag = "";
    String operation = "";
    boolean store;
    boolean cart;
    boolean armed;
    boolean turned;
    boolean medical;
    boolean protectedPrep;
    boolean equipmentPrep;
    boolean prepTransferV1;
    int missing = -1;
    int units = 1;
    int mouseX;
    int mouseY;
    private boolean fromPlan;
    static final String[] PRESETS = new String[]{"Разведка", "Штурм", "Помощь", "Медик"};

    SurvivalShopScreen(JsonObject jsonObject) {
        this(jsonObject, null, false, false);
    }

    SurvivalShopScreen(JsonObject jsonObject, SurvivalSetupScreen survivalSetupScreen, boolean bl, boolean bl1) {
        super(legacyHeader(), survivalSetupScreen);
        this.rules = survivalSetupScreen;
        this.waves = bl;
        this.breach = bl1;
        this.read(jsonObject);
    }

    static JsonObject legacyHeader() {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("phase", "survival");
        jsonObject.addProperty("mode", "survival");
        jsonObject.addProperty("myTeam", -1);
        jsonObject.addProperty("myClass", "");
        jsonObject.add("classes", new JsonArray());
        return jsonObject;
    }

    static String value(JsonObject jsonObject, String string, String string1, int i) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
            String string2 = jsonElement.getAsString();
            return string2.length() > i ? string1 : string2;
        } else {
            return string1;
        }
    }

    static int number(JsonObject jsonObject, String string, int i, int j, int k) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
            String string1 = jsonElement.getAsString();
            if (string1.length() <= 9 && !string1.isEmpty() && string1.chars().allMatch(m -> m >= 48 && m <= 57)) {
                int l = Integer.parseInt(string1);
                return l >= j && l <= k ? l : i;
            } else {
                return i;
            }
        } else {
            return i;
        }
    }

    private static int group(String id,String string) {
        // Preserve the server's published supplies descriptor for the existing medical offer.
        if ("med".equals(id) && "supplies".equals(string)) return 5;
        return switch (string) {
            case "protection" -> 2;
            case "supplies", "provisions" -> 3;
            case "devices" -> 4;
            case "medicine" -> 5;
            case "energy" -> 6;
            default -> 1;
        };
    }

    void readOffers(JsonObject jsonObject) {
        this.offers.clear();
        this.stockGrid = new JsonObject();
        this.stockCounts = new JsonObject();
        JsonElement jsonElement = jsonObject.get("catalog");
        JsonElement jsonElement1 = jsonObject.get("kitClaimed");
        this.claimed = jsonElement1 != null && jsonElement1.isJsonPrimitive() && jsonElement1.getAsJsonPrimitive().isBoolean() && jsonElement1.getAsBoolean();
        this.limit = number(jsonObject, "budget", -1, 0, 10000000);
        this.coherent = this.limit >= 0 && jsonElement != null && jsonElement.isJsonArray() && jsonElement.getAsJsonArray().size() <= CATALOG_LIMIT;
        if (!this.coherent) {
            this.limit = 0;
            this.status = "Каталог недоступен. Вернитесь назад и откройте его снова.";
            this.basket.clear();
        } else {
            Iterator iterator = jsonElement.getAsJsonArray().iterator();

            while (true) {
                JsonObject jsonObject1;
                String string;
                int i;
                int j;
                ItemStack itemStack;
                while (true) {
                    if (!iterator.hasNext()) {
                        this.basket
                            .entrySet()
                            .removeIf(
                                entry -> this.claimed || !StarterShop.purchasable(entry.getKey())
                                    || !this.offers.containsKey(entry.getKey()) || entry.getValue() > this.offers.get(entry.getKey()).cap()
                            );
                        this.stock.clear();
                        JsonElement jsonElement5 = jsonObject.get("stock");
                        if (jsonElement5 != null && jsonElement5.isJsonObject() && jsonElement5.getAsJsonObject().size() <= 18) {
                            this.stockCounts = jsonElement5.getAsJsonObject();
                        }

                        JsonElement jsonElement6 = jsonObject.get("stockGrid");
                        if (jsonElement6 != null && jsonElement6.isJsonObject() && jsonElement6.getAsJsonObject().size() <= 54) {
                            this.stockGrid = jsonElement6.getAsJsonObject();
                        }

                        if (jsonElement5 != null && jsonElement5.isJsonObject()) {
                            for (String string3 : this.offers.keySet()) {
                                i = number(jsonElement5.getAsJsonObject(), string3, 0, 1, 999);
                                if (i > 0) {
                                    this.stock.put(string3, i);
                                }
                            }
                        }

                        this.packSlots = number(jsonObject, "packSlots", 0, 0, 128);
                        JsonElement jsonElement7 = jsonObject.get("packItems");
                        this.packItems = jsonElement7 != null && jsonElement7.isJsonArray() && jsonElement7.getAsJsonArray().size() <= 36
                            ? jsonElement7.getAsJsonArray()
                            : new JsonArray();
                        return;
                    }

                    JsonElement jsonElement2 = (JsonElement)iterator.next();
                    if (jsonElement2.isJsonObject()) {
                        jsonObject1 = jsonElement2.getAsJsonObject();
                        string = value(jsonObject1, "id", "", 120);
                        if (!string.isBlank() && !this.offers.containsKey(string)) {
                            i = number(jsonObject1, "p", -1, 1, 10000000);
                            j = number(jsonObject1, "cap", 0, 1, 999);
                            String string1 = value(jsonObject1, "stack", "", 8000);
                            if (i >= 0 && j > 0 && !string1.isEmpty()) {
                                try {
                                    itemStack = KitUtil.decode(string1);
                                    break;
                                } catch (RuntimeException runtimeException) {
                                }
                            }
                        }
                    }
                }

                if (itemStack != null && !itemStack.m_41619_()) {
                    String string2 = itemStack.m_41786_().getString();
                    if (string2.isBlank()) {
                        string2 = value(jsonObject1, "n", string, 90);
                    }

                    if (string2.length() > 90) {
                        string2 = string2.substring(0, 89) + "…";
                    }

                    ArrayList arrayList = new ArrayList(4);
                    JsonElement jsonElement3 = jsonObject1.get("requires");
                    if (jsonElement3 != null && jsonElement3.isJsonArray() && jsonElement3.getAsJsonArray().size() <= 8) {
                        for (JsonElement jsonElement4 : jsonElement3.getAsJsonArray()) {
                            if (jsonElement4.isJsonPrimitive() && jsonElement4.getAsJsonPrimitive().isString() && jsonElement4.getAsString().length() <= 120) {
                                arrayList.add(jsonElement4.getAsString());
                            }
                        }
                    }

                    String string4 = value(jsonObject1, "equipSlot", "", 32);
                    int k = number(jsonObject1, "armorSlot", -1, 36, 39);
                    if (k >= 36) {
                        string4 = "armor:" + k;
                    }

                    this.offers
                        .put(
                            string,
                            new SurvivalShopScreen.Offer(
                                string,
                                string2,
                                i,
                                j,
                                group(string,value(jsonObject1, "group", "equipment", 32)),
                                itemStack,
                                number(jsonObject1, "units", 1, 1, 999),
                                string4,
                                List.copyOf(arrayList),
                                value(jsonObject1, "group", "equipment", 32)
                            )
                        );
                }
            }
        }
    }

    List<SurvivalShopScreen.Offer> catalog() {
        return this.cart ? this.selected() : this.offers.values().stream()
            .filter(offer -> StarterShop.purchasable(offer.id()))
            .filter(offer -> this.category == 0 || offer.group() == this.category)
            .filter(offer -> this.search.isBlank()
                || offer.name().toLowerCase(Locale.ROOT).contains(this.search.toLowerCase(Locale.ROOT).strip())
                || offer.id().toLowerCase(Locale.ROOT).contains(this.search.toLowerCase(Locale.ROOT).strip())
                || String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(offer.icon().m_41720_()))
                    .toLowerCase(Locale.ROOT).contains(this.search.toLowerCase(Locale.ROOT).strip()))
            .toList();
    }

    private List<SurvivalShopScreen.Offer> selected() {
        ArrayList arrayList = new ArrayList();

        for (String string : this.basket.keySet()) {
            SurvivalShopScreen.Offer offer = this.offers.get(string);
            if (offer != null) {
                arrayList.add(offer);
            }
        }

        return arrayList;
    }

    long spent() {
        long l = 0L;

        for (Entry entry : this.basket.entrySet()) {
            SurvivalShopScreen.Offer offer = this.offers.get(entry.getKey());
            if (offer != null) {
                l += (long)offer.price() * ((Integer)entry.getValue()).intValue();
            }
        }

        return l;
    }

    private boolean slotAvailable(SurvivalShopScreen.Offer offer) {
        return offer.slot().isEmpty() || this.selected().stream().noneMatch(offer2 -> !offer2.id().equals(offer.id()) && offer.slot().equals(offer2.slot()));
    }

    JsonObject request(String string) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("stage", string);
        if (this.rules != null) {
            jsonObject.addProperty("a", "survivalStart");
            jsonObject.addProperty("waves", this.waves);
            jsonObject.addProperty("breach", this.breach);
        }

        return jsonObject;
    }

    String channel() {
        return this.rules != null ? "admin" : "survivalChoose";
    }

    static boolean receiveWarehouse(String type, String payload) {
        if (!"survivalWarehouse".equals(type)) return false;
        Minecraft minecraft = Minecraft.m_91087_();
        SurvivalShopScreen active = minecraft.f_91080_ instanceof SurvivalShopScreen screen ? screen : null;
        try {
            if (payload == null || payload.length() > 524288) throw new IllegalArgumentException();
            JsonObject response = JsonParser.parseString(payload).getAsJsonObject();
            if (!"survival".equals(value(response, "phase", "", 32))) throw new IllegalArgumentException();
            if (active != null) active.receive(response);
            else if (minecraft.f_91080_ instanceof WarehouseScreen warehouseScreen) warehouseScreen.receive(response);
            else if (minecraft.f_91080_ instanceof SurvivalSetupScreen.Transition transition) {
                String error = value(response, "error", "", 400);
                if (!error.isEmpty()) {
                    JsonObject result = new JsonObject();
                    result.addProperty("stage", "class");
                    result.addProperty("error", error);
                    transition.result(result);
                }
            }
        } catch (RuntimeException invalid) {
            if (active != null) active.invalidateWarehouse();
        }
        return true;
    }

    /** Only an active preparation screen owns this response/quote. Never retain a
     * previously valid authorization after a malformed warehouse reply. */
    private void invalidateWarehouse() {
        this.cancelHand();
        this.locked = true;
        this.coherent = false;
        this.warehouseView = OwnedWarehouseView.invalid();
        this.quote = "";
        this.positions = Map.of();
        this.stock.clear();
        this.stored.clear();
        this.stockGrid = new JsonObject();
        this.stockCounts = new JsonObject();
        this.offers.clear();
        this.basket.clear();
        this.plan.clear();
        this.proposed = null;
        this.placed = new JsonArray();
        this.armed = false;
        this.selected = "";
        this.askedAt = 0L;
        this.operation = "";
        this.equipmentPrep = false;
        this.prepTransferV1 = false;
        this.economy.read(new JsonObject());
        this.economy.problem = "Обновите склад";
        this.status = "Некорректный ответ. Обновите склад.";
    }

    private void read(JsonObject jsonObject) {
        this.cancelHand();
        // Default to a protected empty presentation until all view fields are validated.
        this.locked = true;
        this.warehouseView = OwnedWarehouseView.invalid();
        this.positions = Map.of();
        this.stored.clear();
        this.quote = "";
        this.readOffers(jsonObject);
        boolean storedValid = true;
        if (jsonObject.has("stored") && jsonObject.get("stored").isJsonObject() && jsonObject.getAsJsonObject("stored").size() <= 54) {
            JsonObject jsonObject1 = jsonObject.getAsJsonObject("stored");

            for (Entry entry : jsonObject1.entrySet()) {
                String string = (String)entry.getKey();
                if (!string.matches("@[1-9][1-9]_[0-5][0-9]")) {
                    storedValid = false;
                } else {
                    try {
                        ItemStack itemStack = KitUtil.decode(value(jsonObject1, string, "", 2048));
                        if (itemStack != null && !itemStack.m_41619_()) this.stored.put(string, itemStack);
                        else storedValid = false;
                    } catch (RuntimeException invalid) {
                        storedValid = false;
                    }
                }
            }
        } else storedValid = false;

        this.quote = value(jsonObject, "quote", "", 64);
        // SupplyAccount issues UUID.randomUUID().toString(): canonical lowercase
        // RFC 4122 version-4 text, with the variant bits encoded in the fourth group.
        // Malformed full replies cannot keep even quote-less warehouse controls active.
        if (!this.quote.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")) {
            this.invalidateWarehouse();
            return;
        }
        if (jsonObject.has("board")) {
            this.state = BoardPanel.State.read(jsonObject.getAsJsonObject("board"));
        }

        this.placed = jsonObject.has("placed") ? jsonObject.getAsJsonArray("placed") : new JsonArray();
        this.warehouseView = storedValid && this.coherent ? OwnedWarehouseView.read(jsonObject, this.stored.keySet()) : OwnedWarehouseView.invalid();
        // A server-available row must also have a decoded local live offer. Otherwise
        // the view cannot safely drive warehouse transfer controls.
        for (var entry : this.warehouseView.rows().entrySet()) {
            var row = entry.getValue();
            Offer offer = this.offers.get(entry.getKey());
            var registered = offer == null ? null : net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(offer.icon().m_41720_());
            JsonObject exact = null;
            int matches = 0;
            for (JsonElement element : jsonObject.getAsJsonArray("catalog")) {
                if (element.isJsonObject() && value(element.getAsJsonObject(), "id", "", 120).equals(entry.getKey())) {
                    exact = element.getAsJsonObject();
                    matches++;
                }
            }
            if (row.available() && (matches != 1 || offer == null || registered == null || !registered.toString().equals(row.item())
                || offer.price() != row.price() || offer.cap() != row.max() || offer.units() != row.units()
                || !offer.kind().equals(row.category()) || offer.icon().m_41613_() != row.units()
                || number(exact, "units", -1, 1, 999) != row.units()
                || !value(exact, "group", "", 32).equals(row.category()))
                || !row.available() && (matches != 0 || offer != null)) {
                this.warehouseView = OwnedWarehouseView.invalid();
                break;
            }
        }
        if (this.warehouseView.reason().equals("PACKET")) {
            this.invalidateWarehouse();
            return;
        }
        this.locked = !this.warehouseView.reason().equals("OK");
        this.positions = this.warehouseView.positions();
        if (this.warehouseView.hidden()) {
            this.stock.clear();
            this.stored.clear();
        }
        if (this.locked) {
            this.plan.clear();
            this.proposed = null;
            this.placed = new JsonArray();
        }
        this.medical = jsonObject.has("medical") && jsonObject.get("medical").getAsBoolean();
        this.missing = number(jsonObject, "ammoWarning", -1, 0, 36);
        this.protectedPrep = jsonObject.has("protectedPrep") && jsonObject.get("protectedPrep").getAsBoolean();
        this.equipmentPrep = jsonObject.has("devicePrepEnabled") && jsonObject.get("devicePrepEnabled").getAsBoolean();
        this.prepTransferV1 = jsonObject.has("prepTransferV1") && jsonObject.get("prepTransferV1").isJsonPrimitive()
            && jsonObject.get("prepTransferV1").getAsJsonPrimitive().isBoolean() && jsonObject.get("prepTransferV1").getAsBoolean();
        if (!this.positions.containsKey(this.selected)) {
            this.selected = this.positions.keySet().stream().findFirst().orElse("");
        }

        this.units = Math.max(1, Math.min(this.units, this.quantity(this.selected)));
        this.coherent = this.coherent & !this.quote.isEmpty();
        this.economy.read(jsonObject);
        if (this.cashInput != null) this.cashInput.m_94144_("1");
        this.clearTextFocus();
    }

    @Override
    protected void m_7856_() {
        this.cancelHand();
        this.armed = false;
        this.economy.clearConfirmation();
        this.searchInput = new EditBox(this.f_96547_,229,50,202,15,Component.m_237113_("Поиск товара"));
        this.searchInput.m_94199_(64);
        this.searchInput.m_94182_(false);
        this.searchInput.m_94202_(InventoryInk.PAPER);
        this.searchInput.m_94205_(InventoryInk.QUIET);
        this.searchInput.m_94144_(this.search);
        this.searchInput.m_94151_(text -> {
            this.search = text;
            this.catalogOffset = this.focus = 0;
            this.armed = false;
        });
        this.cashInput = new EditBox(this.f_96547_,229,179,98,15,Component.m_237113_("Количество наличных"));
        this.cashInput.m_94199_(5);
        this.cashInput.m_94153_(text -> text.isEmpty() || text.chars().allMatch(c -> c >= '0' && c <= '9'));
        this.cashInput.m_94182_(false);
        this.cashInput.m_94202_(InventoryInk.PAPER);
        this.cashInput.m_94205_(InventoryInk.QUIET);
        this.cashInput.m_94144_("1");
        this.cashInput.m_94151_(text -> this.economy.clearConfirmation());
    }

    @Override
    public void update(JsonObject jsonObject) {
        if (!"survival".equals(value(jsonObject, "phase", "", 32))) {
            Minecraft.m_91087_().m_91152_(new SelectScreen(jsonObject));
        } else {
            this.askedAt = 0L;
            this.plan.clear();
            this.proposed = null;
            this.read(jsonObject);
            this.armed = false;
        }
    }

    @Override
    void launchError(String string) {
        this.status = string == null ? "" : string;
        this.askedAt = 0L;
        this.armed = false;
    }

    @Override
    public void m_7379_() {
        if (!this.drag.isEmpty()) {
            this.cancelHand();
        } else if (this.askedAt == 0L) {
            if (this.textFocused()) {
                this.clearTextFocus();
                this.economy.clearConfirmation();
                this.armed=false;
            } else if (this.economy.confirmation != null) {
                this.economy.clearConfirmation();
                this.status = "Подтверждение отменено";
            } else if (this.economyTab()) {
                this.tab(Section.STOCK);
            } else if (this.protectedPrep) {
                if(this.armed) {
                    this.armed = false;
                    this.status = "Выход ниже  ·  Без покупок";
                } else if(!this.basket.isEmpty() || !this.plan.isEmpty() || this.proposed!=null) {
                    this.status = "Сначала снимите корзину или план комплекта";
                } else {
                    PrepPauseScreen.open(Minecraft.m_91087_(),this);
                }
            } else {
                Minecraft.m_91087_().m_91152_(this.rules);
            }
        }
    }

    @Override
    public void m_86600_() {
        if (this.searchInput != null) this.searchInput.m_94120_();
        if (this.cashInput != null) this.cashInput.m_94120_();
        if (this.askedAt != 0L && System.nanoTime() - this.askedAt > 8500000000L) {
            this.armed = false;
            this.askedAt = 0L;
            this.proposed = null;
            if ("sync".equals(this.operation)) {
                this.status = "Нет ответа. Обновите склад.";
                this.economy.enabled = false;
                this.economy.problem = "Сначала обновите склад";
                this.quote = "";
                return;
            }

            this.status = "Проверяем состояние склада…";
            this.send("sync", this.request("warehouse"));
        }
    }

    private void receive(JsonObject jsonObject) {
        this.askedAt = 0L;
        this.armed = false;
        String string = this.operation;
        this.operation = "";
        String string1 = value(jsonObject, "error", "", 400);
        if (!string1.isEmpty()) {
            this.status = string1;
            this.proposed = null;
            this.read(jsonObject);
            if (this.locked || !jsonObject.has("arranged")) this.plan.clear();
        } else {
            this.read(jsonObject);
            if (this.warehouseView.reason().equals("PACKET")) return;
            this.status = ("exchange".equals(string) || "deviceMove".equals(string) || "packMove".equals(string) || "personalMove".equals(string)) ? "Перенос выполнен" : "";
            if ("sale".equals(string) || "cash".equals(string)) {
                this.status = "sale".equals(string) ? "Продажа выполнена" : "Счёт обновлён";
                this.plan.clear();
                this.proposed = null;
                return;
            }
            if ("purchase".equals(string) || "sync".equals(string)) {
                if ("purchase".equals(string) || !this.economyTab()) {
                    this.basket.clear();
                    this.section = Section.STOCK;
                    this.cart = false;
                    this.store = true;
                }
                this.status = "Склад обновлён";
            }

            if (!this.locked && jsonObject.has("arranged") && jsonObject.get("arranged").getAsBoolean()) {
                if (this.proposed != null) {
                    this.plan = this.proposed;
                }

                this.proposed = null;
                this.status = "Комплект проверен";
                if (!this.economyTab()) {
                    this.section = Section.STOCK;
                    this.cart = false;
                    this.store = true;
                }
            } else if (!this.plan.isEmpty()) {
                this.preview(new LinkedHashMap<>(this.plan));
            }
        }
    }

    private void send(String string, JsonObject jsonObject) {
        if (this.askedAt == 0L) {
            this.operation = string;
            this.askedAt = System.nanoTime();
            this.armed = false;
            this.economy.clearConfirmation();
            this.clearTextFocus();
            Net.toServer(this.channel(), jsonObject.toString());
        }
    }

    void edit(SurvivalShopScreen.Offer offer, int i) {
        if (offer != null && StarterShop.purchasable(offer.id()) && this.askedAt == 0L) {
            int j = this.basket.getOrDefault(offer.id(), 0) + i;
            this.armed = false;
            if (j <= 0) {
                this.basket.remove(offer.id());
                this.status = "";
            } else if (j + this.stock.getOrDefault(offer.id(), 0) > offer.cap()) {
                this.status = "Достигнут лимит на складе";
            } else if (!this.slotAvailable(offer)) {
                this.status = "Уже выбрано основное оружие";
            } else if (this.spent() + offer.price() > this.limit) {
                this.status = "Не хватает денег";
            } else {
                this.basket.put(offer.id(), j);
                this.status = "";
            }
        }
    }

    void suggest(int i) {
        if (i >= 0 && i < 4 && this.askedAt == 0L) {
            String[] strings = switch (i) {
                case 0 -> new String[]{"pda", "radio", "pack", "bread"};
                case 1 -> new String[]{"field-r", "ammo-r", "pro-torso", "ration"};
                case 2 -> new String[]{"field-s", "ammo-s", "pack", "radio", "med"};
                default -> new String[]{"med", "pack", "radio", "bread"};
            };
            int j = 0;

            for (String string : strings) {
                SurvivalShopScreen.Offer offer = this.offers.get(string);
                if (offer != null
                    && !this.stock.containsKey(string)
                    && !this.basket.containsKey(string)
                    && (
                        offer.requires().isEmpty()
                            || !offer.requires().stream().noneMatch(string1 -> this.basket.containsKey(string1) || this.stock.containsKey(string1))
                    )) {
                    int k = this.basket.size();
                    this.edit(offer, 1);
                    j += this.basket.size() - k;
                }
            }

            this.armed = false;
            this.status = "В корзину добавлено позиций  " + j;
        }
    }

    private void checkout() {
        if (this.askedAt == 0L && this.coherent) {
            if (this.basket.isEmpty()) {
                this.tab(true, false);
            } else if (this.locked) {
                this.status = "Предмет на складе недоступен";
            } else if (!this.armed) {
                this.armed = true;
                this.status = "Подтвердите покупку на " + this.spent();
            } else {
                JsonObject jsonObject = this.request("purchase");
                JsonObject jsonObject1 = new JsonObject();
                this.basket.forEach(jsonObject1::addProperty);
                jsonObject.add("basket", jsonObject1);
                jsonObject.addProperty("quote", this.quote);
                this.send("purchase", jsonObject);
            }
        }
    }

    static String area(int i) {
        return i >= 1000 && i < 1036 ? "backpack" : (i >= 9 && i < 36 ? (i < 13 ? "pockets" : (i < 21 ? "rig" : "cargo")) : "equipment");
    }

    private JsonObject items(Map<String, SurvivalShopScreen.Pick> map) {
        JsonObject jsonObject = new JsonObject();
        map.forEach((string, pick) -> {
            JsonObject jsonObject2 = new JsonObject();
            jsonObject2.addProperty("n", pick.n());
            jsonObject2.addProperty("target", area(pick.slot()));
            jsonObject2.addProperty("slot", pick.slot());
            jsonObject2.addProperty("turn", pick.turn());
            jsonObject.add(string, jsonObject2);
        });
        return jsonObject;
    }

    private void preview(Map<String, SurvivalShopScreen.Pick> map) {
        if (this.locked && !map.isEmpty()) { this.status="Предмет на складе недоступен"; return; }
        JsonObject jsonObject = this.request("warehouse");
        jsonObject.add("take", this.items(map));
        this.proposed = map;
        this.send("arrange", jsonObject);
    }

    private void skip() {
        if (this.warehouseView.reason().equals("PACKET")) {
            if (this.askedAt == 0L) this.send("sync", this.request("warehouse"));
            return;
        }
        if (this.protectedPrep && this.askedAt == 0L && Minecraft.m_91087_().f_91080_ == this) {
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("stage", "depart");
            jsonObject.add("take", new JsonObject());
            this.drag = "";
            this.armed = false;
            Minecraft.m_91087_().m_91152_(new SurvivalSetupScreen.Transition(this, "class", "survivalChoose", jsonObject));
        }
    }

    private void depart() {
        if (this.locked && !this.plan.isEmpty()) { this.status="Предмет на складе недоступен"; return; }
        if (this.askedAt == 0L && this.coherent) {
            if (!this.armed) {
                this.armed = true;
                this.status = this.plan.isEmpty() ? "Выйти без новых вещей?" : "Подтвердите выход с комплектом";
            } else {
                JsonObject jsonObject = this.request("depart");
                jsonObject.add("take", this.items(this.plan));
                this.armed = false;
                Minecraft.m_91087_().m_91152_(new SurvivalSetupScreen.Transition(this, "class", this.channel(), jsonObject));
            }
        }
    }

    private void undo(String string) {
        if (this.locked && this.positions.containsKey(string)) return;
        if (this.plan.containsKey(string)) {
            var linkedHashMap = new LinkedHashMap<>(this.plan);
            linkedHashMap.remove(string);
            if (string.equals("pack")) {
                linkedHashMap.entrySet().removeIf(entry -> BoardMenu.pack(((SurvivalShopScreen.Pick)entry.getValue()).slot()));
            }

            this.preview(linkedHashMap);
        }
    }

    private void tab(boolean stock, boolean cart) {
        this.tab(stock ? Section.STOCK : cart ? Section.CART : Section.BUY);
    }

    private void tab(Section next) {
        this.section = next;
        this.store = next == Section.STOCK;
        this.cart = next == Section.CART;
        this.armed = false;
        this.status = "";
        this.cancelHand();
        this.catalogOffset = 0;
        this.focus = 0;
        this.economy.clearConfirmation();
        this.clearTextFocus();
        if ((this.store || this.economyTab()) && this.quote.isEmpty()) {
            this.send("sync", this.request("warehouse"));
        }
    }

    boolean economyTab() { return this.section == Section.SELL || this.section == Section.ACCOUNT; }
    int catalogTop() { return this.cart ? 50 : 106; }
    int catalogRows() { return this.cart ? 8 : 5; }

    /** Category chips have one shared logical rectangle for rendering and input. */
    static int categoryX(int index) {
        int col=index<4?index:index-4, count=index<4?4:3;
        return 226+208*col/count;
    }
    static int categoryY(int index) { return index<4?67:85; }
    static int categoryWidth(int index) {
        int col=index<4?index:index-4, count=index<4?4:3;
        return 208*(col+1)/count-208*col/count-2;
    }
    static int categoryAt(int x,int y) {
        for(int i=0;i<TABS.length;i++){
            int left=categoryX(i), top=categoryY(i);
            if(x>=left && x<left+categoryWidth(i) && y>=top && y<top+16)return i;
        }
        return -1;
    }
    boolean economyReady() {
        var sale = this.economy.current();
        boolean warehouseSale = this.section==Section.SELL && sale!=null
            && (sale.source().equals("stored") || sale.source().equals("catalog"));
        return this.economy.enabled && this.askedAt == 0L && this.coherent
            && !this.quote.isEmpty() && this.plan.isEmpty() && this.proposed == null
            && (!this.locked || !warehouseSale);
    }
    boolean hasPlan() { return !this.plan.isEmpty() || this.proposed != null; }

    private void clearTextFocus() {
        if (this.searchInput != null) this.searchInput.m_93692_(false);
        if (this.cashInput != null) this.cashInput.m_93692_(false);
    }

    private boolean textFocused() {
        return this.section==Section.BUY && this.searchInput!=null && this.searchInput.m_93696_()
            || this.section==Section.ACCOUNT && this.cashInput!=null && this.cashInput.m_93696_();
    }

    int cashAmount() {
        if (this.cashInput == null) return 0;
        try { return Integer.parseInt(this.cashInput.m_94155_()); }
        catch (NumberFormatException ignored) { return 0; }
    }

    int cashAvailable() {
        return this.economy.cashOp.equals("deposit") ? Math.min(this.economy.cashTotal,
            Math.max(0,PreparationEconomy.CAP-this.limit)) : Math.max(0,this.limit);
    }

    void cashSet(int amount) {
        if (this.cashInput != null) this.cashInput.m_94144_(Integer.toString(Math.max(0,Math.min(PreparationEconomy.CAP,amount))));
        this.economy.clearConfirmation();
    }

    private void cashMode(String op) {
        this.economy.cashOp = op;
        this.economy.clearConfirmation();
        this.status = "";
    }

    private void economyCancel() {
        if (this.economy.confirmation != null) {
            this.economy.clearConfirmation();
            this.status = "Подтверждение отменено";
        } else if (this.hasPlan()) {
            this.economy.clearConfirmation();
            this.preview(Map.of());
        } else {
            this.tab(Section.STOCK);
        }
    }

    private void economyConfirm() {
        if (!this.economyReady()) {
            this.status = this.hasPlan() ? "Сначала снимите план комплекта" : this.economy.problem;
            return;
        }
        PreparationEconomy.Confirmation candidate;
        if (this.section == Section.SELL) {
            var sale = this.economy.current();
            if (sale == null || this.economy.amount < 1 || this.economy.amount > this.economy.availableSale(this.limit)) {
                this.status = "Нет доступного количества или баланс полон";
                return;
            }
            candidate = new PreparationEconomy.Confirmation(this.quote,"sale",sale.source(),sale.key(),this.economy.amount,sale.unit());
        } else {
            int amount = this.cashAmount();
            if (amount < 1 || amount > this.cashAvailable()) {
                this.economy.clearConfirmation();
                this.status = "Введите доступное количество";
                return;
            }
            candidate = new PreparationEconomy.Confirmation(this.quote,this.economy.cashOp,"","",amount,1);
        }
        this.clearTextFocus();
        if (!candidate.equals(this.economy.confirmation)) {
            this.economy.confirmation = candidate;
            this.status = (candidate.op().equals("sale") ? "К зачислению +" : "Подтвердите обмен: ") + candidate.total();
            return;
        }
        JsonObject request = this.request("warehouse");
        request.addProperty("quote",candidate.quote());
        JsonObject operation = new JsonObject();
        operation.addProperty("n", candidate.n());
        if (candidate.op().equals("sale")) {
            operation.addProperty("source",candidate.source());
            operation.addProperty("key",candidate.key());
            request.add("sale",operation);
            this.send("sale", request);
        } else {
            operation.addProperty("op",candidate.op());
            request.add("cash",operation);
            this.send("cash",request);
        }
    }

    private void economyClick(int x,int y,int button) {
        if (button != 0) {
            this.economy.clearConfirmation();
            return;
        }
        if (x >= 226 && x < 434 && y >= 276 && y < 297) {
            if (x < 297) this.economyCancel();
            else this.economyConfirm();
            return;
        }
        if (x < 226 || x >= 434) return;
        if (this.section == Section.SELL) {
            if (y >= 49 && y < 169) {
                this.economy.select(this.economy.offset+(y-49)/20);
            } else if (y >= 194 && y < 214) {
                if (x < 252) this.economy.saleAmount(this.economy.amount-1,this.limit);
                else if (x >= 282 && x < 307) this.economy.saleAmount(this.economy.amount+1,this.limit);
                else if (x >= 367) this.economy.saleAmount(this.economy.availableSale(this.limit),this.limit);
            }
        } else {
            if (y >= 130 && y < 149) this.cashMode(x < 330 ? "deposit" : "withdraw");
            else if (y >= 177 && y < 195 && x >= 332) this.cashSet(this.cashAvailable());
            else if (y >= 199 && y < 219) {
                if (x < 252) this.cashSet(this.cashAmount()-1);
                else if (x >= 282 && x < 307) this.cashSet(this.cashAmount()+1);
            }
        }
    }

    @Override
    public boolean m_5534_(char value,int modifiers) {
        if (this.askedAt != 0L) return true;
        if (this.section==Section.BUY && this.searchInput!=null && this.searchInput.m_93696_())
            return this.searchInput.m_5534_(value, modifiers);
        if (this.section==Section.ACCOUNT && this.cashInput!=null && this.cashInput.m_93696_())
            return this.cashInput.m_5534_(value, modifiers);
        return false;
    }

    BoardPanel panel() {
        LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
        Inventory inventory = localPlayer.m_150109_();
        Inventory inventory1 = new Inventory(localPlayer);

        for (int i = 0; i < Math.min(inventory.m_6643_(), 41); i++) {
            inventory1.m_6836_(i, inventory.m_8020_(i));
        }

        for (JsonElement jsonElement : this.placed) {
            JsonObject jsonObject = jsonElement.getAsJsonObject();
            int j = number(jsonObject, "i", -1, 0, 39);
            if (j >= 0 && inventory1.m_8020_(j).m_41619_()) {
                inventory1.m_6836_(j, KitUtil.decode(value(jsonObject, "stack", "", 8000)));
            }
        }

        return new BoardPanel(localPlayer, new BoardMenu(0, 0, false), this.state, inventory1);
    }

    private BoardPanel.Fit fit() {
        return BoardPanel.Fit.at(this.f_96543_, this.f_96544_);
    }

    private String proposal(BoardPanel.Box box) {
        if (box == null) {
            return "";
        } else {
            int i = destination(box);
            if (BoardMenu.pack(i)) {
                BoardPanel.Icon icon = this.state.icons.get(box.id());
                if (icon != null) {
                    i = icon.cell();
                }
            } else if (BoardMenu.grid(i) && box.id() >= 9 && box.id() < 36) {
                i = box.id();
            }

            for (Entry entry : this.plan.entrySet()) {
                if (i == ((SurvivalShopScreen.Pick)entry.getValue()).slot()) {
                    return (String)entry.getKey();
                }
            }

            return "";
        }
    }

    static int destination(BoardPanel.Box box) {
        return box == null ? -1 : (box.raw() >= 0 ? box.raw() : box.target());
    }

    boolean acceptable(SurvivalShopScreen.Offer offer, BoardPanel.Box box) {
        int i = destination(box);
        if (offer == null || box == null || !box.editable() || i < 0 || i == 1101 || i == 1102 || i == 40) {
            return false;
        } else if (i == 1100) {
            return "pack".equals(offer.id()) && (box.stack().m_41619_() || this.plan.containsKey("pack"));
        } else if (BoardMenu.pack(i)) {
            return !"pack".equals(offer.id()) && this.state.rows > 0;
        } else {
            return i >= 36 && i <= 39
                ? offer.slot().equals("armor:" + i)
                : i >= 9 && i < 36 || i < 9 && !offer.id().equals("pack") && FieldLoadout.accepts(i, offer.icon())
                    && (FieldLoadout.pocket(i) || offer.kind().equals("equipment") || offer.kind().equals("devices")
                        || FieldLoadout.supply(offer.icon()));
        }
    }

    private void put(String string, BoardPanel.Box box, boolean bl) {
        SurvivalShopScreen.Offer offer = this.offers.get(string);
        if (!this.acceptable(offer, box)) {
            this.status = "Выберите подходящую ячейку";
        } else {
            var linkedHashMap = new LinkedHashMap<>(this.plan);
            linkedHashMap.put(string, new SurvivalShopScreen.Pick(Math.min(this.units, this.stock.getOrDefault(string, 1)), destination(box), bl));
            this.preview(linkedHashMap);
        }
    }

    private void shift(String string) {
        if (this.locked && this.positions.containsKey(string)) return;
        if(packItemId(string)) {
            this.status="Выберите ячейку назначения";
            return;
        }
        if (equipmentId(string)) {
            this.moveDevice(string,"warehouse",0,false);
            return;
        }
        if ("$40".equals(string)) {
            int k=FieldDeviceSlots.kind(this.actual(string));
            if (k>0) this.moveDevice(string,"d"+k,0,false);
            else if (packStack(this.actual(string))) this.moveDevice(string,"worn",0,false);
            else if (ordinaryOffhandRecoveryItem(this.actual(string))) this.status="Выберите личную ячейку назначения";
            return;
        }
        if (!nativeId(string) && !this.stored.containsKey(string)) {
            SurvivalShopScreen.Offer offer = this.offers.get(string);
            if (offer != null) {
                BoardPanel boardPanel = this.panel();

                for (int i : new int[]{1100, 39, 38, 37, 36, 0, 1, 3, 4, 5, 6, 7, 8, 2}) {
                    for (BoardPanel.Box box : boardPanel.cells) {
                        if (destination(box) == i && box.stack().m_41619_() && this.acceptable(offer, box)
                                && (!FieldLoadout.pocket(i) || FieldLoadout.supply(offer.icon()))) {
                            this.put(string, box, false);
                            return;
                        }
                    }
                }

                for (BoardPanel.Box box1 : boardPanel.cells) {
                    if (BoardMenu.grid(box1.raw()) && box1.stack().m_41619_() && this.acceptable(offer, box1)) {
                        for (boolean bl : new boolean[]{false, true}) {
                            if (FieldGrid.fits(boardPanel.view, offer.icon(), box1.raw(), bl, -1)) {
                                this.put(string, box1, bl);
                                return;
                            }
                        }
                    }
                }

                this.status = "Нет свободного места";
            }
        } else {
            this.exchange(string, null, -1, -1, false);
        }
    }

    private void rearrange(String string, int i, int j, boolean bl) {
        if (this.locked) { this.status="Предмет на складе недоступен"; return; }
        WarehouseGrid.Pos pos = this.positions.get(string);
        if (pos != null) {
            if (i >= 235 && j >= 49 && i < 415 && j < 169) {
                WarehouseGrid.Pos pos1 = new WarehouseGrid.Pos((i - 235) / 20, (j - 49) / 20, bl);
                if (!pos.equals(pos1)) {
                    if (!WarehouseGrid.canMove(this.positions, string, pos1)) {
                        this.status = "Нет места на складе";
                    } else {
                        JsonObject jsonObject = new JsonObject();
                        jsonObject.addProperty("id", string);
                        jsonObject.addProperty("n", this.quantity(string));
                        jsonObject.addProperty("from", pos.encode());
                        jsonObject.addProperty("to", pos1.encode());
                        JsonObject jsonObject1 = this.request("warehouse");
                        jsonObject1.add("move", jsonObject);
                        this.send("move", jsonObject1);
                    }
                }
            }
        }
    }

    static boolean nativeId(String string) {
        return string.startsWith("$");
    }

    static boolean deviceId(String id) { return "d1".equals(id) || "d2".equals(id); }
    static boolean equipmentId(String id) { return deviceId(id) || "worn".equals(id); }
    private static boolean packStack(ItemStack item) {
        return !item.m_41619_() && item.m_41613_()==1
            && (item.m_150930_(FieldPacks.FIELD.get()) || item.m_150930_(FieldPacks.EXPEDITION.get()));
    }
    private static String deviceTarget(BoardPanel.Box box) {
        return box == null ? "" : box.target()==1101 ? "d1" : box.target()==1102 ? "d2" : "";
    }
    private String equipmentTarget(BoardPanel.Box box) {
        // Leave the catalog pack on the existing planned-purchase route.
        if (box!=null && box.target()==1100 && (nativeId(this.drag) || this.stored.containsKey(this.drag) || equipmentId(this.drag)))
            return "worn";
        return deviceTarget(box);
    }
    private static boolean shelfPoint(int x,int y) { return x>=235 && x<415 && y>=49 && y<169; }

    ItemStack movingDevice(String id) {
        ItemStack actual=this.actual(id);
        if (!actual.m_41619_()) return actual;
        Offer offer=this.offers.get(id);
        return offer==null ? BoardPanel.EMPTY : offer.icon();
    }

    boolean deviceDragRoute(BoardPanel.Box box) {
        if(ordinaryOffhandRecoverySource()) return false;
        return equipmentId(this.drag) || !equipmentTarget(box).isEmpty() || "$40".equals(this.drag);
    }

    private boolean deviceReady() {
        return this.equipmentPrep && this.askedAt==0L && !this.quote.isEmpty() &&
            this.plan.isEmpty() && this.proposed==null && !this.fromPlan;
    }

    boolean deviceCanTo(BoardPanel panel,BoardPanel.Box box,int x,int y) {
        if (!this.deviceReady() || this.locked && (shelfPoint(x,y) || !nativeId(this.drag) && !equipmentId(this.drag))) return false;
        ItemStack moving=this.movingDevice(this.drag);
        int kind=FieldDeviceSlots.kind(moving);
        String target=equipmentTarget(box);
        boolean pack="worn".equals(this.drag) || "worn".equals(target);
        if (pack ? !packStack(moving) : kind==0) return false;
        if ("worn".equals(target)) {
            return !equipmentId(this.drag) && box.editable() && box.stack().m_41619_()
                && (nativeId(this.drag) || this.stored.containsKey(this.drag));
        }
        if (!target.isEmpty()) {
            return !equipmentId(this.drag) && box.editable() && box.stack().m_41619_() &&
                target.equals("d"+kind) && (this.state.active!=kind || "$40".equals(this.drag));
        }
        if (!equipmentId(this.drag)) return false;
        if (shelfPoint(x,y)) return SupplyDrawing.at(this.positions,x,y).isEmpty();
        if (box==null || !box.editable() || !box.stack().m_41619_()) return false;
        int raw=box.raw();
        return raw==40 || raw>=0 && raw<36 && FieldLoadout.accepts(raw,moving) &&
            (!BoardMenu.grid(raw) || FieldGrid.fits(panel.view,moving,raw,this.turned,-1));
    }

    private static boolean ordinaryNative(String id) { return id.matches("\\$(?:[3-9]|[12][0-9]|3[0-5])"); }
    /** Only known ordinary vanilla supplies may recover from the otherwise restricted hand. */
    private static boolean ordinaryOffhandRecoveryItem(ItemStack stack) {
        if(stack.m_41619_() || !FieldLoadout.ordinaryThirdMismatch(stack) || !BoardMenu.nestable(stack)) return false;
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        if(id==null) return false;
        return switch(id.toString()) {
            case "minecraft:paper", "minecraft:bread", "minecraft:apple", "minecraft:carrot", "minecraft:potato",
                 "minecraft:baked_potato", "minecraft:beetroot", "minecraft:melon_slice", "minecraft:sweet_berries",
                 "minecraft:glow_berries", "minecraft:cookie", "minecraft:pumpkin_pie", "minecraft:cooked_beef",
                 "minecraft:cooked_porkchop", "minecraft:cooked_chicken", "minecraft:cooked_mutton",
                 "minecraft:cooked_rabbit", "minecraft:cooked_cod", "minecraft:cooked_salmon", "minecraft:beef",
                 "minecraft:porkchop", "minecraft:chicken", "minecraft:mutton", "minecraft:rabbit", "minecraft:cod",
                 "minecraft:salmon", "minecraft:book", "minecraft:feather", "minecraft:string", "minecraft:stick",
                 "minecraft:wheat", "minecraft:sugar", "minecraft:coal", "minecraft:charcoal", "minecraft:clay_ball",
                 "minecraft:brick", "minecraft:leather", "minecraft:iron_ingot", "minecraft:copper_ingot",
                 "minecraft:gold_ingot", "minecraft:flint" -> true;
            default -> false;
        };
    }
    private boolean ordinaryOffhandRecoverySource() {
        return "$40".equals(this.drag) && ordinaryOffhandRecoveryItem(this.held);
    }
    private boolean ordinaryRecoverySource() { return "$2".equals(this.drag) && FieldLoadout.ordinaryThirdMismatch(this.held); }
    private static boolean packItemId(String id) { return id.matches("p(?:[0-9]|[12][0-9]|3[0-5])"); }

    boolean personalDragRoute(BoardPanel.Box box,int x,int y) {
        return !this.drag.isEmpty() && (ordinaryOffhandRecoverySource() || packItemId(this.drag)
            || box!=null && ((ordinaryNative(this.drag) || ordinaryRecoverySource()) && x<216
                || BoardMenu.pack(box.target()) && this.stored.containsKey(this.drag)));
    }

    boolean personalCanTo(BoardPanel panel,BoardPanel.Box box,int x,int y) {
        if(!this.prepTransferV1 || !this.deviceReady() || this.held.m_41619_() || this.units<1 || this.units>this.quantity(this.drag)) return false;
        if(this.locked && (shelfPoint(x,y) || this.stored.containsKey(this.drag))) return false;
        if(ordinaryOffhandRecoverySource()) {
            ItemStack current=this.actual("$40");
            if(x>=216 || box==null || BoardMenu.pack(box.target()) || box.raw()<3 || box.raw()>35
                    || !ItemStack.m_150942_(current,this.held) || current.m_41613_()!=this.held.m_41613_()) return false;
        }
        if(packItemId(this.drag) && shelfPoint(x,y)) {
            String target=SupplyDrawing.at(this.positions,x,y);
            if(!target.isEmpty()) {
                ItemStack existing=this.actual(target);
                return this.stored.containsKey(target) && !existing.m_41619_() && existing.m_41720_()==this.held.m_41720_()
                    && existing.m_41613_()+this.units<=existing.m_41741_();
            }
            int wx=FieldGrid.width(this.held,this.turned),hy=FieldGrid.height(this.held,this.turned);
            int cx=(x-235)/20,cy=(y-49)/20;
            if(cx+wx>9 || cy+hy>6) return false;
            for(int i=0;i<wx;i++) for(int j=0;j<hy;j++)
                if(!SupplyDrawing.at(this.positions,235+(cx+i)*20+1,49+(cy+j)*20+1).isEmpty()) return false;
            return true;
        }
        if(box==null || !box.editable()) return false;
        int raw=box.raw();
        if(BoardMenu.pack(box.target())) {
            int ignore=packItemId(this.drag) && this.units==this.quantity(this.drag)?1000+Integer.parseInt(this.drag.substring(1)):-1;
            return BoardMenu.nestable(this.held) && this.state.fits(box.target(),BoardMenu.width(this.held,this.turned),BoardMenu.height(this.held,this.turned),ignore);
        }
        if(raw<3 || raw>=36 || !FieldLoadout.accepts(raw,this.held) || this.drag.equals("$"+raw)) return false;
        if(!box.stack().m_41619_()) {
            if(BoardMenu.grid(raw) && box.id()!=raw) return false;
            return (packItemId(this.drag)?box.stack().m_41720_()==this.held.m_41720_():ItemStack.m_150942_(box.stack(),this.held))
                && box.stack().m_41613_()+this.units<=box.stack().m_41741_();
        }
        int ignore=(ordinaryNative(this.drag) || ordinaryRecoverySource()) && this.units==this.quantity(this.drag)?raw(this.drag):-1;
        return !BoardMenu.grid(raw) || FieldGrid.fits(panel.view,this.held,raw,this.turned,ignore);
    }

    private void movePersonal(BoardPanel panel,BoardPanel.Box box,int x,int y) {
        if(!this.prepTransferV1) {
            this.status="Обновите мод на сервере для переноса";
            return;
        }
        if(!this.personalCanTo(panel,box,x,y)) {
            this.status="Недоступная ячейка или недостаточно места";
            return;
        }
        String to; int at=0;
        if(shelfPoint(x,y)) {
            String target=SupplyDrawing.at(this.positions,x,y);
            to=target.isEmpty()?"warehouse":target;
            at=target.isEmpty()?new WarehouseGrid.Pos((x-235)/20,(y-49)/20,this.turned).encode():this.positions.get(target).encode();
        } else if(BoardMenu.pack(box.target())) to="p"+(box.target()-1000);
        else to="$"+box.raw();
        JsonObject op=new JsonObject();
        op.addProperty("from",this.drag);op.addProperty("to",to);op.addProperty("n",this.units);
        op.addProperty("at",at);op.addProperty("turn",this.turned?1:0);
        JsonObject req=this.request("warehouse");req.addProperty("quote",this.quote);req.add("personalMove",op);
        this.send("personalMove",req);
    }

    private void moveDevice(String from,String to,int at,boolean turn) {
        if (this.locked && ((!nativeId(from) && !equipmentId(from)) || (!nativeId(to) && !equipmentId(to)))) {
            this.status="Предмет на складе недоступен";
            return;
        }
        if (!this.deviceReady()) {
            this.status="Сначала снимите план комплекта или обновите склад";
            return;
        }
        JsonObject op=new JsonObject();
        op.addProperty("from",from);
        op.addProperty("to",to);
        op.addProperty("at",at);
        op.addProperty("turn",turn ? 1 : 0);
        JsonObject req=this.request("warehouse");
        req.addProperty("quote",this.quote);
        String operationKey = "worn".equals(from) || "worn".equals(to) ? "packMove" : "deviceMove";
        req.add(operationKey,op);
        this.send(operationKey,req);
    }

    private static int raw(String string) {
        return Integer.parseInt(string.substring(1));
    }

    ItemStack actual(String string) {
        if(packItemId(string)) {
            BoardPanel.Icon icon=this.state.icons.get(1000+Integer.parseInt(string.substring(1)));
            return icon==null?BoardPanel.EMPTY:icon.item();
        }
        if (equipmentId(string)) {
            int cell=string.equals("worn") ? 1100 : string.equals("d1") ? 1101 : 1102;
            BoardPanel.Icon icon=this.state.icons.get(this.state.cells.getOrDefault(cell,cell));
            return icon==null ? BoardPanel.EMPTY : icon.item();
        }
        if (nativeId(string)) {
            LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
            return localPlayer == null ? BoardPanel.EMPTY : localPlayer.m_150109_().m_8020_(raw(string));
        } else {
            return this.stored.getOrDefault(string, BoardPanel.EMPTY);
        }
    }

    int quantity(String string) {
        ItemStack itemStack = this.actual(string);
        return itemStack.m_41619_() ? (this.warehouseView.rows().containsKey(string) ? this.warehouseView.rows().get(string).count() : this.stock.getOrDefault(string, 0)) : itemStack.m_41613_();
    }

    private void select(String string) {
        this.selected = string;
        this.units = this.plan.containsKey(string) ? this.plan.get(string).n() : Math.max(1, this.quantity(string));
        this.armed = false;
        this.status = "";
    }

    void cancelHand() {
        this.held = BoardPanel.EMPTY;
        this.drag = "";
        this.fromPlan = false;
    }

    private static int owner(BoardPanel.Box box) {
        if (box != null && box.editable() && box.raw() >= 0 && box.raw() < 40) {
            return BoardMenu.grid(box.raw()) && BoardMenu.grid(box.id()) ? box.id() : box.raw();
        } else {
            return -1;
        }
    }

    private void exchange(String string, BoardPanel.Box box, int i, int j, boolean bl) {
        if (this.locked) {
            this.status = "Предмет на складе недоступен";
        } else {
            boolean bl1 = nativeId(string);
            boolean bl2 = i < 0 && j < 0;
            ItemStack itemStack = this.actual(string);
            if (!itemStack.m_41619_()
                && this.units <= itemStack.m_41613_()
                && (this.held.m_41619_() || this.held.m_41613_() == itemStack.m_41613_() && ItemStack.m_150942_(this.held, itemStack))) {
                int k = bl1 ? raw(string) : (bl2 ? -1 : owner(box));
                if (!bl2 && k < 0) {
                    this.status = "Выберите личную ячейку";
                } else {
                    String string1 = string;
                    int l;
                    if (bl1) {
                        string1 = bl2 ? "" : SupplyDrawing.at(this.positions, i, j);
                        if (!string1.isEmpty() && !this.stored.containsKey(string1)) {
                            this.status = "Эта ячейка занята заказом";
                            return;
                        }

                        l = bl2
                            ? 0
                            : (string1.isEmpty() ? new WarehouseGrid.Pos((i - 235) / 20, (j - 49) / 20, bl).encode() : this.positions.get(string1).encode());
                    } else {
                        if (!this.stored.containsKey(string) || !this.positions.containsKey(string)) {
                            return;
                        }

                        l = this.positions.get(string).encode();
                    }

                    JsonObject jsonObject = this.request("warehouse");
                    jsonObject.addProperty("quote", this.quote);
                    jsonObject.add("take", this.items(this.plan));
                    JsonObject jsonObject1 = new JsonObject();
                    jsonObject1.addProperty("op", bl1 ? 0 : 1);
                    jsonObject1.addProperty("n", this.units);
                    jsonObject1.addProperty("slot", k + 1);
                    jsonObject1.addProperty("key", string1);
                    jsonObject1.addProperty("at", l);
                    jsonObject1.addProperty("turn", bl ? 1 : 0);
                    jsonObject.add("exchange", jsonObject1);
                    this.send("exchange", jsonObject);
                }
            } else {
                this.status = "Предмет изменился";
            }
        }
    }

    private void finish(int i, int j) {
        if (!this.drag.isEmpty()) {
            try {
                if (this.askedAt != 0L) {
                    return;
                }

                BoardPanel panel=this.panel();
                BoardPanel.Box deviceBox=i<216 ? panel.hit(i,j) : null;
                if(ordinaryOffhandRecoverySource()) {
                    this.movePersonal(panel,deviceBox,i,j);
                    return;
                }
                if (this.deviceDragRoute(deviceBox)) {
                    if (!this.deviceCanTo(panel,deviceBox,i,j)) {
                        this.status="Недоступная ячейка устройства";
                        return;
                    }
                    String target=equipmentTarget(deviceBox);
                    if (!target.isEmpty()) {
                        WarehouseGrid.Pos source=this.positions.get(this.drag);
                        this.moveDevice(this.drag,target,source==null ? 0 : source.encode(),false);
                    } else if (shelfPoint(i,j)) {
                        this.moveDevice(this.drag,"warehouse",new WarehouseGrid.Pos((i-235)/20,(j-49)/20,this.turned).encode(),this.turned);
                    } else {
                        this.moveDevice(this.drag,"$"+deviceBox.raw(),0,this.turned);
                    }
                    return;
                }
                if(this.personalDragRoute(deviceBox,i,j)) {
                    this.movePersonal(panel,deviceBox,i,j);
                    return;
                }
                if (i >= 216) {
                    if (i >= 235 && i < 415 && j >= 49 && j < 169) {
                        if (nativeId(this.drag)) {
                            this.exchange(this.drag, null, i, j, this.turned);
                            return;
                        } else {
                            if (this.fromPlan) {
                                this.undo(this.drag);
                            } else if (!this.drag.equals(SupplyDrawing.at(this.positions, i, j))) {
                                this.rearrange(this.drag, i, j, this.turned);
                                return;
                            }

                            return;
                        }
                    }

                    return;
                }

                if (nativeId(this.drag)) {
                    return;
                }

                BoardPanel.Box box = this.panel().hit(i, j);
                if (box != null) {
                    if (this.stored.containsKey(this.drag)) {
                        this.exchange(this.drag, box, i, j, this.turned);
                    } else {
                        this.put(this.drag, box, this.turned);
                    }

                    return;
                }
            } finally {
                this.cancelHand();
            }
        }
    }

    private void count(int i) {
        if (this.locked && this.positions.containsKey(this.selected)) return;
        this.units = Math.max(1, Math.min(Math.max(1, this.quantity(this.selected)), this.units + i));
        this.armed = false;
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        if (this.askedAt != 0L) {
            return true;
        } else {
            int j = this.fit().x(d);
            int k = this.fit().y(e);
            if (!this.drag.isEmpty()) {
                if (i == 0 && j >= 226 && j < 307 && k >= 194 && k < 214) {
                    this.count(j < 252 ? -1 : 1);
                    return true;
                } else {
                    if (i == 0) {
                        this.finish(j, k);
                    } else {
                        this.cancelHand();
                    }

                    return true;
                }
            } else if (i != 0 && i != 1) {
                return true;
            } else {
                if (j >= 226 && j < 434 && k >= 7 && k < 27 && i==0) {
                    int index = Math.min(4,(j-226)/42);
                    this.tab(Section.values()[index]);
                    return true;
                }
                if (this.section==Section.BUY && this.searchInput!=null && j>=226 && j<434 && k>=49 && k<65) {
                    this.clearTextFocus();
                    this.searchInput.m_93692_(true);
                    this.searchInput.m_6375_(j,k,i);
                    return true;
                }
                if (this.section==Section.ACCOUNT && this.cashInput!=null && j>=226 && j<331 && k>=177 && k<195) {
                    this.clearTextFocus();
                    this.cashInput.m_93692_(true);
                    this.cashInput.m_6375_(j,k,i);
                    return true;
                }
                this.clearTextFocus();
                if (this.economyTab()) {
                    this.economyClick(j,k,i);
                    return true;
                }
                if (this.section==Section.BUY && j>=226 && j<434 && k>=67 && k<101) {
                    int category=categoryAt(j,k);
                    if(category>=0){
                        this.category=category;
                        this.catalogOffset=this.focus=0;
                        this.armed=false;
                    }
                    return true;
                }
                if (!this.store && j < 216) {
                    BoardPanel.Box box = this.panel().hit(j, k);
                    if (box != null && !box.stack().m_41619_()) {
                        this.tab(true, false);
                    }
                }

                if (this.protectedPrep && j >= 226 && j < 434 && k >= 237 && k < 257) {
                    if (i == 0) {
                        this.skip();
                    }

                    return true;
                } else if (k >= 276 && k < 297 && j >= 226 && j < 434) {
                    if (j < 297) {
                        this.tab(!this.store, false);
                    } else if (this.store) {
                        this.depart();
                    } else {
                        this.checkout();
                    }

                    return true;
                } else {
                    this.armed = false;
                    if (!this.store) {
                        if (!this.cart && j >= 226 && j < 434 && k >= 238 && k < 254) {
                            this.suggest((j - 226) / 52);
                            return true;
                        } else {
                            var list = this.catalog();
                            if (j >= 226 && j < 434 && k >= this.catalogTop() && k < this.catalogTop()+this.catalogRows()*20) {
                                int m = this.catalogOffset + (k - this.catalogTop()) / 20;
                                if (m < list.size()) {
                                    this.focus = m;
                                    this.edit((SurvivalShopScreen.Offer)list.get(m), i != 1 && (j < 371 || j >= 393) ? 1 : -1);
                                }
                            }

                            return true;
                        }
                    } else if (j >= 226 && j < 434 && k >= 194 && k < 214) {
                        if (j < 252) {
                            this.count(-1);
                        } else if (j >= 282 && j < 307) {
                            this.count(1);
                        } else if (j >= 309 && j < 367) {
                            this.undo(this.selected);
                        } else if (j >= 367) {
                            this.shift(this.selected);
                        }

                        return true;
                    } else {
                        String string = SupplyDrawing.at(this.positions, j, k);
                        this.fromPlan = false;
                        if (this.locked && !string.isEmpty()) {
                            this.select(string);
                            return true;
                        }
                        if (string.isEmpty()) {
                            BoardPanel.Box box1 = this.panel().hit(j, k);
                            string = this.proposal(box1);
                            this.fromPlan = !string.isEmpty();
                            if (!this.fromPlan && box1 != null && !box1.stack().m_41619_()) {
                                String device=box1.target()==1100 ? "worn" : deviceTarget(box1);
                                int l = box1.raw()==40 && (FieldDeviceSlots.kind(box1.stack())>0 || packStack(box1.stack())
                                        || box1.editable() && ordinaryOffhandRecoveryItem(box1.stack())) ? 40 : owner(box1);
                                if(BoardMenu.pack(box1.target()) && BoardMenu.pack(box1.id()) && box1.editable()) {
                                    string="p"+(box1.id()-1000);
                                } else if (!device.isEmpty() && box1.editable()) {
                                    string=device;
                                } else if (l < 0) {
                                    this.status = "Сначала переложите в карман";
                                    return true;
                                } else {
                                    string = "$" + l;
                                }
                            }
                        }

                        if (string.isEmpty()) {
                            return true;
                        } else {
                            if (!string.equals(this.selected) || nativeId(string) || equipmentId(string) || packItemId(string) || this.stored.containsKey(string) || this.fromPlan) {
                                this.select(string);
                            }

                            boolean bl = nativeId(string) || equipmentId(string) || packItemId(string) || this.stored.containsKey(string);
                            if (i == 1 && !bl) {
                                this.undo(string);
                                return true;
                            } else {
                                if (i == 1) {
                                    this.units = (this.quantity(string) + 1) / 2;
                                }

                                if (m_96638_() && bl) {
                                    this.units = this.quantity(string);
                                }

                                if (m_96638_()) {
                                    if (this.fromPlan) {
                                        this.undo(string);
                                    } else if(packItemId(string)) {
                                        this.status="Выберите ячейку назначения";
                                    } else {
                                        this.shift(string);
                                    }

                                    return true;
                                } else {
                                    this.drag = string;
                                    this.startX = j;
                                    this.startY = k;
                                    this.held = this.actual(string).m_41777_();
                                    this.turned = this.fromPlan
                                        ? this.plan.get(string).turn()
                                        : (equipmentId(string) ? false : packItemId(string) ? this.state.icons.get(1000+Integer.parseInt(string.substring(1))).rotated() : nativeId(string) ? FieldGrid.turned(this.held) : this.positions.get(string).rotated());
                                    return true;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public boolean m_6348_(double d, double e, int k) {
        if (this.drag.isEmpty()) {
            return true;
        } else {
            int i = this.fit().x(d);
            int j = this.fit().y(e);
            if (Math.abs(i - this.startX) > 2 || Math.abs(j - this.startY) > 2) {
                this.finish(i, j);
            }

            return true;
        }
    }

    @Override
    public boolean m_7979_(double d, double e, int i, double f, double g) {
        return true;
    }

    @Override
    public boolean m_6050_(double e, double f, double d) {
        if (this.askedAt != 0L) return true;
        if (this.section == Section.SELL) {
            this.economy.scroll(d < 0.0 ? 1 : -1);
        } else if (!this.store && !this.economyTab()) {
            this.catalogOffset = Math.max(0, Math.min(this.catalog().size() - this.catalogRows(), this.catalogOffset + (d < 0.0 ? 1 : -1)));
        }

        return true;
    }

    @Override
    public boolean m_7933_(int i, int l, int m) {
        if (i == 256) {
            this.m_7379_();
            return true;
        } else if (this.askedAt != 0L) {
            return true;
        } else if (this.textFocused()) {
            if (i==257 || i==335 || i==258) this.clearTextFocus();
            else if (this.section==Section.BUY) this.searchInput.m_7933_(i,l,m);
            else this.cashInput.m_7933_(i,l,m);
            return true;
        } else if (this.economyTab()) {
            if (i==258) this.tab(Section.values()[(this.section.ordinal()+1)%Section.values().length]);
            else if (this.section==Section.SELL) {
                if (i==264 || i==265) this.economy.focus(i==264?1:-1);
                else if (i==61 || i==334 || i==262) this.economy.saleAmount(this.economy.amount+1,this.limit);
                else if (i==45 || i==333 || i==263) this.economy.saleAmount(this.economy.amount-1,this.limit);
            }
            // No Enter/Space can depart or transact from an economy pane.
            return true;
        } else if (this.protectedPrep && i == 32 && !this.store && this.drag.isEmpty()) {
            this.skip();
            return true;
        } else if (i == 258) {
            this.tab(Section.values()[(this.section.ordinal()+1)%Section.values().length]);
            return true;
        } else if (i != 257 && i != 335) {
            if (i == 82 && this.store) {
                if (!this.drag.isEmpty()) {
                    this.turned = !this.turned;
                } else if (this.positions.containsKey(this.selected)) {
                    WarehouseGrid.Pos pos = this.positions.get(this.selected);
                    this.rearrange(this.selected, 235 + pos.x() * 20, 49 + pos.y() * 20, !pos.rotated());
                }

                return true;
            } else {
                int j = i == 264 ? 1 : (i == 265 ? -1 : 0);
                int k = i != 262 && i != 61 && i != 334 ? (i != 263 && i != 45 && i != 333 ? 0 : -1) : 1;
                if (!this.store) {
                    var list = this.catalog();
                    if (list.isEmpty()) {
                        return true;
                    }

                    this.focus = Math.max(0, Math.min(list.size() - 1, this.focus + j));
                    if (this.focus < this.catalogOffset) {
                        this.catalogOffset = this.focus;
                    }

                    if (this.focus >= this.catalogOffset + this.catalogRows()) {
                        this.catalogOffset = this.focus - this.catalogRows()+1;
                    }

                    if (k != 0) {
                        this.edit((SurvivalShopScreen.Offer)list.get(this.focus), k);
                    }
                } else if (!this.positions.isEmpty() || !this.drag.isEmpty()) {
                    if (!this.drag.isEmpty()) {
                        if (k != 0) {
                            this.count(k);
                        }

                        if (i == 32) {
                            this.shift(this.drag);
                            this.cancelHand();
                        }

                        return true;
                    }

                    var arrayList = new ArrayList<>(this.positions.keySet());
                    if (j != 0) {
                        this.select((String)arrayList.get(Math.floorMod(arrayList.indexOf(this.selected) + j, arrayList.size())));
                    }

                    if (k != 0) {
                        this.count(k);
                    }

                    if (i == 261 || i == 259) {
                        this.undo(this.selected);
                    }

                    if (i == 32) {
                        this.shift(this.selected);
                    }
                }

                return true;
            }
        } else if (!this.drag.isEmpty()) {
            this.cancelHand();
            return true;
        } else {
            if (this.store) {
                this.depart();
            } else {
                this.checkout();
            }

            return true;
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.mouseX = i;
        this.mouseY = j;
        if (Minecraft.m_91087_().f_91074_ != null) {
            InventoryInk.dim(guiGraphics);
            BoardPanel.Fit fit = this.fit();
            fit.start(guiGraphics);
            ItemStack itemStack = BoardPanel.EMPTY;

            try {
                itemStack = SupplyDrawing.draw(this, this.panel(), guiGraphics, this.f_96547_, fit.x(i), fit.y(j), this.askedAt != 0L);
            } finally {
                fit.end(guiGraphics);
            }

            if (!itemStack.m_41619_() && this.drag.isEmpty()) {
                guiGraphics.m_280153_(this.f_96547_, itemStack, i, j);
            }
        }
    }

    record Offer(String id, String name, int price, int cap, int group, ItemStack icon, int units, String slot, List<String> requires, String kind) {
    }

    record Pick(int n, int slot, boolean turn) {
    }

    private record Shown(SurvivalShopScreen.Offer offer, int units, boolean inBasket, int x, int y, int w) {
    }
}
