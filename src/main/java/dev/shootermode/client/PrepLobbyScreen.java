package dev.shootermode.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.shootermode.net.Net;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

/** Separate, non-pausing social lobby. Returning keeps the same preparation
 * screen and its unsent draft; it never exits to the world or launches a raid. */
final class PrepLobbyScreen extends Screen {
    private static final int MAX_REQUEST=999_999_999;
    private static final long POLL_NS=1_000_000_000L, TIMEOUT_NS=2_500_000_000L;
    private final SurvivalShopScreen parent;
    private final LocalPlayer owner;
    private final ClientLevel world;
    private final ClientPacketListener connection;
    private final String view=UUID.randomUUID().toString();
    private String epoch="",invite="",status="Открываем команду…",pendingOp="";
    private final ViewHistory history=new ViewHistory();
    private int request=0,revision=0;
    private long sentAt,lastPoll;
    private boolean pending,closed,valid=true,synced,member,leader,protectedPrep;
    private List<Row> rows=List.of();
    private int left,top,w,h;
    private Button create,join,ready,leave,copy,rotate,confirm,back,observe;
    private boolean waiting;
    private UUID target;
    private long lastGrant;
    private net.minecraft.world.entity.player.Player camera;

    private void restoreCamera(){
        Minecraft mc=Minecraft.m_91087_();
        if(camera!=null && same(mc) && mc.m_91288_()==camera)mc.m_91118_(owner);
        camera=null;
    }

    private void refreshCamera(Minecraft mc){
        var selected=target==null?null:world.m_46003_(target);
        if(selected==null || selected==owner || !selected.m_6084_() || selected.m_20177_(owner)
                || selected.m_20280_(owner)>=64*64 || !mc.f_91066_.m_92176_().m_90612_()
                || System.nanoTime()-lastGrant>2*POLL_NS){
            restoreCamera();
            return;
        }
        if(camera!=selected || mc.m_91288_()!=camera){
            restoreCamera();
            if(mc.m_91288_()==owner){
                camera=selected;
                mc.m_91118_(selected);
            }
        }
    }
    private EditBox code;
    private String joinDraft="";
    record Row(String name,boolean me,boolean leader,boolean ready,boolean confirmed,boolean canConfirm) {}

    private PrepLobbyScreen(Minecraft mc,SurvivalShopScreen parent){
        super(Component.m_237113_("Команда перед вылазкой"));this.parent=parent;
        owner=mc.f_91074_;world=mc.f_91073_;connection=mc.m_91403_();
    }
    static void open(Minecraft mc,SurvivalShopScreen shop){
        if(mc.f_91080_==shop && shop.lobbyEntryReady() && mc.f_91074_!=null && mc.f_91073_!=null && mc.m_91403_()!=null)
            mc.m_91152_(new PrepLobbyScreen(mc,shop));
    }
    private boolean same(Minecraft mc){return owner!=null && owner==mc.f_91074_ && world==mc.f_91073_ && connection==mc.m_91403_();}
    private boolean active(Minecraft mc){return valid && !closed && mc.f_91080_==this && same(mc) && owner.m_6084_()
        && mc.f_91072_!=null && mc.f_91072_.m_105295_()==GameType.SURVIVAL && !ClientState.inMatch();}
    /** The existing protected parent remains the actual preparation screen
     * while its social modal is open. Do not request a redundant recovery resume
     * from the periodic prompt. A real phase/reset/cancel still dispatches. */
    boolean containsProtectedPreparation(Minecraft mc){
        return active(mc) && parent.protectedPrep && (!synced || protectedPrep);
    }
    @Override public boolean m_7043_(){return false;}

    @Override protected void m_7856_(){
        w=Math.min(360,Math.max(1,f_96543_-12));h=Math.min(230,Math.max(1,f_96544_-12));left=(f_96543_-w)/2;top=(f_96544_-h)/2;
        int inner=w-16,half=(inner-4)/2,other=inner-half-4;
        back=m_142416_(MenuInk.button(left+8,top+h-27,Math.max(1,inner),19,"К снаряжению",false,true,this::back));
        // At an exceptionally small scaled window, keep only the safe return control.
        if(w<180 || h<210){code=null;return;}
        int controls=top+h-98;
        code=m_142416_(new EditBox(f_96547_,left+8,controls,inner-76,18,Component.m_237113_("Код приглашения")));
        code.m_94199_(36);code.m_94153_(s->s.length()<=36 && s.matches("[0-9a-f-]*"));code.m_94144_(joinDraft);code.m_94151_(s->joinDraft=s);
        join=m_142416_(MenuInk.button(left+w-80,controls,72,18,"Вступить",false,false,()->act("join")));
        create=m_142416_(MenuInk.button(left+8,controls+22,inner,19,"Создать команду",false,true,()->act("create")));
        ready=m_142416_(MenuInk.button(left+8,controls,half,19,"Готов",false,true,()->act("ready")));
        leave=m_142416_(MenuInk.button(left+12+half,controls,other,19,"Покинуть",false,false,()->act("leave")));
        copy=m_142416_(MenuInk.button(left+8,controls+22,half,19,"Копировать код",false,false,this::copy));
        rotate=m_142416_(MenuInk.button(left+12+half,controls+22,other,19,"Новый код",false,false,()->act("rotate")));
        observe=m_142416_(MenuInk.button(left+8,controls+44,inner,19,"В ожидание",false,false,()->act(waiting?"next":"wait")));
        confirm=m_142416_(MenuInk.button(left+8,controls+44,inner,19,"Подтвердить выход",false,false,()->act("confirm")));
        buttons();
    }
    private void buttons(){
        if(code==null)return;boolean enable=synced && !pending && !epoch.isEmpty() && active(Minecraft.m_91087_()) && System.nanoTime()-sentAt>=200_000_000L;
        observe.f_93624_=!member && parent.protectedPrep && protectedPrep;
        observe.f_93623_=observe.f_93624_ && enable && parent.lobbyLoadoutFinal() && (!waiting || target!=null);
        observe.m_93666_(Component.m_237113_(waiting?"Следующий союзник":"В ожидание"));
        if(waiting){
            for(var widget:List.of(code,join,create,ready,leave,copy,rotate,confirm)){
                widget.f_93624_=false;
                widget.f_93623_=false;
            }
            return;
        }
        code.f_93624_=!member;code.f_93623_=enable&&!member;
        join.f_93624_=create.f_93624_=!member;join.f_93623_=enable&&!member&&token(code.m_94155_());create.f_93623_=enable&&!member;
        ready.f_93624_=leave.f_93624_=member;leave.f_93623_=enable&&member;ready.f_93623_=enable&&member&&(meReady()||parent.lobbyLoadoutFinal());
        ready.m_93666_(Component.m_237113_(meReady()?"Не готов":"Готов"));
        copy.f_93624_=rotate.f_93624_=member&&leader;copy.f_93623_=rotate.f_93623_=enable&&member&&leader&&token(invite);
        confirm.f_93624_=member;confirm.f_93623_=enable&&member&&(meConfirmed()||canConfirmAll());
        confirm.m_93666_(Component.m_237113_(meConfirmed()?"Отозвать подтверждение":"Подтвердить выход"));
    }
    private boolean meReady(){return rows.stream().anyMatch(r->r.me()&&r.ready());}
    private boolean meConfirmed(){return rows.stream().anyMatch(r->r.me()&&r.confirmed());}
    private boolean allReady(){return !rows.isEmpty()&&rows.stream().allMatch(Row::ready);}
    private boolean canConfirmAll(){return rows.size()>1&&allReady()&&rows.stream().allMatch(Row::canConfirm);}
    private boolean allConfirmed(){return canConfirmAll()&&rows.stream().allMatch(Row::confirmed);}
    private boolean changingRosterOrConsent(){return pending && !"poll".equals(pendingOp) && !"open2".equals(pendingOp);}
    private void copy(){if(active(Minecraft.m_91087_()) && synced && member && leader && token(invite)){
        Minecraft.m_91087_().f_91068_.m_90911_(invite);status="Код скопирован";
    }}
    private void act(String op){if(!active(Minecraft.m_91087_()) || !synced || pending || epoch.isEmpty() || System.nanoTime()-sentAt<200_000_000L)return;
        JsonObject o=new JsonObject();if("join".equals(op)){if(code==null || !token(code.m_94155_()))return;o.addProperty("invite",code.m_94155_());}
        if("ready".equals(op)){o.addProperty("ready",!meReady());o.addProperty("lobby",history.lastLobby);}
        if("confirm".equals(op)){if(!meConfirmed()&&!canConfirmAll())return;o.addProperty("confirm",!meConfirmed());o.addProperty("lobby",history.lastLobby);}
        send(op,o);
    }
    private void send(String op,JsonObject o){
        if(pending || !active(Minecraft.m_91087_()) || request>=MAX_REQUEST)return;
        o.addProperty("op","open2".equals(op)?"open3":op);o.addProperty("view",view);
        if("open2".equals(op)){request=1;}else{if(epoch.isEmpty())return;request++;o.addProperty("epoch",epoch);o.addProperty("revision",revision);}
        o.addProperty("request",request);pending=true;pendingOp=op;if("create".equals(op)||"join".equals(op))history.joinTransition=true;sentAt=lastPoll=System.nanoTime();Net.toServer("survivalLobby",o.toString());buttons();
    }
    private void closeLease(){
        restoreCamera();if(closed)return;closed=true;valid=false;
        if(!epoch.isEmpty() && same(Minecraft.m_91087_()) && request<MAX_REQUEST){
            JsonObject o=new JsonObject();o.addProperty("op","close");o.addProperty("view",view);o.addProperty("epoch",epoch);
            o.addProperty("request",++request);o.addProperty("revision",revision);Net.toServer("survivalLobby",o.toString());
        }
        clearView();epoch="";
    }
    private void back(){Minecraft mc=Minecraft.m_91087_();boolean reopen=same(mc)&&owner.m_6084_()&&!ClientState.inMatch()
        && mc.f_91072_!=null && mc.f_91072_.m_105295_()==GameType.SURVIVAL;closeLease();mc.m_91152_(reopen?parent:null);}
    @Override public void m_7379_(){back();}
    @Override public void m_7861_(){closeLease();super.m_7861_();}
    void serverCancel(){closeLease();Minecraft.m_91087_().m_91152_(null);}
    void serverReset(JsonObject o){
        // Legacy unsolicited replies have no lobby or quote correlation. Never
        // reopen the old shop with actionable state based on a phase-only packet.
        Minecraft mc=Minecraft.m_91087_();boolean reopen=same(mc)&&owner.m_6084_()&&!ClientState.inMatch()
            && mc.f_91072_!=null && mc.f_91072_.m_105295_()==GameType.SURVIVAL;
        closeLease();
        if(reopen){mc.m_91152_(parent);parent.requireFreshAfterLobbyReset(owner,world,connection,view);}
        else mc.m_91152_(null);
    }
    @Override public void m_86600_(){
        super.m_86600_();Minecraft mc=Minecraft.m_91087_();if(!active(mc)){if(mc.f_91080_==this)back();return;}
        if(waiting)refreshCamera(mc);
        long now=System.nanoTime();if(code!=null)code.m_94120_();
        if(pending && now-sentAt>TIMEOUT_NS){if(waiting || "wait".equals(pendingOp)){back();return;}pending=false;pendingOp="";clearView();status="Нет ответа. Обновляем…";}
        if(!pending && (request==0 || now-lastPoll>=POLL_NS)){
            if(request>=MAX_REQUEST){valid=false;clearView();status="Откройте команду заново";}
            else send(waiting?"watch":epoch.isEmpty()?"open2":"poll",new JsonObject());
        }
        buttons();
    }
    private void clearView(){synced=false;member=false;leader=false;invite="";rows=List.of();revision=0;}
    private static boolean token(String value){return value.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");}
    private static String text(JsonObject o,String key,int max){JsonElement e=o.get(key);if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString())throw new IllegalArgumentException();String s=e.getAsString();if(s.length()>max)throw new IllegalArgumentException();return s;}
    private static String safeText(JsonObject o,String key,int max){try{return text(o,key,max);}catch(RuntimeException invalid){return "";}}
    private static boolean flag(JsonObject o,String key){JsonElement e=o.get(key);if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException();return e.getAsBoolean();}
    private static int number(JsonObject o,String key,int min){JsonElement e=o.get(key);if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException();String s=e.getAsString();if(!s.matches("0|[1-9][0-9]{0,8}"))throw new IllegalArgumentException();int n=Integer.parseInt(s);if(n<min || n>MAX_REQUEST)throw new IllegalArgumentException();return n;}
    /** Strict limited JSON tree: no duplicate keys or noncanonical numeric fields,
     * no oversized array/nesting; malformed data cannot expose a stale roster. */
    private static JsonElement read(JsonReader reader,int depth) throws IOException {
        if(depth>3)throw new IllegalArgumentException();
        return switch(reader.peek()){
            case BEGIN_OBJECT -> {JsonObject o=new JsonObject();reader.beginObject();while(reader.hasNext()){
                String k=reader.nextName();if(k.length()>12 || o.has(k) || o.size()>=11)throw new IllegalArgumentException();o.add(k,read(reader,depth+1));
            }reader.endObject();yield o;}
            case BEGIN_ARRAY -> {JsonArray a=new JsonArray();reader.beginArray();while(reader.hasNext()){
                if(a.size()>=4)throw new IllegalArgumentException();a.add(read(reader,depth+1));
            }reader.endArray();yield a;}
            case STRING -> {String s=reader.nextString();if(s.length()>36)throw new IllegalArgumentException();yield new JsonPrimitive(s);}
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NUMBER -> {String s=reader.nextString();if(!s.matches("0|[1-9][0-9]{0,8}"))throw new IllegalArgumentException();yield new JsonPrimitive(Integer.parseInt(s));}
            default -> throw new IllegalArgumentException();
        };
    }
    static boolean receive(String type,String payload){
        if(!"survivalLobbyResult".equals(type))return false;
        Minecraft mc=Minecraft.m_91087_();if(!(mc.f_91080_ instanceof PrepLobbyScreen screen) || !screen.active(mc))return true;
        try{
            if(payload==null || payload.length()>2048)throw new IllegalArgumentException();
            JsonReader reader=new JsonReader(new StringReader(payload));reader.setLenient(false);JsonObject o=read(reader,0).getAsJsonObject();
            if(reader.peek()!=JsonToken.END_DOCUMENT)throw new IllegalArgumentException();screen.result(o);
        }catch(IOException | RuntimeException malformed){if(screen.waiting){screen.back();return true;}screen.pending=false;screen.clearView();screen.status="Некорректный ответ. Обновляем…";}
        return true;
    }
    private void result(JsonObject o){
        String received=text(o,"view",36);int req=number(o,"request",1);
        if(!view.equals(received) || !pending || req!=request)return; // late/wrong-modal responses never arm state
        String op=pendingOp;pending=false;pendingOp="";
        if(waiting || "wait".equals(op)){
            if(!flag(o,"ok") || !o.keySet().equals(Set.of("ok","request","view","target"))){back();return;}
            String id=text(o,"target",36);
            if(!id.isEmpty() && !UUID.fromString(id).toString().equals(id)){back();return;}
            waiting=true;
            target=id.isEmpty()?null:UUID.fromString(id);
            lastGrant=System.nanoTime();
            refreshCamera(Minecraft.m_91087_());
            buttons();
            return;
        }
        if(!flag(o,"ok")){
            if(!o.keySet().equals(Set.of("view","request","ok","error")))throw new IllegalArgumentException();
            String error=text(o,"error",12);if(!Set.of("scope","closed","rate","stale","unavailable","invalid","departure").contains(error))throw new IllegalArgumentException();
            if("create".equals(op)||"join".equals(op))history.joinTransition=false;
            clearView();status=switch(error){case "departure"->"Старт отменён. Проверьте готовность";case "scope"->"Подготовка недоступна";case "closed"->"Откройте команду заново";case "rate"->"Подождите немного";case "stale"->"Команда обновилась";default->"Действие недоступно";};
            if("closed".equals(error) || "scope".equals(error)){valid=false;epoch="";}buttons();return;
        }
        if(!o.keySet().equals(Set.of("view","request","ok","epoch","revision","protected","member","leader","invite","lobby","members")))throw new IllegalArgumentException();
        String issued=text(o,"epoch",36),code=text(o,"invite",36),lobby=text(o,"lobby",36);if(!token(issued) || !epoch.isEmpty()&&!epoch.equals(issued))throw new IllegalArgumentException();
        int rev=number(o,"revision",0);boolean in=flag(o,"member"),lead=flag(o,"leader"),guarded=flag(o,"protected");
        JsonArray list=o.getAsJsonArray("members");if(list.size()>4)throw new IllegalArgumentException();
        List<Row> next=new ArrayList<>();Set<String> names=new HashSet<>();int me=0,leaders=0;
        for(JsonElement e:list){JsonObject row=e.getAsJsonObject();if(!row.keySet().equals(Set.of("name","me","leader","ready","confirmed","canConfirm")))throw new IllegalArgumentException();
            String n=text(row,"name",16);if(!n.matches("[A-Za-z0-9_]{1,16}") || !names.add(n.toLowerCase(java.util.Locale.ROOT)))throw new IllegalArgumentException();
            boolean own=flag(row,"me"),owner=flag(row,"leader"),isReady=flag(row,"ready"),isConfirmed=flag(row,"confirmed"),canConfirm=flag(row,"canConfirm");if(own){me++;if(owner!=lead || !n.equals(this.owner.m_36316_().getName()))throw new IllegalArgumentException();}if(owner)leaders++;
            if(canConfirm&&!isReady || isConfirmed&&!canConfirm)throw new IllegalArgumentException();
            next.add(new Row(n,own,owner,isReady,isConfirmed,canConfirm));
        }
        if(in?(rev<1 || !token(lobby) || next.isEmpty() || me!=1 || leaders!=1 || (lead?!token(code):!code.isEmpty())):
            (rev!=0 || !lobby.isEmpty() || !next.isEmpty() || lead || !code.isEmpty()))throw new IllegalArgumentException();
        if(next.stream().anyMatch(Row::confirmed) && next.stream().anyMatch(r->!r.canConfirm()))throw new IllegalArgumentException();
        history.validateTransition(op,in,lobby,rev,lead,code,next);
        epoch=issued;revision=rev;member=in;leader=lead;protectedPrep=guarded;invite=code;rows=List.copyOf(next);synced=true;status="";buttons();
    }
    /** Client history kept outside the widget so its two-view transitions can be tested without graphics. */
    static final class ViewHistory {
        private boolean haveHistory,lastMember,lastLeader,joinTransition;
        private String lastLobby="",lastInvite="";private int lastRevision;private List<Row> lastRows=List.of();
        private final Map<String,Integer> seenRevisions=new LinkedHashMap<>();
        /** History is independent of the currently displayed view. A timeout or invalid
         * packet cannot erase the last valid lobby/revision and make stale rows actionable. */
        void validateTransition(String op,boolean in,String lobby,int rev,boolean lead,String code,List<Row> next){
            if(!haveHistory){if(!"open2".equals(op))throw new IllegalArgumentException();}
            else if(lastMember){
                if(in){
                    if(!lastLobby.equals(lobby) || rev<lastRevision || "create".equals(op) || "join".equals(op) || "leave".equals(op))throw new IllegalArgumentException();
                    if(rev==lastRevision && (lead!=lastLeader || !code.equals(lastInvite) || !next.equals(lastRows)))throw new IllegalArgumentException();
                }else if(!"leave".equals(op) && !"poll".equals(op))throw new IllegalArgumentException();
            }else if(in){
                if(!"create".equals(op) && !"join".equals(op) && !("poll".equals(op)&&joinTransition))throw new IllegalArgumentException();
                Integer seen=seenRevisions.get(lobby);if(seen!=null && rev<=seen)throw new IllegalArgumentException();
            }else if("create".equals(op)||"join".equals(op))throw new IllegalArgumentException();
            if(in){
                Integer seen=seenRevisions.get(lobby);if(seen!=null && rev<seen)throw new IllegalArgumentException();
                if(seen==null && seenRevisions.size()>=64)throw new IllegalArgumentException();seenRevisions.put(lobby,rev);
            }
            haveHistory=true;lastMember=in;lastLobby=lobby;lastRevision=rev;lastLeader=lead;lastInvite=code;lastRows=List.copyOf(next);joinTransition=false;
        }
    }
    @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial){
        if(waiting){
            if(camera==null)InventoryInk.dim(g);
            MenuInk.panel(g,left,top,w,34,MenuInk.PANEL,MenuInk.LINE);
            MenuInk.label(g,f_96547_,camera==null?"ОЖИДАНИЕ":"Союзник · "+camera.m_36316_().getName(),left+8,top+6,w-16,MenuInk.PAPER);
            MenuInk.label(g,f_96547_,camera!=null?"Esc · К снаряжению":target==null?"Нет доступных союзников рядом":"Нужен вид от первого лица и союзник рядом",left+8,top+19,w-16,MenuInk.QUIET);
            super.m_88315_(g,mx,my,partial);
            return;
        }
        InventoryInk.dim(g);MenuInk.panel(g,left,top,w,h,MenuInk.PANEL,MenuInk.LINE);
        MenuInk.label(g,f_96547_,"КОМАНДА ПЕРЕД ВЫЛАЗКОЙ",left+8,top+7,w-16,MenuInk.PAPER);
        MenuInk.label(g,f_96547_,changingRosterOrConsent()?"Предыдущие данные. Ждём сервер…":synced?(protectedPrep?"Защищённая подготовка":"Подготовка без защиты") : "Ожидаем сервер…",left+8,top+21,w-16,MenuInk.QUIET);
        MenuInk.label(g,f_96547_,"Готовность и подтверждение вручную",left+8,top+34,w-16,MenuInk.QUIET);
        if(w>=180 && h>=210){
            int y=top+47;
            for(Row r:rows){
                MenuInk.label(g,f_96547_,(r.leader()?"★ ":"  ")+r.name()+(r.me()?" (вы)":""),left+8,y,w-104,MenuInk.PAPER);
                MenuInk.label(g,f_96547_,r.confirmed()?"Подтверждён":r.ready()?(r.canConfirm()?"Готов":"Старый клиент"):"Не готов",left+w-92,y,84,r.ready()?MenuInk.PAPER:MenuInk.QUIET);y+=11;
            }
            String line=changingRosterOrConsent()?"Обновляем состояние команды…":!member?"Создайте команду или введите код":allConfirmed()?"Все подтвердили готовность":canConfirmAll()?"Все готовы. Требуются подтверждения":rows.size()==1?"Ожидаем участников":allReady()?"Нужна новая версия у всей команды":"Ожидаем готовность команды";
            MenuInk.label(g,f_96547_,line,left+8,top+91,w-16,MenuInk.QUIET);
            if(status.isEmpty())MenuInk.label(g,f_96547_,!parent.lobbyLoadoutFinal()?"Завершите корзину и план склада":rows.size()<2?"Для старта нужны 2–4 игрока":"Последнее согласие запускает команду",left+8,top+102,w-16,MenuInk.QUIET);
            if(!status.isEmpty())MenuInk.label(g,f_96547_,status,left+8,top+102,w-16,MenuInk.ALERT);
        }
        super.m_88315_(g,mx,my,partial);
    }
}
