package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.FieldGrid;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import com.google.gson.JsonObject;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Read-only descriptor mirrors, never the live recovery inventory or a vanilla click target. */
public final class RecoveryMenu extends AbstractContainerMenu {
    public static final int PAGE_SIZE = 27;
    private static final int INV_SIZE = 36;
    private static final int PAGE = PAGE_SIZE, TOTAL = PAGE+2, STATUS=TOTAL+2, PERSONAL=STATUS+1, TICKET=PERSONAL+INV_SIZE;
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "shootermode");
    public static final RegistryObject<MenuType<RecoveryMenu>> TYPE = MENUS.register("recovery_loot",
        () -> IForgeMenuType.create((id, inventory, buf) -> new RecoveryMenu(id, inventory, buf.m_130259_(), null)));
    private static final SecureRandom TICKETS = new SecureRandom();
    private final Inventory inventory;
    private final UUID bagId;
    private final Entity entity;
    private final SimpleContainer mirror = new SimpleContainer(PAGE_SIZE);
    private final SimpleContainer personal = new SimpleContainer(INV_SIZE);
    private final ContainerData data = new SimpleContainerData(TICKET+4);
    private final ItemStack[] personalSeen = new ItemStack[INV_SIZE];
    private final int[] personalCounts = new int[INV_SIZE];
    private final boolean[] personalTurns = new boolean[INV_SIZE];
    private final String[][] metadata = new String[PAGE_SIZE][];
    private final Tag[] identities = new Tag[PAGE_SIZE];
    private final Tag[] exactRows = new Tag[PAGE_SIZE];
    private ListTag source;
    private int size = -1, page;
    private long token, sentTicket;
    private boolean closed;

    public static void register(IEventBus bus) { MENUS.register(bus); }

    static boolean open(ServerPlayer player, Entity bag) {
        if (!RecoveryLoot.canOpen(player, bag)) return false;
        ListTag contents = RecoveryLoot.contents(bag);
        if (contents == null || contents.isEmpty()) return false;
        NetworkHooks.openScreen(player,
            new SimpleMenuProvider((id, inventory, owner) -> new RecoveryMenu(id, inventory, bag.m_20148_(), bag),
                RestingRecoveryBody.isBody(bag) ? Component.m_237115_(RestingRecoveryBody.MENU)
                    : Component.m_237113_("Рюкзак на земле")),
            buf -> buf.m_130077_(bag.m_20148_()));
        return true;
    }

    private RecoveryMenu(int id, Inventory inventory, UUID bagId, Entity entity) {
        super(TYPE.get(), id);
        this.inventory = inventory; this.bagId = bagId; this.entity = entity;
        for (int i=0;i<PAGE_SIZE;i++) this.m_38897_(new Slot(mirror, i, -4096, -4096));
        for (int i=0;i<INV_SIZE;i++) this.m_38897_(new Slot(personal, i, -4096, -4096));
        this.m_38884_(data);
        if (entity != null) { refresh(); refreshPersonal(); }
    }

    private static ItemStack descriptor(ItemStack stack) {
        if (stack.m_41619_()) return ItemStack.f_41583_;
        // Do not send the bag's raw NBT (includes unknown/corrupt/oversized rows).
        // Display the registry item and bounded count only.
        try {
            ItemStack icon=new ItemStack(stack.m_41720_(), Math.min(stack.m_41613_(), Math.max(1, Math.min(127, stack.m_41741_()))));
            return FieldGrid.turned(stack)?FieldGrid.copyTurn(icon,true):icon;
        } catch (RuntimeException failure) { return ItemStack.f_41583_; }
    }

    private void setInt(int index, int value) {
        data.m_8050_(index, value & 0xffff);
        data.m_8050_(index+1, value >>> 16);
    }
    private int getInt(int index) { return (data.m_6413_(index)&0xffff) | ((data.m_6413_(index+1)&0xffff)<<16); }

    private void renew() {
        // Independent of Minecraft's world RNG; an old request cannot regain its ticket
        // just because the process, server or menu ID restarted.
        long previous = token;
        do { token = TICKETS.nextLong() & Long.MAX_VALUE; } while (token == 0 || token == previous);
        for (int i=0;i<4;i++) data.m_8050_(TICKET+i, (int)(token >>> (16*i)) & 0xffff);
    }

    public long ticket() {
        long value=0;
        for (int i=0;i<4;i++) value |= ((long)data.m_6413_(TICKET+i)&0xffffL) << (16*i);
        return value;
    }
    public UUID bagId() { return bagId; }
    public int page() { return getInt(PAGE); }
    public int totalRows() { return getInt(TOTAL); }
    public int pages() { return pages(totalRows()); }
    private static int pages(int rows) { return Math.max(1,(int)(((long)Math.max(0,rows)+PAGE_SIZE-1)/PAGE_SIZE)); }
    public int status() { return data.m_6413_(STATUS); }
    public int personalOwner(int raw) { return data.m_6413_(PERSONAL+raw); } // 0 empty; owner+1; negative overflow anchor
    public int rowState(int row) { return data.m_6413_(row); } // 0 absent, -1 locked, positive exact count
    public ItemStack inBag(int row) { return this.m_38853_(row).m_7993_(); }
    public ItemStack inPersonal(int raw) { return this.m_38853_(PAGE_SIZE+raw).m_7993_(); }

    private void refresh() {
        source = RecoveryLoot.contents(entity);
        size = source == null ? 0 : source.size();
        page = Math.max(0, Math.min(page,pages(size)-1));
        setInt(PAGE,page); setInt(TOTAL,size);
        Arrays.fill(identities,null); Arrays.fill(exactRows,null); Arrays.fill(metadata,null);
        for (int row=0;row<PAGE_SIZE;row++) {
            long index=(long)page*PAGE_SIZE+row;
            int state=0;
            ItemStack visual=ItemStack.f_41583_;
            if (index<size) {
                Tag raw=source.get((int)index);
                identities[row]=raw;
                state=-1;
                if (size<=RecoveryLoot.MAX_MUTABLE_ROWS) {
                    ItemStack stack=RecoveryLoot.decodeRow(raw);
                    if (!stack.m_41619_()) {
                        visual=descriptor(stack);
                        if (!visual.m_41619_()) {
                            state=stack.m_41613_();
                            exactRows[row]=raw.m_6426_();
                            metadata[row]=describe(stack,raw);
                        }
                    }
                }
            }
            mirror.m_6836_(row,visual);
            data.m_8050_(row,state);
        }
        renew();
    }

    private boolean changed() {
        ListTag current=RecoveryLoot.contents(entity);
        if (current!=source || current==null || current.size()!=size) return true;
        for (int i=0;i<PAGE_SIZE;i++) {
            long index=(long)page*PAGE_SIZE+i;
            if (index>=size) break;
            Tag raw=source.get((int)index);
            if (raw!=identities[i] || exactRows[i]!=null &&
                    (!RecoveryLoot.bounded(raw) || !exactRows[i].equals(raw))) return true;
        }
        return false;
    }

    private static String clean(String text,int max) {
        if (text==null) return "";
        StringBuilder result=new StringBuilder();
        for (int i=0;i<text.length() && result.length()<max;) {
            int cp=text.codePointAt(i); i+=Character.charCount(cp);
            int type=Character.getType(cp);
            if (Character.isISOControl(cp) || type==Character.FORMAT || type==Character.LINE_SEPARATOR
                    || type==Character.PARAGRAPH_SEPARATOR || type==Character.SURROGATE || cp=='§') continue;
            if (result.length()+Character.charCount(cp)>max) break;
            result.appendCodePoint(cp);
        }
        return result.toString();
    }

    private static String[] describe(ItemStack stack, Tag raw) {
        String id=clean(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.m_41720_())),96);
        // ResourceLocation IDs are ASCII. This also bounds the compact metadata fallback
        // independently of arbitrary translated names and JSON escaping.
        id=id.replaceAll("[^a-z0-9_:/.-]", "?");
        String name=id, damage="";
        try { name=clean(stack.m_41786_().getString(),88); } catch (RuntimeException ignored) { }
        try { if (stack.m_41763_()) damage=stack.m_41773_()+" / "+stack.m_41776_(); } catch (RuntimeException ignored) { }
        String fingerprint="";
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try (DataOutputStream out=new DataOutputStream(bytes)) { raw.m_6434_(out); }
            fingerprint=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray())).substring(0,12);
        } catch (Exception ignored) { }
        if (name.isBlank()) name=id;
        boolean limited=raw instanceof net.minecraft.nbt.CompoundTag compound
            && (compound.m_128441_("tag") || compound.m_128441_("ForgeCaps") || compound.m_128440_()>2);
        return new String[]{name,id,damage,fingerprint, limited?"1":"0"};
    }

    private static final int MAX_ROW_JSON=520, MAX_METADATA_JSON=16384;
    private static JsonObject metadataRow(int i,String[] meta,boolean compact) {
        JsonObject row=new JsonObject(); row.addProperty("row",i); row.addProperty("name",compact?meta[1]:meta[0]);
        row.addProperty("item",meta[1]); row.addProperty("damage",compact?"":meta[2]); row.addProperty("ref",meta[3]);
        row.addProperty("limited",compact||"1".equals(meta[4]));
        // Even a legal name containing quotes/escapes cannot starve the page: a bounded
        // ASCII-only item ID and short hex ref still identify that exact visible row.
        if(!compact && row.toString().length()>MAX_ROW_JSON) return metadataRow(i,meta,true);
        return row;
    }
    private JsonArray metadataRows(boolean compact) {
        JsonArray rows=new JsonArray();
        for (int i=0;i<PAGE_SIZE;i++) if (metadata[i]!=null) rows.add(metadataRow(i,metadata[i],compact));
        return rows;
    }
    private void syncMetadata(ServerPlayer player) {
        if (sentTicket==token || token==0) return;
        JsonObject snapshot=new JsonObject();
        snapshot.addProperty("bag",bagId.toString()); snapshot.addProperty("id",f_38840_);
        snapshot.addProperty("ticket",Long.toString(token)); snapshot.addProperty("page",page);
        snapshot.add("rows",metadataRows(false));
        String payload=snapshot.toString();
        // 27×520 + 26 separators + a <200-char envelope <16,384.
        // Compact fallback uses only two <=96 ASCII IDs, one <=12 hex ref,
        // and fixed fields/row index: <300 chars per row.
        if(payload.length()>MAX_METADATA_JSON) {
            snapshot.add("rows",metadataRows(true)); payload=snapshot.toString();
        }
        if(payload.length()>MAX_METADATA_JSON) throw new IllegalStateException("bounded recovery metadata invariant");
        Net.toPlayer(player,"recoveryRows",payload); sentTicket=token;
    }

    private void refreshPersonal() {
        boolean changed=false;
        for (int i=0;i<INV_SIZE;i++) {
            ItemStack actual=inventory.m_8020_(i);
            boolean turned=i>=9 && FieldGrid.turned(actual);
            if (personalSeen[i]==actual && personalCounts[i]==actual.m_41613_() && personalTurns[i]==turned) continue;
            changed=true; personalSeen[i]=actual; personalCounts[i]=actual.m_41613_(); personalTurns[i]=turned;
            ItemStack item=descriptor(actual);
            if (!ItemStack.m_41728_(item,personal.m_8020_(i))) personal.m_6836_(i,item);
        }
        if (changed) for (int i=0;i<INV_SIZE;i++) {
            int owner=i<9 ? (inventory.m_8020_(i).m_41619_() ? -1 : i) : FieldGrid.owner(inventory,i);
            data.m_8050_(PERSONAL+i, owner==i && i>=9 && FieldGrid.isOverflow(inventory,i) ? -(i+1) : owner+1);
        }
    }

    private boolean live(ServerPlayer player) {
        return !closed && player==inventory.f_35978_ && player.f_36096_==this
            && entity!=null && bagId.equals(entity.m_20148_()) && RecoveryLoot.accessible(player,entity)
            && this.m_142621_().m_41619_();
    }

    @Override public void m_38946_() {
        if (entity!=null && inventory.f_35978_ instanceof ServerPlayer player && live(player)) {
            if (changed()) refresh();
            refreshPersonal();
        }
        super.m_38946_();
        if (entity!=null && inventory.f_35978_ instanceof ServerPlayer player && live(player)) syncMetadata(player);
    }

    public static void receive(ServerPlayer player, JsonObject request) {
        if (player.f_36096_ instanceof RecoveryMenu menu) menu.action(player,request);
    }

    private void action(ServerPlayer player, JsonObject request) {
        if (!live(player)) return;
        if (changed()) { data.m_8050_(STATUS,4); refresh(); this.m_38946_(); return; }
        String uuid=string(request,"bag",36), rawToken=string(request,"ticket",19);
        if (!bagId.toString().equals(uuid) || rawToken==null || !rawToken.matches("[0-9]{1,19}")) return;
        long supplied;
        try { supplied=Long.parseLong(rawToken); } catch (NumberFormatException e) { return; }
        int id=number(request,"id",0,100), requestedPage=number(request,"page",0,pages(size)-1), op=number(request,"op",0,1);
        if (id!=this.f_38840_ || token==0 || supplied!=token || requestedPage!=page || op<0) return;
        data.m_8050_(STATUS,0);
        renew(); // consume even an unsuccessful action; replay cannot later succeed
        if (op==0) {
            int target=number(request,"target",0,pages(size)-1);
            if (target>=0 && target!=page) { page=target; refresh(); }
        } else {
            int row=number(request,"row",0,PAGE_SIZE-1), qty=number(request,"qty",1,127);
            boolean directed=request.has("dst") || request.has("turn");
            int dst=number(request,"dst",0,35),turn=number(request,"turn",0,1);
            RecoveryLoot.TakeResult result=(!directed || dst>=0 && turn>=0) && row>=0 && qty>0 && exactRows[row]!=null
                ? RecoveryLoot.takeSelected(player,entity,this,source,(int)((long)page*PAGE_SIZE+row),exactRows[row],qty,dst,turn==1)
                : RecoveryLoot.TakeResult.INVALID;
            int status=switch(result) { case OK -> 1; case NO_SPACE -> 2; case UNSAFE_INVENTORY -> 3; case INVALID -> 4; };
            data.m_8050_(STATUS,status);
            if (RecoveryLoot.contents(entity)!=null && changed()) refresh();
        }
        this.m_38946_();
    }

    private static String string(JsonObject o,String key,int max) {
        JsonElement e=o.get(key);
        if (e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return null;
        String value=e.getAsString();
        return value.length()<=max ? value : null;
    }
    private static int number(JsonObject o,String key,int min,int max) {
        JsonElement e=o.get(key);
        if (e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return -1;
        String value=e.getAsString();
        if (!value.matches("[0-9]{1,10}")) return -1;
        try { int v=Integer.parseInt(value); return v>=min && v<=max?v:-1; }
        catch (NumberFormatException ignored) { return -1; }
    }

    @Override public boolean m_6875_(Player player) {
        // Before Forge installs the new server menu, live() is intentionally false.
        return player.m_6084_() && !closed && (entity==null
            || player instanceof ServerPlayer server && live(server));
    }
    @Override public ItemStack m_7648_(Player player,int slot) { return ItemStack.f_41583_; }
    @Override public void m_150399_(int slot,int button,ClickType type,Player player) { }
    @Override public void m_6877_(Player player) { closed=true; super.m_6877_(player); }
}
