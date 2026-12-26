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

    /** Extensions are explicit, immutable purchase descriptors, never registry-discovered.
     * Each new row has a fixed version and footprint independent of addon availability. */
    record Extension(StarterShop.Offer offer, int version, int width, int height) {}
    private static final List<Extension> EXTENSIONS = List.of(
        new Extension(offer("cooked-salmon", "minecraft:cooked_salmon", "provisions", 45, 4, 1), 1, 1, 1),
        new Extension(offer("cooked-mutton", "minecraft:cooked_mutton", "provisions", 45, 4, 1), 1, 1, 1),
        new Extension(offer("beetroot", "minecraft:beetroot", "provisions", 10, 6, 1), 1, 1, 1),
        new Extension(offer("dried-kelp", "minecraft:dried_kelp", "provisions", 8, 6, 1), 1, 1, 1),
        new Extension(offer("cookie", "minecraft:cookie", "provisions", 12, 6, 1), 1, 1, 1),
        new Extension(offer("pumpkin-pie", "minecraft:pumpkin_pie", "provisions", 45, 4, 1), 1, 1, 1)
    );
    private static final List<StarterShop.Offer> OFFERS = catalog();

    private static List<StarterShop.Offer> catalog() {
        var ids = new java.util.HashSet<String>();
        var items = new java.util.HashSet<String>();
        var result = new ArrayList<StarterShop.Offer>(LEGACY_OFFERS);
        for (Extension extension : EXTENSIONS) {
            var offer = extension.offer();
            if (extension.version() != 1 || extension.width() < 1 || extension.width() > 9
                || extension.height() < 1 || extension.height() > 6 || !CatalogBrowse.id(offer.id())
                || offer.price() < 1 || offer.max() < 1 || offer.units() < 1) throw new IllegalStateException("catalog descriptor");
            result.add(offer);
        }
        for (StarterShop.Offer offer : result)
            if (!ids.add(offer.id()) || !items.add(offer.item())) throw new IllegalStateException("duplicate catalog descriptor");
        if (result.size() > CatalogBrowse.DATASET_MAX) throw new IllegalStateException("catalog limit");
        return List.copyOf(result);
    }

    static List<StarterShop.Offer> catalogOffers() { return OFFERS; }
    static Extension extension(String id) { return EXTENSIONS.stream().filter(e -> e.offer().id().equals(id)).findFirst().orElse(null); }
    static int descriptorVersion(String id) {
        if (knownLegacy(id)) return 1;
        Extension e = extension(id);
        if (e == null) throw new IllegalArgumentException("unknown catalog descriptor");
        return e.version();
    }

    static List<StarterShop.Offer> legacyOffers() { return LEGACY_OFFERS; }

    // Keep all definitions for existing warehouse stock, withdrawals and trade quotes.
    // The CAPS item displayed as Identification Tape uses the offer ID "wrap".
    public static boolean purchasable(String id) {
        return knownCatalog(id) && !"wrap".equals(id) && !"light".equals(id) && !"knife".equals(id);
    }

    public static boolean knownLegacy(String id) { return LEGACY_OFFERS.stream().anyMatch(o -> o.id().equals(id)); }
    public static boolean knownCatalog(String id) { return OFFERS.stream().anyMatch(o -> o.id().equals(id)); }
    public static boolean knownGroup(String group) { return OFFERS.stream().anyMatch(o -> o.group().equals(group)); }
    public static boolean knownPurchasable(String id) { return purchasable(id); }

    /** Exact trusted descriptor for a known production offer; unknown preview rows are inert. */
    public static boolean trustedPreview(String id,String item,String group,int price,int max,int units,String slot,List<String> requires,boolean buy) {
        for (StarterShop.Offer o:OFFERS) if (o.id().equals(id)) {
            String expected=o.armorSlot()>=36 ? "armor:"+o.armorSlot() : equipSlot(id);
            return o.item().equals(item)&&o.group().equals(group)&&o.price()==price&&o.max()==max&&o.units()==units
                &&expected.equals(slot)&&orderedDependencies(o.requires(),requires)&&buy==purchasable(id);
        }
        return !buy;
    }

    private static boolean orderedDependencies(List<String> known,List<String> live) {
        if(known.isEmpty())return live.isEmpty();
        if(live.isEmpty())return false;
        int previous=-1;
        for(String id:live){int index=known.indexOf(id);if(index<=previous)return false;previous=index;}
        return true;
    }

    private static String equipSlot(String id) {
        if (id.equals("field-r") || id.equals("field-s")) return "primary";
        if (id.equals("side")) return "secondary";
        if (id.equals("pack")) return "backpack";
        return "";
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

    static void describe(JsonObject response, boolean claimed, JsonObject stock) {
        response.addProperty("budget", claimed ? 0 : 1200);
        try {
            if (WarehouseIntegrity.availabilityHidden(response)) {
                response.add("ownedOffers", new JsonArray());
                response.add("catalogHeader", CatalogBrowse.unavailableHeader());
            } else CatalogBrowse.owned(response, stock);
        } catch (RuntimeException unavailable) {
            WarehouseIntegrity.hideAvailability(response);
        }
    }

    /** Serialize only one bounded authorized offer, never the entire catalog. */
    static JsonObject wireOffer(StarterShop.Offer offer, String label, boolean buy) {
        ItemStack stack = make(offer, offer.units());
        if (stack.m_41619_() || stack.m_41613_() != offer.units()) throw new IllegalStateException();
        String encoded = KitUtil.entry(-1, stack).nbt;
        if (encoded.length() > 8000 || offer.requires().size() > 8) throw new IllegalStateException();
        JsonObject row = new JsonObject();
        row.addProperty("id", offer.id()); row.addProperty("item", offer.item()); row.addProperty("n", label);
        row.addProperty("p", offer.price()); row.addProperty("cap", offer.max()); row.addProperty("group", offer.group());
        row.addProperty("units", offer.units()); row.addProperty("buy", buy && knownPurchasable(offer.id())); row.addProperty("stack", encoded);
        if (offer.armorSlot() >= 0) row.addProperty("armorSlot", offer.armorSlot());
        String slot = equipSlot(offer.id()); if (!slot.isEmpty()) row.addProperty("equipSlot", slot);
        JsonArray requires = new JsonArray(); offer.requires().forEach(requires::add); row.add("requires", requires);
        return row;
    }

    static StarterShop.Result validate(JsonObject jsonObject, boolean bl, Map<String,StarterShop.Offer> current) {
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
                    : validateBasket(jsonObject1, current);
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
            if (offer == null || !knownPurchasable(offer.id())) {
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
