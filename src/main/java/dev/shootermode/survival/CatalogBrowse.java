package dev.shootermode.survival;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import dev.shootermode.net.Net;

/** Read-only catalog browse. No persistence, inventory normalization, quote issuance or settlement. */
public final class CatalogBrowse {
    public static final int PAGE_SIZE=40, DATASET_MAX=1024, CART_MAX=16, PRESET_MAX=5, MAX_SEQUENCE=999_999_999;
    private static final String CHANNEL="survivalCatalogResult";
    private record Epoch(String quote,int sequence,long lastAcceptedAt) {}
    private static final Map<ServerPlayer,Epoch> requests=Collections.synchronizedMap(new WeakHashMap<>());
    private static final List<List<String>> PRESETS=List.of(
        List.of("pda","radio","pack","bread"),
        List.of("field-r","ammo-r","pro-torso","ration"),
        List.of("field-s","ammo-s","pack","radio","med"),
        List.of("med","pack","radio","bread"));
    private CatalogBrowse() {}
    public static List<String> presetIds(int preset){return PRESETS.get(preset);}

    public static int category(String id,String group) {
        if ("med".equals(id)&&"supplies".equals(group)) return 5;
        return switch(group){case "protection"->2;case "supplies","provisions"->3;case "devices"->4;case "medicine"->5;case "energy"->6;default->1;};
    }
    public static String normalize(String text) {
        if(text==null||text.length()>64) throw new IllegalArgumentException();
        String s=Normalizer.normalize(text,Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
        if(s.length()>64||s.getBytes(StandardCharsets.UTF_8).length>256||s.codePoints().anyMatch(Character::isISOControl))throw new IllegalArgumentException();
        return s;
    }
    static String aliases(String id){return switch(id){
        case "bread"->"хлеб bread";case "apple"->"яблоко apple";case "carrot"->"морковь carrot";
        case "baked-potato"->"печёный картофель baked potato";case "ration"->"стейк говядина cooked beef";
        case "cooked-chicken"->"жареная курица cooked chicken";case "cooked-pork"->"жареная свинина cooked pork";
        case "cooked-cod"->"жареная треска cooked cod";
        case "cooked-salmon"->"жареный лосось cooked salmon";case "cooked-mutton"->"жареная баранина cooked mutton";
        case "beetroot"->"свёкла свекла beetroot";case "dried-kelp"->"сушёная ламинария сушеная ламинария dried kelp";
        case "cookie"->"печенье cookie";case "pumpkin-pie"->"тыквенный пирог pumpkin pie";case "pda"->"кпк pda";case "radio"->"рация radio";case "pack"->"рюкзак backpack";
        default->"";
    };}
    public static boolean id(String s){return s!=null&&s.matches("[a-z0-9][a-z0-9_-]{0,15}");}
    public static boolean revision(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    public static boolean quote(String s){return s!=null&&s.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");}

    // previewOnly is an inert metadata row seam for isolated neutral QA fixtures.
    // The production snapshot below never emits one, and settlement rejects unknown ids.
    record Row(StarterShop.Offer offer,String label,String search,boolean purchasable,boolean previewOnly) {
        String id(){return offer.id();}
    }
    record Snapshot(Map<String,StarterShop.Offer> available,List<Row> rows,String revision) {
        int total(){return (int)rows.stream().filter(r->r.purchasable()||r.previewOnly()).count();}
    }
    record Page(int filtered,int pages,List<Row> rows) {}
    static Page page(List<Row> rows,String query,int category,int page){
        if(rows.size()>DATASET_MAX||category<0||category>6||page<0||page>=((DATASET_MAX+PAGE_SIZE-1)/PAGE_SIZE))throw new IllegalArgumentException();
        Set<String> ids=new HashSet<>();for(Row row:rows)if(!id(row.id())||!ids.add(row.id())||row.previewOnly()&&(row.purchasable()||StarterShop.knownCatalog(row.id()))
            ||!row.previewOnly()&&(!StarterShop.knownCatalog(row.id())||row.purchasable()!=StarterShop.knownPurchasable(row.id())))throw new IllegalArgumentException();
        List<Row> selected=rows.stream().sorted(Comparator.comparing(Row::id)).filter(r->r.purchasable()||r.previewOnly())
            .filter(r->category==0||category(r.id(),r.offer().group())==category)
            .filter(r->query.isEmpty()||r.search().contains(query)).toList();
        int pages=(selected.size()+PAGE_SIZE-1)/PAGE_SIZE;
        if(page>=Math.max(1,pages))throw new IllegalArgumentException();
        int start=page*PAGE_SIZE;
        return new Page(selected.size(),pages,List.copyOf(selected.subList(start,Math.min(start+PAGE_SIZE,selected.size()))));
    }
    private static void digest(MessageDigest d,String s){byte[] b=s.getBytes(StandardCharsets.UTF_8);d.update(new byte[]{(byte)(b.length>>>24),(byte)(b.length>>>16),(byte)(b.length>>>8),(byte)b.length});d.update(b);}
    static Snapshot snapshot(){
        Map<String,StarterShop.Offer> live=StarterShop.available();
        if(live.size()>DATASET_MAX)throw new IllegalStateException("catalog limit");
        List<Row> rows=new ArrayList<>();
        try{
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            // Hash all trusted descriptors and their current known availability/metadata, not serialized icons.
            for(StarterShop.Offer trusted:StarterShop.catalogOffers().stream().sorted(Comparator.comparing(StarterShop.Offer::id)).toList()){
                StarterShop.Offer o=live.get(trusted.id());
                var size=WarehouseGrid.catalogSize(trusted.id());
                digest(d,trusted.id());digest(d,Integer.toString(StarterShop.descriptorVersion(trusted.id())));
                digest(d,Integer.toString(size.w()));digest(d,Integer.toString(size.h()));
                digest(d,Boolean.toString(o!=null));digest(d,Boolean.toString(StarterShop.purchasable(trusted.id())));
                StarterShop.Offer meta=o==null?trusted:o;
                for(String f:List.of(meta.item(),meta.group(),Integer.toString(meta.price()),Integer.toString(meta.max()),Integer.toString(meta.units()),Integer.toString(meta.armorSlot()),String.join(",",meta.requires())))digest(d,f);
                if(o!=null){
                    var stack=StarterShop.make(o,o.units());
                    if(stack.m_41619_()||stack.m_41613_()!=o.units())throw new IllegalStateException("catalog icon");
                    String label=stack.m_41786_().getString();if(label.length()>90)label=label.substring(0,89)+"…";
                    String search=Normalizer.normalize(o.id()+" "+o.item()+" "+label+" "+aliases(o.id()),Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
                    digest(d,label);digest(d,search);rows.add(new Row(o,label,search,StarterShop.purchasable(o.id()),false));
                }
            }
            if(rows.size()!=live.size())throw new IllegalStateException("untrusted catalog");
            return new Snapshot(Map.copyOf(live),List.copyOf(rows),HexFormat.of().formatHex(d.digest()));
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    static JsonObject header(Snapshot s){JsonObject o=new JsonObject();o.addProperty("status","OK");o.addProperty("revision",s.revision());o.addProperty("total",s.total());return o;}
    static JsonObject unavailableHeader(){JsonObject o=new JsonObject();o.addProperty("status","UNAVAILABLE");o.addProperty("revision","");o.addProperty("total",0);return o;}
    static JsonObject row(Row r){JsonObject wire=StarterShop.wireOffer(r.offer(),r.label(),r.purchasable());wire.addProperty("previewOnly",r.previewOnly());return wire;}
    static void owned(JsonObject response,JsonObject stock){
        Snapshot s=snapshot();JsonArray owned=new JsonArray();
        for(Row r:s.rows())if(!r.previewOnly()&&stock.has(r.id()))owned.add(row(r));
        response.add("ownedOffers",owned);response.add("catalogHeader",header(s));
    }
    private static String text(JsonObject o,String key,int max){JsonElement e=o.get(key);if(e==null||!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isString())throw new IllegalArgumentException();String s=e.getAsString();if(s.length()>max)throw new IllegalArgumentException();return s;}
    private static int number(JsonObject o,String key,int min,int max){JsonElement e=o.get(key);if(e==null||!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException();String s=e.getAsString();if(s.length()>10||!s.matches("0|[1-9][0-9]*"))throw new IllegalArgumentException();int n=Integer.parseInt(s);if(n<min||n>max)throw new IllegalArgumentException();return n;}
    private static void reply(ServerPlayer p,JsonObject result,String status){result.addProperty("status",status);String json=result.toString();if(json.length()>524288||json.getBytes(StandardCharsets.UTF_8).length>524288){result.remove("rows");result.remove("total");result.remove("filtered");result.remove("pages");result.remove("valid");result.remove("problem");result.addProperty("status","UNAVAILABLE");json=result.toString();}Net.toPlayer(p,CHANNEL,json);}
    public static void receive(ServerPlayer player,JsonObject request){
        if(player==null)return;
        JsonObject result=new JsonObject();
        try{
            String op=text(request,"op",8),q=text(request,"quote",36),rev=text(request,"revision",64);int seq=number(request,"request",1,MAX_SEQUENCE);
            Set<String> keys=new HashSet<>(Set.of("op","quote","revision","request"));
            if(op.equals("page"))keys.addAll(Set.of("query","category","page"));else if(op.equals("review"))keys.add("basket");else if(op.equals("preset"))keys.add("preset");else return;
            if(!request.keySet().equals(keys)||!quote(q)||!revision(rev))return;
            result.addProperty("op",op);result.addProperty("quote",q);result.addProperty("revision",rev);result.addProperty("request",seq);
            String query="";int category=0,page=0,preset=0;JsonObject basket=null;
            if(op.equals("page")){query=normalize(text(request,"query",64));category=number(request,"category",0,6);page=number(request,"page",0,(DATASET_MAX-1)/PAGE_SIZE);result.addProperty("query",query);result.addProperty("category",category);result.addProperty("page",page);}
            else if(op.equals("preset")){preset=number(request,"preset",0,PRESETS.size()-1);result.addProperty("preset",preset);}
            else {basket=request.getAsJsonObject("basket");if(basket.size()>CART_MAX)return;for(String key:basket.keySet())if(!id(key)||StarterShop.quantity(basket.get(key))<1)return;result.add("basket",basket.deepCopy());if(basket.size()==0){reply(player,result,"BAD_REQUEST");return;}}
            CompoundTag root=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(!SupplyAccount.catalogCurrent(player,root,request)){reply(player,result,"DENIED");return;}
            long now=System.nanoTime();Epoch prior=requests.get(player);
            if(prior!=null&&prior.quote().equals(q)){
                if(seq<=prior.sequence()){reply(player,result,"ORDER");return;}
                if(now-prior.lastAcceptedAt()<25_000_000L){requests.put(player,new Epoch(q,seq,prior.lastAcceptedAt()));reply(player,result,"BUSY");return;}
            }
            // A new epoch is possible only after validation against the actual current server quote.
            requests.put(player,new Epoch(q,seq,now));
            Snapshot s=snapshot();if(!s.revision().equals(rev)){reply(player,result,"STALE");return;}
            JsonArray rows=new JsonArray();
            if(op.equals("page")){
                Page p=page(s.rows(),query,category,page);for(Row r:p.rows())rows.add(row(r));result.addProperty("total",s.total());result.addProperty("filtered",p.filtered());result.addProperty("pages",p.pages());
            }else if(op.equals("preset")){
                for(String id:PRESETS.get(preset))for(Row r:s.rows())if(r.purchasable()&&r.id().equals(id)&&StarterShop.knownPurchasable(id))rows.add(row(r));
            }else{
                for(Row r:s.rows())if(r.purchasable()&&!r.previewOnly()&&StarterShop.knownPurchasable(r.id())&&basket.has(r.id()))rows.add(row(r));
                StarterShop.Result validation=StarterShop.validateBasket(basket,s.available());
                SupplyAccount.PurchasePlan feasibility=SupplyAccount.preflight(root,validation,s.available());
                result.addProperty("valid",feasibility.problem()==null&&!basket.keySet().isEmpty());
                result.addProperty("problem",feasibility.problem()==null?"":feasibility.problem());
            }
            result.add("rows",rows);reply(player,result,"OK");
        }catch(RuntimeException invalid){if(result.has("request"))reply(player,result,"UNAVAILABLE");}
    }
}
