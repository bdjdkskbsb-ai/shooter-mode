package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import dev.shootermode.survival.pack.FieldGrid;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Dedicated ordinary-food sale under the exact committed partial-availability lock.
 * No general warehouse seal, no new price, no raw data transmitted or inferred. */
public final class SelectiveWarehouseSale {
    private SelectiveWarehouseSale() {}
    public record Row(String source, String key, String item, int count, int unit, int anchor) {}

    private static StarterShop.Offer ordinaryOffer(String item) {
        for (StarterShop.Offer offer : StarterShop.catalogOffers())
            if (WarehouseIntegrity.ordinaryMoveCatalog(offer.id()) && offer.item().equals(item)) return offer;
        return null;
    }

    private static int expectedUnit(StarterShop.Offer offer, boolean catalog) {
        if (offer == null || !WarehouseIntegrity.ordinaryMoveCatalog(offer.id()) || offer.units() != 1) return 0;
        int unit = offer.price() / offer.units() / 4;
        return catalog ? unit * offer.units() : unit;
    }

    private static String identity(ItemStack stack) {
        if (stack == null || stack.m_41619_()) return "";
        var item = ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        return item == null ? "" : item.toString();
    }

    private static boolean canonicalDisplay(ItemStack stack, StarterShop.Offer offer) {
        if (expectedUnit(offer,false)<1 || !offer.item().equals(identity(stack))) return false;
        ItemStack single=FieldGrid.copyTurn(stack.m_255036_(1),false);
        ItemStack canonical=KitUtil.make(offer.item(),1);
        return !canonical.m_41619_() && ItemStack.m_150942_(single,canonical)
            && PersonalStock.write(single).equals(PersonalStock.write(canonical));
    }

    static boolean canonicalBalance(CompoundTag root) {
        return root.m_128425_(SupplyAccount.CREDIT,3) && root.m_128451_(SupplyAccount.CREDIT)>=0
            && root.m_128451_(SupplyAccount.CREDIT)<=99999;
    }

    /** Fresh exact authorization from actual owner state and live provider, never from icons. */
    static Map<String,Row> rows(CompoundTag root, Map<String,StarterShop.Offer> live) {
        if (!canonicalBalance(root) || WarehouseIntegrity.selectiveLockedRows(root,live.keySet()).isEmpty()) return Map.of();
        Set<String> movable=WarehouseIntegrity.selectiveMoveRows(root,live.keySet());
        var counts=WarehouseIntegrity.read(root);
        var positions=WarehouseIntegrity.placements(root,counts);
        Map<String,ItemStack> stored=PersonalStock.saleItems(root);
        Map<String,Row> result=new TreeMap<>();
        for (String key:movable) {
            var pos=positions.get(key);
            if (pos==null || root.m_128469_(StartupWarehouse.GRID).m_128451_(key)!=pos.encode()) throw new IllegalArgumentException("anchor");
            if (counts.containsKey(key)) {
                StarterShop.Offer offer=live.get(key);
                if (offer==null || !WarehouseIntegrity.ordinaryMoveCatalog(key) || !offer.equals(ordinaryOffer(offer.item()))) continue;
                int unit=expectedUnit(offer,true);
                if (unit>0 && PrepSale.selectiveCatalogBid(offer)==unit)
                    result.put(key,new Row("catalog",key,offer.item(),counts.get(key),unit,pos.encode()));
            } else {
                ItemStack stack=stored.get(key);
                StarterShop.Offer offer=ordinaryOffer(identity(stack));
                // No existing offer means no sale (also paper/hoe); exact canonical stored bid only.
                if (offer==null || !offer.equals(live.get(offer.id())) || !canonicalDisplay(stack,offer)) continue;
                int unit=expectedUnit(offer,false);
                if (unit>0 && PrepSale.selectiveStoredBid(stack,offer)==unit)
                    result.put(key,new Row("stored",key,offer.item(),stack.m_41613_(),unit,pos.encode()));
            }
        }
        if (result.size()>54) throw new IllegalArgumentException("sale limit");
        return Collections.unmodifiableMap(new LinkedHashMap<>(result));
    }

    static JsonArray wire(Map<String,Row> rows) {
        JsonArray out=new JsonArray();
        for (Row row:rows.values()) {
            JsonObject o=new JsonObject();o.addProperty("source",row.source());o.addProperty("key",row.key());
            o.addProperty("item",row.item());o.addProperty("n",row.count());o.addProperty("unit",row.unit());o.addProperty("anchor",row.anchor());out.add(o);
        }
        return out;
    }

    private static String text(JsonObject o,String key,int max) {
        JsonElement e=o.get(key);
        if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString())throw new IllegalArgumentException();
        String s=e.getAsString();if(s.isEmpty() || s.length()>max)throw new IllegalArgumentException();return s;
    }
    private static int number(JsonObject o,String key,int max) {
        JsonElement e=o.get(key);
        if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException();
        String s=e.getAsString();if(!s.matches("[1-9][0-9]{0,2}"))throw new IllegalArgumentException();
        int n=Integer.parseInt(s);if(n>max)throw new IllegalArgumentException();return n;
    }
    private static boolean flag(JsonObject o,String key) {
        JsonElement e=o.get(key);
        if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException();
        return e.getAsBoolean();
    }

    /** Client-only projection check. A malformed dedicated list revokes the whole list,
     * not the independently validated D2 or ordinary economy/transfer views. */
    public static Map<String,Row> read(JsonObject response, OwnedWarehouseView view, Map<String,ItemStack> stored) {
        try {
            var array=response.getAsJsonArray("selectiveSaleSources");
            if(array.size()==0)return Map.of();
            if(array.size()>54 || !"UNAVAILABLE".equals(view.reason()) || view.hidden() || !view.purchaseWhileLocked()
                || !flag(response,"stockLocked") || !flag(response,"economyEnabled") || !flag(response,"devicePrepEnabled")
                || !CatalogBrowse.quote(text(response,"quote",36)))throw new IllegalArgumentException();
            JsonObject header=response.getAsJsonObject("catalogHeader");
            if(!"OK".equals(text(header,"status",16)) || !CatalogBrowse.revision(text(header,"revision",64)))throw new IllegalArgumentException();
            Map<String,Row> rows=new LinkedHashMap<>();String previous="";
            for(JsonElement value:array) {
                JsonObject o=value.getAsJsonObject();
                if(!o.keySet().equals(Set.of("source","key","item","n","unit","anchor")))throw new IllegalArgumentException();
                String source=text(o,"source",8),key=text(o,"key",16),item=text(o,"item",120);
                int count=number(o,"n",127),unit=number(o,"unit",999),anchor=number(o,"anchor",108);
                if(key.compareTo(previous)<=0 || !view.moveRows().contains(key) || !view.positions().containsKey(key)
                    || view.positions().get(key).encode()!=anchor)throw new IllegalArgumentException();
                previous=key;
                StarterShop.Offer offer=ordinaryOffer(item);
                if(source.equals("catalog")) {
                    var owned=view.rows().get(key);
                    if(offer==null || !offer.id().equals(key) || owned==null || !owned.available() || owned.anchor()!=anchor
                        || owned.count()!=count || !owned.item().equals(item) || owned.price()!=offer.price()
                        || owned.units()!=offer.units() || expectedUnit(offer,true)!=unit)throw new IllegalArgumentException();
                } else if(source.equals("stored")) {
                    ItemStack stack=stored.get(key);
                    if(view.rows().containsKey(key) || stack==null || !canonicalDisplay(stack,offer) || !identity(stack).equals(item)
                        || stack.m_41613_()!=count || expectedUnit(offer,false)!=unit)throw new IllegalArgumentException();
                } else throw new IllegalArgumentException();
                rows.put(key,new Row(source,key,item,count,unit,anchor));
            }
            return Collections.unmodifiableMap(rows);
        } catch(RuntimeException invalid) {return Map.of();}
    }

    private static void restoreKey(CompoundTag target,CompoundTag original,String key) {
        var old=original.m_128423_(key);
        if(old==null)target.m_128473_(key);else target.m_128365_(key,old.m_6426_());
    }

    /** Build the sole allowed delta on a detached root. Verify expected raw compounds
     * independently of the stored-stack helper and verify the entire locked partition. */
    static CompoundTag plan(CompoundTag before, Row row, int n, Map<String,StarterShop.Offer> live) {
        if(!canonicalBalance(before) || n<1 || n>row.count())return null;
        Map<String,Row> initial=rows(before,live);
        Set<String> missing=WarehouseIntegrity.selectiveLockedRows(before,live.keySet());
        if(missing.isEmpty() || !row.equals(initial.get(row.key())) || missing.contains(row.key()))return null;
        int balance=before.m_128451_(SupplyAccount.CREDIT);
        long credit=(long)row.unit()*n;
        if(credit<1 || credit>99999L-balance)return null;
        int remain=row.count()-n;boolean exhausted=remain==0;
        String key=row.key();
        CompoundTag next=before.m_6426_(),expected=before.m_6426_();
        if(row.source().equals("catalog")) {
            for(CompoundTag root:java.util.List.of(next,expected)) {
                CompoundTag stock=root.m_128469_(WarehouseIntegrity.STOCK);
                if(exhausted) {stock.m_128473_(key);root.m_128469_(WarehouseIntegrity.DESCRIPTORS).m_128473_(key);}
                else stock.m_128405_(key,remain);
            }
        } else if(row.source().equals("stored")) {
            ItemStack old=PersonalStock.saleItems(before).get(key);
            if(old==null || old.m_41613_()!=row.count() || !identity(old).equals(row.item()))return null;
            String raw=Integer.toString(Integer.parseInt(key.substring(4)));
            CompoundTag expectedStored=expected.m_128469_(PersonalStock.KEY);
            if(!expectedStored.m_128425_(raw,10) || !expectedStored.m_128469_(raw).equals(PersonalStock.write(old)))return null;
            if(exhausted)expectedStored.m_128473_(raw);
            else expectedStored.m_128365_(raw,PersonalStock.write(old.m_255036_(remain)));
            if(!PersonalStock.removeSale(next,key,old,n))return null;
        } else return null;
        for(CompoundTag root:java.util.List.of(next,expected)) {
            if(exhausted)root.m_128469_(StartupWarehouse.GRID).m_128473_(key);
            root.m_128405_(SupplyAccount.CREDIT,balance+(int)credit);
        }
        Map<String,WarehouseGrid.Pos> positions=new LinkedHashMap<>(WarehouseIntegrity.placements(before,WarehouseIntegrity.read(before)));
        if(exhausted)positions.remove(key);
        Map<String,Row> expectedRows=new LinkedHashMap<>(initial);
        if(exhausted)expectedRows.remove(key);
        else expectedRows.put(key,new Row(row.source(),key,row.item(),remain,row.unit(),row.anchor()));
        Set<String> expectedMove=new java.util.LinkedHashSet<>(WarehouseIntegrity.selectiveMoveRows(before,live.keySet()));
        if(exhausted)expectedMove.remove(key);
        // Reverse only the exact allowed raw keys on a separate copy; the whole
        // original must then match, including unrelated top-level owner data.
        CompoundTag restored=next.m_6426_();
        if(row.source().equals("catalog")) {
            restoreKey(restored.m_128469_(WarehouseIntegrity.STOCK),before.m_128469_(WarehouseIntegrity.STOCK),key);
            if(exhausted)restoreKey(restored.m_128469_(WarehouseIntegrity.DESCRIPTORS),before.m_128469_(WarehouseIntegrity.DESCRIPTORS),key);
        } else {
            String raw=Integer.toString(Integer.parseInt(key.substring(4)));
            restoreKey(restored.m_128469_(PersonalStock.KEY),before.m_128469_(PersonalStock.KEY),raw);
        }
        if(exhausted)restoreKey(restored.m_128469_(StartupWarehouse.GRID),before.m_128469_(StartupWarehouse.GRID),key);
        restoreKey(restored,before,SupplyAccount.CREDIT);
        if(!restored.equals(before) || !next.equals(expected) || !WarehouseIntegrity.selectiveLockedRows(next,live.keySet()).equals(missing)
            || !WarehouseIntegrity.placements(next,WarehouseIntegrity.read(next)).equals(positions)
            || !WarehouseIntegrity.selectiveMoveRows(next,live.keySet()).equals(expectedMove)
            || !rows(next,live).equals(expectedRows))return null;
        return next;
    }
}
