package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import dev.shootermode.data.Settings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

public final class StarterShop {
    static final int BUDGET = 1200;
    private static final int MAX_LINES = 16;
    private static final String SBW = "superbwarfare:";
    private static final String CAPS = "caps_awim_tactical_gear_rework:";
    private static final String SM = "shootermode:";
    // Frozen Alpha122 definitions. Future additions must not change this legacy list.
    private static final List<StarterShop.Offer> LEGACY_OFFERS = List.of(
        offer("field-r", "superbwarfare:ak_12", "equipment", 480, 1, 1),
        offer("field-s", "superbwarfare:mp_5", "equipment", 340, 1, 1),
        offer("side", "superbwarfare:glock_17", "equipment", 230, 1, 1),
        new StarterShop.Offer("ammo-r", "superbwarfare:rifle_ammo", "ammo", 85, 2, 24, -1, List.of("field-r")),
        new StarterShop.Offer("ammo-s", "superbwarfare:handgun_ammo", "ammo", 65, 2, 24, -1, List.of("field-s", "side")),
        armor("pro-head", "caps_awim_tactical_gear_rework:koyotset_helmet", 210, 39),
        armor("pro-torso", "caps_awim_tactical_gear_rework:koyotset_chestplate", 310, 38),
        armor("pro-legs", "caps_awim_tactical_gear_rework:koyotset_leggings", 155, 37),
        armor("pro-feet", "caps_awim_tactical_gear_rework:koyotset_boots", 120, 36),
        offer("med", "superbwarfare:medical_kit", "supplies", 145, 2, 1),
        offer("wrap", "caps_awim_tactical_gear_rework:bandage", "supplies", 40, 4, 1),
        offer("bread", "minecraft:bread", "supplies", 30, 5, 1),
        offer("ration", "minecraft:cooked_beef", "supplies", 55, 4, 1),
        offer("light", "minecraft:torch", "supplies", 20, 2, 4),
        offer("knife", "minecraft:stone_sword", "equipment", 70, 1, 1),
        offer("pack", "shootermode:field_pack", "equipment", 240, 1, 1),
        offer("pda", "shootermode:pda", "devices", 150, 1, 1),
        offer("radio", "shootermode:radio", "devices", 130, 1, 1),
        // Static ordinary virtual goods: stable IDs also remain known when an optional mod is absent.
        offer("battery", "superbwarfare:battery", "energy", 120, 2, 1),
        offer("battery-small", "superbwarfare:small_battery_pack", "energy", 60, 4, 1),
        offer("battery-medium", "superbwarfare:medium_battery_pack", "energy", 120, 3, 1),
        offer("battery-large", "superbwarfare:large_battery_pack", "energy", 220, 2, 1),
        offer("plate", "superbwarfare:armor_plate", "protection", 80, 4, 1),
        offer("apple", "minecraft:apple", "provisions", 25, 5, 1),
        offer("carrot", "minecraft:carrot", "provisions", 20, 6, 1),
        offer("baked-potato", "minecraft:baked_potato", "provisions", 25, 5, 1),
        offer("cooked-chicken", "minecraft:cooked_chicken", "provisions", 45, 4, 1),
        offer("cooked-pork", "minecraft:cooked_porkchop", "provisions", 50, 4, 1),
        offer("cooked-cod", "minecraft:cooked_cod", "provisions", 40, 4, 1)
    );

    private static final List<StarterShop.Offer> OFFERS = LEGACY_OFFERS;

    static List<StarterShop.Offer> legacyOffers() { return LEGACY_OFFERS; }

    // Keep all definitions for existing warehouse stock, withdrawals and trade quotes.
    // The CAPS item displayed as Identification Tape uses the offer ID "wrap".
    public static boolean purchasable(String id) {
        return !"wrap".equals(id) && !"light".equals(id) && !"knife".equals(id);
    }

    private StarterShop() {
    }

    private static StarterShop.Offer offer(String string, String string1, String string2, int i, int j, int k) {
        return new StarterShop.Offer(string, string1, string2, i, j, k, -1, List.of());
    }

    private static StarterShop.Offer armor(String string, String string1, int i, int j) {
        return new StarterShop.Offer(string, string1, "protection", i, 1, 1, j, List.of());
    }

    static Map<String, StarterShop.Offer> available() {
        LinkedHashMap<String, StarterShop.Offer> linkedHashMap = new LinkedHashMap<>();

        for (StarterShop.Offer offer : OFFERS) {
            if (!make(offer, 1).m_41619_()) {
                linkedHashMap.put(offer.id(), offer);
            }
        }

        for (Entry entry : new ArrayList<>(linkedHashMap.entrySet())) {
            StarterShop.Offer offer1 = (StarterShop.Offer)entry.getValue();
            if (!offer1.requires().isEmpty()) {
                ItemStack itemStack = make(offer1, 1);
                List list = offer1.requires()
                    .stream()
                    .filter(linkedHashMap::containsKey)
                    .filter(string -> Readiness.match(make((StarterShop.Offer)linkedHashMap.get(string), 1), itemStack))
                    .toList();
                if (list.isEmpty()) {
                    linkedHashMap.remove(entry.getKey());
                } else {
                    linkedHashMap.put(
                        (String)entry.getKey(),
                        new StarterShop.Offer(
                            offer1.id(), offer1.item(), offer1.group(), offer1.price(), offer1.max(), offer1.units(), offer1.armorSlot(), list
                        )
                    );
                }
            }
        }

        return linkedHashMap;
    }

    static ItemStack make(StarterShop.Offer offer, int i) {
        ItemStack itemStack = KitUtil.make(offer.item(), i);
        if (itemStack.m_41619_()) {
            return ItemStack.f_41583_;
        } else {
            ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
            return resourceLocation != null && resourceLocation.toString().equals(offer.item()) && !Settings.bannedItems.contains(resourceLocation.toString())
                ? itemStack
                : ItemStack.f_41583_;
        }
    }

    static List<StarterShop.Offer> all() {
        return OFFERS;
    }

    static void describe(JsonObject jsonObject, boolean bl, JsonObject stock) {
        // A persistent catalog lookup failure must not prevent the protected response
        // from reaching preparation. No partial purchase offer list is trusted.
        try {
            if (WarehouseIntegrity.availabilityHidden(jsonObject)) {
                jsonObject.add("catalog", new JsonArray());
                return;
            }
            describeAvailable(jsonObject, bl, stock);
        } catch (RuntimeException unavailable) {
            jsonObject.add("catalog", new JsonArray());
            WarehouseIntegrity.hideAvailability(jsonObject);
        }
    }

    private static void describeAvailable(JsonObject jsonObject, boolean bl, JsonObject stock) {
        jsonObject.addProperty("budget", bl ? 0 : 1200);
        JsonArray jsonArray = new JsonArray();
        var map = available();

        for (StarterShop.Offer offer : map.values()) {
            // Older stock still needs its item descriptor to remain visible and withdrawable.
            if (!purchasable(offer.id()) && !stock.has(offer.id())) continue;
            ItemStack itemStack = make(offer, offer.units());
            JsonObject jsonObject1 = new JsonObject();
            jsonObject1.addProperty("id", offer.id());
            jsonObject1.addProperty("n", itemStack.m_41786_().getString());
            jsonObject1.addProperty("p", offer.price());
            jsonObject1.addProperty("cap", offer.max());
            jsonObject1.addProperty("group", offer.group());
            jsonObject1.addProperty("units", offer.units());
            if (offer.armorSlot() >= 0) {
                jsonObject1.addProperty("armorSlot", offer.armorSlot());
            }

            if (offer.id().equals("field-r") || offer.id().equals("field-s")) {
                jsonObject1.addProperty("equipSlot", "primary");
            }

            if (offer.id().equals("side")) {
                jsonObject1.addProperty("equipSlot", "secondary");
            }

            if (offer.id().equals("pack")) {
                jsonObject1.addProperty("equipSlot", "backpack");
            }

            jsonObject1.addProperty("stack", KitUtil.entry(-1, itemStack).nbt);
            if (!offer.requires().isEmpty()) {
                JsonArray jsonArray1 = new JsonArray();

                for (String string : offer.requires()) {
                    if (map.containsKey(string)) {
                        jsonArray1.add(string);
                    }
                }

                jsonObject1.add("requires", jsonArray1);
            }

            jsonArray.add(jsonObject1);
        }

        jsonObject.add("catalog", jsonArray);
    }

    static StarterShop.Result validate(JsonObject jsonObject, boolean bl) {
        JsonElement jsonElement = jsonObject.get("basket");
        if (jsonElement != null && jsonElement.isJsonObject()) {
            JsonObject jsonObject1 = jsonElement.getAsJsonObject();
            if (jsonObject1.entrySet().isEmpty()) {
                return new StarterShop.Result(List.of(), null);
            } else if (bl) {
                return StarterShop.Result.reject("Стартовая закупка уже использована. Можно выйти без закупки.");
            } else {
                return jsonObject1.entrySet().size() > 16
                    ? StarterShop.Result.reject("Слишком много позиций в корзине.")
                    : validateBasket(jsonObject1, available());
            }
        } else {
            return StarterShop.Result.reject("Не удалось прочитать корзину.");
        }
    }

    static StarterShop.Result validateBasket(JsonObject jsonObject, Map<String, StarterShop.Offer> map) {
        long l = 0L;
        ArrayList arrayList = new ArrayList();

        for (Entry entry : jsonObject.entrySet()) {
            StarterShop.Offer offer = (StarterShop.Offer)map.get(entry.getKey());
            if (offer == null || !purchasable(offer.id())) {
                return StarterShop.Result.reject("Позиция больше недоступна. Обновите список закупки.");
            }

            JsonElement jsonElement = (JsonElement)entry.getValue();
            int i = quantity(jsonElement);
            if (i < 1) {
                return StarterShop.Result.reject("Количество должно быть целым положительным числом.");
            }

            if (i > offer.max()) {
                return StarterShop.Result.reject("Превышен лимит позиции.");
            }

            l += (long)offer.price() * i;
            if (l > 99999L) {
                return StarterShop.Result.reject("Слишком большая сумма заказа.");
            }
        }

        for (StarterShop.Offer offer1 : map.values()) {
            if (jsonObject.has(offer1.id())) {
                arrayList.add(new StarterShop.Order(offer1, jsonObject.get(offer1.id()).getAsInt()));
            }
        }

        return jsonObject.has("field-r") && jsonObject.has("field-s")
            ? StarterShop.Result.reject("Выберите одно основное оружие.")
            : new StarterShop.Result(List.copyOf(arrayList), null);
    }

    static int quantity(JsonElement jsonElement) {
        return jsonElement != null
                && jsonElement.isJsonPrimitive()
                && jsonElement.getAsJsonPrimitive().isNumber()
                && jsonElement.getAsString().matches("[1-9][0-9]?")
            ? jsonElement.getAsInt()
            : 0;
    }

    record Offer(String id, String item, String group, int price, int max, int units, int armorSlot, List<String> requires) {
    }

    record Order(StarterShop.Offer offer, int quantity) {
    }

    record Result(List<StarterShop.Order> orders, String problem) {
        static StarterShop.Result reject(String string) {
            return new StarterShop.Result(List.of(), string);
        }
    }
}
