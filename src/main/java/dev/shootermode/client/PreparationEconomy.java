package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import dev.shootermode.survival.SelectiveWarehouseSale;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Client presentation only. The quote, identity, quantity and settlement are checked by the server. */
final class PreparationEconomy {
    static final int CAP = 99999;
    static final int SALE_ROWS = 6;
    private static final Set<String> SOURCES = Set.of("slot", "stored", "catalog", "pack");
    boolean enabled;
    String problem = "Обмен недоступен";
    int cashTotal;
    // Older servers omit this optional quote field.
    int cashWithdrawCapacity = -1;
    List<Source> sources = List.of();
    int selected = -1;
    int offset;
    int amount = 1;
    String cashOp = "deposit";
    Confirmation confirmation;

    void read(JsonObject packet) { read(packet,Map.of()); }

    void read(JsonObject packet,Map<String,SelectiveWarehouseSale.Row> selective) {
        clearConfirmation();
        enabled = packet.has("economyEnabled") && packet.get("economyEnabled").isJsonPrimitive()
            && packet.getAsJsonPrimitive("economyEnabled").isBoolean() && packet.get("economyEnabled").getAsBoolean();
        problem = SurvivalShopScreen.value(packet, "economyProblem", "Обмен недоступен", 300);
        cashTotal = SurvivalShopScreen.number(packet,"cashTotal",0,0,CAP);
        cashWithdrawCapacity = SurvivalShopScreen.number(packet,"cashWithdrawCapacity",-1,0,CAP);
        Source prior = current();
        JsonElement wire = packet.get("saleSources");
        ArrayList<Source> values = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        if (wire != null && wire.isJsonArray() && wire.getAsJsonArray().size() <= 256) {
            for (JsonElement element : wire.getAsJsonArray()) {
                if (!element.isJsonObject()) continue;
                JsonObject row = element.getAsJsonObject();
                String source = SurvivalShopScreen.value(row,"source","",24);
                String key = SurvivalShopScreen.value(row,"key","",120);
                String item = SurvivalShopScreen.value(row,"item","",160);
                int n = SurvivalShopScreen.number(row,"n",0,1,CAP);
                int unit = SurvivalShopScreen.number(row,"unit",0,1,CAP);
                if (!SOURCES.contains(source) || key.isBlank() || n <= 0 || unit <= 0 || !seen.add(source+"\u0000"+key)) continue;
                ItemStack icon = BoardPanel.EMPTY;
                try {
                    var id = ResourceLocation.m_135820_(item);
                    if (id != null && ForgeRegistries.ITEMS.containsKey(id)) {
                        var registered = ForgeRegistries.ITEMS.getValue(id);
                        if (registered != null) icon = new ItemStack(registered);
                    }
                } catch (RuntimeException ignored) {
                    // Unknown optional item: text only; no fabricated stack or arbitrary NBT decoding.
                }
                String label = SurvivalShopScreen.value(row,"label","",120);
                if (label.isBlank()) label = icon.m_41619_() ? item : icon.m_41786_().getString();
                if (label.isBlank()) label = "Предмет";
                values.add(new Source(source,key,n,unit,label,icon,0));
            }
        }
        // The separate, all-or-nothing validated list is not accepted through saleSources.
        for (var row:selective.values()) {
            var id=ResourceLocation.m_135820_(row.item());
            if(id==null || !ForgeRegistries.ITEMS.containsKey(id))continue;
            var registered=ForgeRegistries.ITEMS.getValue(id);
            if(registered==null)continue;
            ItemStack icon=new ItemStack(registered);
            if(icon.m_41619_())continue;
            values.add(new Source(row.source().equals("catalog")?"lockedCatalog":"lockedStored",row.key(),row.count(),row.unit(),
                icon.m_41786_().getString(),icon,row.anchor()));
        }
        sources = List.copyOf(values);
        selected = -1;
        if (prior != null) {
            for (int i=0;i<sources.size();i++) {
                if (sources.get(i).source().equals(prior.source()) && sources.get(i).key().equals(prior.key())) {
                    selected=i;
                    break;
                }
            }
        }
        if (selected < 0 && !sources.isEmpty()) selected = 0;
        clamp();
        amount = 1;
    }

    Source current() {
        return selected >= 0 && selected < sources.size() ? sources.get(selected) : null;
    }

    void select(int row) {
        if (row >= 0 && row < sources.size()) {
            selected = row;
            amount = 1;
            clearConfirmation();
        }
    }

    void scroll(int delta) {
        offset = Math.max(0,Math.min(Math.max(0,sources.size()-SALE_ROWS),offset+delta));
        clearConfirmation();
    }

    void focus(int delta) {
        if (sources.isEmpty()) return;
        select(Math.max(0,Math.min(sources.size()-1,selected+delta)));
        clamp();
    }

    void clamp() {
        offset=Math.max(0,Math.min(Math.max(0,sources.size()-SALE_ROWS),offset));
        if (selected >= 0) {
            if (selected < offset) offset=selected;
            if (selected >= offset+SALE_ROWS) offset=selected-SALE_ROWS+1;
        }
    }

    int availableSale(int balance) {
        Source sale=current();
        return sale == null ? 0 : Math.min(sale.n(),Math.max(0,CAP-balance)/sale.unit());
    }

    void saleAmount(int n,int balance) {
        amount=Math.max(1,Math.min(Math.max(1,availableSale(balance)),n));
        clearConfirmation();
    }

    void clearConfirmation() {
        confirmation=null;
    }

    boolean hasSelective() {return sources.stream().anyMatch(Source::selective);}

    record Source(String source,String key,int n,int unit,String label,ItemStack icon,int anchor) {
        boolean selective() {return source.equals("lockedCatalog") || source.equals("lockedStored");}
        String saleSource() {return source.equals("lockedCatalog")?"catalog":source.equals("lockedStored")?"stored":source; }
        String location() {
            return switch (source) {
                case "slot" -> "Инвентарь";
                case "stored" -> "Склад";
                case "catalog" -> "Заказ · комплект";
                case "pack" -> "Рюкзак";
                case "lockedCatalog" -> "Заказ · разрешено";
                case "lockedStored" -> "Склад · разрешено";
                default -> "";
            };
        }
        String denomination() { return source.equals("catalog") || source.equals("lockedCatalog") ? "компл." : "шт."; }
    }

    record Confirmation(String quote,String op,String source,String key,int n,int unit,String revision,int anchor) {
        long total() { return (long)n*unit; }
    }
}
