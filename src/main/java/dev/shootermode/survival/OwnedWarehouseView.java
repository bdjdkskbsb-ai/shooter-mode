package dev.shootermode.survival;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import dev.shootermode.survival.pack.FieldGrid;
import net.minecraftforge.registries.ForgeRegistries;

/** Wire-only trusted presentation. No raw owner NBT, guessed footprints or client packing. */
public record OwnedWarehouseView(String reason, boolean hidden, boolean purchaseWhileLocked, Map<String, Row> rows,
                                 Map<String, WarehouseGrid.Pos> positions, Set<String> moveRows) {
    private static final Set<String> REASONS = Set.of("OK", "UNAVAILABLE", "STOCK", "DESCRIPTOR", "GRID", "STORED", "LIMIT", "AVAILABILITY");
    public record Row(String item, String category, int count, int units, int price, int max, int width, int height,
                      int anchor, boolean available) {}

    public static OwnedWarehouseView invalid() {
        return new OwnedWarehouseView("PACKET", true, false, Map.of(), Map.of(), Set.of());
    }

    private static int integer(JsonObject o, String key, int min, int max) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException();
        String s = e.getAsString();
        if (s.length() > 9 || !s.matches("0|[1-9][0-9]*")) throw new IllegalArgumentException();
        int n = Integer.parseInt(s);
        if (n < min || n > max) throw new IllegalArgumentException();
        return n;
    }

    private static String string(JsonObject o, String key, int max) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
        String s = e.getAsString();
        if (s.length() > max || s.isBlank()) throw new IllegalArgumentException();
        return s;
    }

    private static boolean bool(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException();
        return e.getAsBoolean();
    }

    public static OwnedWarehouseView read(JsonObject response, Map<String, ItemStack> stored) {
        try {
            JsonObject view = response.getAsJsonObject("warehouseView");
            String reason = string(view, "reason", 16);
            boolean hidden = bool(view, "hidden");
            boolean locked = bool(response, "stockLocked");
            boolean purchaseWhileLocked = bool(view, "purchaseWhileLocked");
            var array = view.getAsJsonArray("rows");
            var moveWire = view.getAsJsonArray("moveRows");
            var grid = response.getAsJsonObject("stockGrid");
            var stock = response.getAsJsonObject("stock");
            var storedWire = response.getAsJsonObject("stored");
            if (view.size() != 5 || !REASONS.contains(reason) || hidden != (!reason.equals("OK") && !reason.equals("UNAVAILABLE"))
                || (purchaseWhileLocked && !reason.equals("UNAVAILABLE"))
                || moveWire.size()>54 || !purchaseWhileLocked && moveWire.size()!=0
                || locked != !reason.equals("OK") || array.size() > 18 || stock.size() != array.size() || grid.size() > 54
                || stored.size() > 54 || !storedWire.keySet().equals(stored.keySet()) || hidden && (array.size() != 0 || grid.size() != 0 || !stored.isEmpty())) return invalid();
            Map<String, StarterShop.Offer> catalog = new LinkedHashMap<>();
            for (StarterShop.Offer offer : StarterShop.catalogOffers()) catalog.put(offer.id(), offer);
            Map<String, Row> rows = new LinkedHashMap<>();
            Map<String, WarehouseGrid.Pos> positions = new LinkedHashMap<>();
            boolean unavailable = false;
            for (JsonElement element : array) {
                JsonObject row = element.getAsJsonObject();
                String id = string(row, "id", 16);
                StarterShop.Offer offer = catalog.get(id);
                if (offer == null || row.size() != 13 || rows.containsKey(id)) return invalid();
                int n = integer(row,"n",1,offer.max());
                if (integer(row,"version",1,1) != StarterShop.descriptorVersion(id) || integer(row,"price",1,10000000) != offer.price()
                    || integer(row,"max",1,999) != offer.max()) return invalid();
                int units = integer(row,"units",1,999);
                int w = integer(row,"w",1,9), h = integer(row,"h",1,9);
                int anchor = integer(row,"anchor",0,108), display = integer(row,"display",1,108);
                String item = string(row,"item",120), category = string(row,"category",32);
                boolean available = bool(row,"available");
                WarehouseGrid.Size size = WarehouseGrid.catalogSize(id);
                if (n != integer(stock,id,1,offer.max()) || display != integer(grid,id,1,108)
                    || ((purchaseWhileLocked || !StarterShop.knownLegacy(id)) && anchor == 0) || (anchor != 0 && anchor != display) || units != offer.units() || w != size.w() || h != size.h()
                    || !item.equals(offer.item()) || !category.equals(offer.group())) return invalid();
                rows.put(id,new Row(item,category,n,units,offer.price(),offer.max(),w,h,anchor,available));
                positions.put(id,WarehouseGrid.Pos.decode(display));
                unavailable |= !available;
            }
            for (String id : stored.keySet()) {
                if (!id.matches("@[1-9][1-9]_(?:[0-4][0-9]|5[0-3])") || rows.containsKey(id)) return invalid();
                positions.put(id,WarehouseGrid.Pos.decode(integer(grid,id,1,108)));
            }
            Set<String> keys = new LinkedHashSet<>(rows.keySet());
            keys.addAll(stored.keySet());
            if (!stock.keySet().equals(rows.keySet()) || !grid.keySet().equals(keys) || !WarehouseGrid.valid(positions)
                || unavailable != reason.equals("UNAVAILABLE")) return invalid();
            if(moveWire.size()>0) {
                JsonObject header=response.getAsJsonObject("catalogHeader");
                if(header.size()!=3 || !"OK".equals(string(header,"status",16))
                    || !CatalogBrowse.revision(string(header,"revision",64)))return invalid();
                integer(header,"total",0,CatalogBrowse.DATASET_MAX);
            }
            Set<String> moveRows=new LinkedHashSet<>();
            for(JsonElement e:moveWire) {
                if(!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString())return invalid();
                String id=e.getAsString();
                if(id.length()>16 || !positions.containsKey(id) || !moveRows.add(id))return invalid();
                Row row=rows.get(id);
                if(row!=null) {
                    if(!row.available() || row.anchor()==0 || !WarehouseIntegrity.ordinaryMoveCatalog(id))return invalid();
                } else {
                    ItemStack stack=stored.get(id);
                    if(stack==null || stack.m_41619_())return invalid();
                    var item=ForgeRegistries.ITEMS.getKey(stack.m_41720_());
                    if(item==null || !WarehouseIntegrity.ordinaryMoveStored(item.toString())
                        || stack.m_41613_()<1 || stack.m_41613_()>Math.min(stack.m_41741_(),127)
                        || id.charAt(1)-'0'!=FieldGrid.width(stack,false) || id.charAt(2)-'0'!=FieldGrid.height(stack,false))return invalid();
                }
            }
            return new OwnedWarehouseView(reason,hidden,purchaseWhileLocked,java.util.Collections.unmodifiableMap(rows),
                java.util.Collections.unmodifiableMap(positions),Set.copyOf(moveRows));
        } catch (RuntimeException invalid) {
            return invalid();
        }
    }

    public String warning() {
        return switch (reason) {
            case "OK" -> "";
            case "UNAVAILABLE" -> "Есть недоступные позиции · склад сохранён";
            case "STOCK" -> "Неизвестные/повреждённые записи склада";
            case "DESCRIPTOR" -> "Повреждены описания позиций";
            case "GRID" -> "Повреждены координаты склада";
            case "STORED" -> "Недоступны данные личных вещей";
            case "LIMIT" -> "Превышен лимит позиций склада";
            case "AVAILABILITY" -> "Не удалось проверить доступность";
            default -> "Некорректный ответ склада";
        };
    }
}
