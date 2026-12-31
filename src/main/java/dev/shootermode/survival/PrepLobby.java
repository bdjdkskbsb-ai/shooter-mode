package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.StringReader;
import java.io.IOException;
import dev.shootermode.game.MapRestore;
import dev.shootermode.net.Net;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

/** Ready indicates preparation. Only fresh unanimous open3 confirmations may launch. */
@Mod.EventBusSubscriber(modid="shootermode")
public final class PrepLobby {
    private static final int CAP=4, LOBBY_LIMIT=64, LEASE_LIMIT=256, MAX_REQUEST=999_999_999, MAX_REV=999_999_999;
    private static final long VIEW_LEASE=5_000_000_000L, REQUEST_GAP=200_000_000L, JOIN_WINDOW=60_000_000_000L;
    private static final int JOIN_ATTEMPTS=5, RETIRED_LIMIT=16, PAYLOAD=1024;
    private static final Map<MinecraftServer,State> STATES=Collections.synchronizedMap(new WeakHashMap<>());
    private PrepLobby() {}

    private static final class Member {
        final String name;final PrepLobbyAgreement.Choice choice=new PrepLobbyAgreement.Choice();
        GroupDeparture.Loadout prepared;
        Member(String name){this.name=name;}
    }
    private static final class Lobby {
        final UUID id;UUID leader,invite;int revision=1;boolean launching;
        final LinkedHashMap<UUID,Member> members=new LinkedHashMap<>();
        Lobby(UUID leader,UUID id,UUID invite,String name){this.leader=leader;this.id=id;this.invite=invite;members.put(leader,new Member(name));}
    }
    private static final class Lease {
        String view="",epoch="";int lastRequest;long seen,limitedAt=Long.MIN_VALUE,rateNoticeAt=Long.MIN_VALUE,joinSince=Long.MIN_VALUE;
        int joinCount;boolean open,confirmationUi,departureUi;String resetView="";int resetRequest;
        final LinkedHashMap<String,Integer> resetRequests=new LinkedHashMap<>();
        final LinkedHashSet<String> retired=new LinkedHashSet<>();
        PrepWaitingState waiting;
        UUID target;
        void retire(){
            waiting=null;
            target=null;
            if(!view.isEmpty()){retired.add(view);while(retired.size()>RETIRED_LIMIT)retired.remove(retired.iterator().next());}
            view="";epoch="";lastRequest=0;open=false;confirmationUi=false;departureUi=false;
        }
    }
    private static final class State {
        final TeamWatch watch=new TeamWatch();
        final long session;long lastPrune=Long.MIN_VALUE;final Map<UUID,Lobby> members=new HashMap<>();
        final Map<UUID,Lobby> invites=new HashMap<>();final Map<UUID,Lease> leases=new HashMap<>();
        State(long session){this.session=session;}
    }
    private static long now(){return System.nanoTime();}
    private static boolean elapsed(long now,long then,long interval){return then!=Long.MIN_VALUE && now-then>=interval;}
    private static MinecraftServer server(ServerPlayer p){return p.m_284548_().m_7654_();}
    private static String name(ServerPlayer p){
        String n=p.m_36316_().getName();return n!=null && n.matches("[A-Za-z0-9_]{1,16}")?n:"";
    }
    private static boolean eligible(ServerPlayer p){
        return p!=null && !(p instanceof FakePlayer) && p.m_6084_() && p.f_8941_.m_9290_()==GameType.SURVIVAL
            && !name(p).isEmpty() && SurvivalEvents.activeIn(p.m_284548_()) && !MapRestore.restoring()
            && SurvivalLaunch.pending(p) && server(p).m_6846_().m_11259_(p.m_20148_())==p;
    }
    private static State state(MinecraftServer server,boolean create){
        if(!SurvivalEvents.activeIn(server.m_129783_()) || MapRestore.restoring()){STATES.remove(server);return null;}
        long session=SurvivalWorldData.get(server.m_129783_()).session;
        State state=STATES.get(server);
        if(state!=null && state.session!=session){STATES.remove(server);state=null;}
        if(state==null && create){state=new State(session);STATES.put(server,state);}return state;
    }
    private static void dissolve(State s,Lobby l){
        s.invites.remove(l.invite,l);
        for(UUID u:l.members.keySet())s.members.remove(u,l);
        l.members.clear();
    }
    /** Overflow never wraps a revision into an older valid value. */
    private static boolean advance(State s,Lobby l){
        if(l.revision>=MAX_REV){dissolve(s,l);return false;}l.revision++;return true;
    }
    private static java.util.List<PrepLobbyAgreement.Choice> choices(Lobby l){
        return l.members.values().stream().map(m->m.choice).toList();
    }
    private static void resetReadiness(Lobby l){
        PrepLobbyAgreement.resetReadiness(choices(l));
        l.members.values().forEach(m->m.prepared=null);
    }

    private static boolean currentParty(MinecraftServer server,State s,Lobby l,int revision,java.util.List<ServerPlayer> party){
        if(state(server,false)!=s || !l.launching || l.revision!=revision || !confirmationAvailable(s,l,now())
                || !PrepLobbyAgreement.allConfirmed(choices(l)) || l.members.size()!=party.size())return false;
        int index=0;
        for(var entry:l.members.entrySet()){
            ServerPlayer p=party.get(index++);
            Member m=entry.getValue();
            if(p==null || !p.m_20148_().equals(entry.getKey()) || !eligible(p)
                    || !s.leases.get(entry.getKey()).departureUi || m.prepared==null
                    || !m.prepared.equals(GroupDeparture.capture(p)))return false;
        }
        return true;
    }

    private static boolean sameConfirmationMode(State s,Lobby l,boolean departureUi){
        return l.members.keySet().stream().allMatch(u->s.leases.get(u)!=null && s.leases.get(u).departureUi==departureUi);
    }

    private static boolean depart(MinecraftServer server,State s,Lobby l){
        if(l.launching || l.members.size()<2)return false;
        int revision=l.revision;
        var party=l.members.keySet().stream().map(u->server.m_6846_().m_11259_(u)).toList();
        l.launching=true;
        boolean committed=false;
        try{
            committed=GroupDeparture.launch(party,s.session,()->currentParty(server,s,l,revision,party));
        }catch(RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().error("Lobby departure failed",failure);
        }finally{
            l.launching=false;
            if(!committed && s.invites.get(l.invite)==l && advance(s,l))resetReadiness(l);
        }
        if(!committed)return false;
        dissolve(s,l);
        for(ServerPlayer player:party)s.leases.remove(player.m_20148_());
        s.watch.start(party.stream().map(ServerPlayer::m_20148_).toList());
        GroupDeparture.notifyStarted(party);
        return true;
    }

    static boolean grouped(ServerPlayer player){
        State s=state(server(player),false);
        Lobby l=s==null?null:s.members.get(player.m_20148_());
        return l!=null && (l.launching || l.members.size()>1);
    }
    /** A successor must have a current L2 view; preserve L1/mixed-lobby exit
     * behavior, and never carry consent or the former leader's invite across. */
    private static boolean currentL2View(State s,UUID u,long now){
        Lease lease=s.leases.get(u);
        return lease!=null && lease.open && lease.confirmationUi && !elapsed(now,lease.seen,VIEW_LEASE);
    }
    private static void leave(State s,UUID u){
        Lobby l=s.members.get(u);if(l==null)return;
        if(l.leader.equals(u)){
            long now=now();
            var remaining=l.members.keySet().stream().filter(member->!member.equals(u)).toList();
            if(remaining.isEmpty() || !currentL2View(s,u,now) || !remaining.stream().allMatch(member->currentL2View(s,member,now))){
                dissolve(s,l);return;
            }
            UUID code=newInvite(s);
            if(code==null){dissolve(s,l);return;}
            if(!advance(s,l))return;
            s.members.remove(u,l);l.members.remove(u);
            resetReadiness(l);
            s.invites.remove(l.invite,l);l.invite=code;s.invites.put(code,l);
            l.leader=remaining.get(0);
            return;
        }
        s.members.remove(u,l);l.members.remove(u);resetReadiness(l);advance(s,l);
    }
    private static void unready(State s,UUID u){
        Lobby l=s.members.get(u);if(l==null)return;Member m=l.members.get(u);
        if(m!=null && m.choice.ready() && advance(s,l))PrepLobbyAgreement.setReady(choices(l),m.choice,false);
    }
    private static void closeView(State s,UUID u,Lease lease){unready(s,u);lease.retire();}
    private static void drop(State s,UUID u){leave(s,u);s.leases.remove(u);}
    private static void prune(MinecraftServer server,State s,long now){
        // Bounded maps contain actual player UUIDs only. No global broadcast.
        for(UUID u:new ArrayList<>(s.members.keySet()))if(!eligible(server.m_6846_().m_11259_(u)))drop(s,u);
        for(UUID u:new ArrayList<>(s.leases.keySet())){
            Lease l=s.leases.get(u);if(l==null)continue;
            if(!eligible(server.m_6846_().m_11259_(u))){drop(s,u);continue;}
            if(l.open && elapsed(now,l.seen,VIEW_LEASE))closeView(s,u,l);
            Lobby group=s.members.get(u);
            if(group!=null && l.departureUi && !group.launching){
                Member member=group.members.get(u);
                if(member!=null && member.choice.ready() && (member.prepared==null ||
                        !member.prepared.equals(GroupDeparture.capture(server.m_6846_().m_11259_(u)))) && advance(s,group))
                    resetReadiness(group);
            }
            if(!l.open && elapsed(now,l.seen,JOIN_WINDOW))s.leases.remove(u,l);
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;MinecraftServer server=event.getServer();
        if(!STATES.containsKey(server))return;
        State s=state(server,false);long now=now();
        if(s!=null && (s.lastPrune==Long.MIN_VALUE || elapsed(now,s.lastPrune,1_000_000_000L))){
            s.lastPrune=now;prune(server,s,now);if(s.members.isEmpty() && s.leases.isEmpty() && s.watch.empty())STATES.remove(server,s);
        }
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent event){STATES.remove(event.getServer());}
    private static void removePlayer(Object player,boolean forget){
        if(player instanceof ServerPlayer p){State s=STATES.get(server(p));if(s!=null){
            if(forget)s.watch.remove(p.m_20148_());else s.watch.returned(p.m_20148_());
            drop(s,p.m_20148_());
        }}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){removePlayer(e.getEntity(),true);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){removePlayer(e.getEntity(),true);}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e){removePlayer(e.getEntity(),false);}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){removePlayer(e.getEntity(),false);}

    /** Strict primitive-only request; reject duplicate keys and noncanonical numbers. */
    private static JsonObject parse(String payload) throws IOException {
        JsonReader reader=new JsonReader(new StringReader(payload));reader.setLenient(false);JsonObject o=new JsonObject();
        reader.beginObject();while(reader.hasNext()){
            String key=reader.nextName();if(key.length()>8 || o.has(key) || o.size()>=7)throw new IllegalArgumentException();
            switch(reader.peek()){
                case STRING -> {String value=reader.nextString();if(value.length()>36)throw new IllegalArgumentException();o.addProperty(key,value);}
                case BOOLEAN -> o.addProperty(key,reader.nextBoolean());
                case NUMBER -> {String value=reader.nextString();if(!value.matches("0|[1-9][0-9]{0,8}"))throw new IllegalArgumentException();o.addProperty(key,Integer.parseInt(value));}
                default -> throw new IllegalArgumentException();
            }
        }reader.endObject();if(reader.peek()!=JsonToken.END_DOCUMENT)throw new IllegalArgumentException();return o;
    }
    private static String text(JsonObject o,String key,int max){
        JsonElement e=o.get(key);if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString())throw new IllegalArgumentException();
        String s=e.getAsString();if(s.length()>max)throw new IllegalArgumentException();return s;
    }
    private static int number(JsonObject o,String key,int min,int max){
        JsonElement e=o.get(key);if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException();
        String s=e.getAsString();if(!s.matches("0|[1-9][0-9]{0,8}"))throw new IllegalArgumentException();
        int n=Integer.parseInt(s);if(n<min || n>max)throw new IllegalArgumentException();return n;
    }
    private static boolean flag(JsonObject o,String key){JsonElement e=o.get(key);if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException();return e.getAsBoolean();}
    private static boolean token(String s){return s.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");}
    private static UUID newInvite(State s){for(int i=0;i<8;i++){UUID u=UUID.randomUUID();if(!s.invites.containsKey(u))return u;}return null;}
    private static UUID newLobbyId(State s){for(int i=0;i<8;i++){UUID u=UUID.randomUUID();if(s.invites.values().stream().noneMatch(l->l.id.equals(u)))return u;}return null;}
    private static int revision(State s,UUID u){Lobby l=s.members.get(u);return l==null?0:l.revision;}
    private static JsonObject base(String view,int request,boolean ok){JsonObject o=new JsonObject();o.addProperty("view",view);o.addProperty("request",request);o.addProperty("ok",ok);return o;}
    private static void failure(ServerPlayer p,String view,int request,String error){
        // Even a member gets no roster or invite in an unsuccessful response.
        JsonObject o=base(view,request,false);o.addProperty("error",error);Net.toPlayer(p,"survivalLobbyResult",o.toString());
    }
    private static boolean canConfirm(State s,UUID u,Member m){
        Lease l=s.leases.get(u);
        return m.choice.ready() && l!=null && l.open && l.confirmationUi;
    }
    /** Read-only consistency check for consent, not authorization to change worlds.
     * The caller has already pruned ineligible players using this same timestamp. */
    private static boolean confirmationAvailable(State s,Lobby l,long now){
        return l!=null && l.members.size()<=CAP && l.members.containsKey(l.leader)
            && s.invites.get(l.invite)==l && PrepLobbyAgreement.allReady(choices(l))
            && l.members.keySet().stream().allMatch(u->s.members.get(u)==l && currentL2View(s,u,now))
            && s.members.entrySet().stream().noneMatch(e->e.getValue()==l && !l.members.containsKey(e.getKey()));
    }
    /** Same exact view/epoch and strictly increasing request; inspection is read-only. */
    private static boolean freshViewRequest(Lease lease,String view,String epoch,int request,long now){
        return lease.open && !elapsed(now,lease.seen,VIEW_LEASE) && lease.view.equals(view)
            && lease.epoch.equals(epoch) && request>lease.lastRequest;
    }
    private static JsonObject snapshot(State s,UUID u,Lease lease,String view,int request,boolean guarded){
        Lobby l=s.members.get(u);JsonObject o=base(view,request,true);
        boolean leader=l!=null && l.leader.equals(u);o.addProperty("epoch",lease.epoch);o.addProperty("revision",l==null?0:l.revision);
        o.addProperty("protected",guarded);o.addProperty("member",l!=null);o.addProperty("leader",leader);
        o.addProperty("lobby",l==null?"":l.id.toString());o.addProperty("invite",leader?l.invite.toString():"");JsonArray rows=new JsonArray();
        if(l!=null)for(var e:l.members.entrySet()){
            JsonObject row=new JsonObject();row.addProperty("name",e.getValue().name);row.addProperty("me",u.equals(e.getKey()));
            row.addProperty("leader",l.leader.equals(e.getKey()));row.addProperty("ready",e.getValue().choice.ready());
            // Only negotiated views receive the additional field. Older L1
            // clients keep their strict response schema; they cannot confirm.
            if(lease.confirmationUi){
                row.addProperty("confirmed",e.getValue().choice.confirmed());
                row.addProperty("canConfirm",canConfirm(s,e.getKey(),e.getValue())
                    && s.leases.get(e.getKey()).departureUi==lease.departureUi);
            }
            rows.add(row);
        }
        o.add("members",rows);return o;
    }
    private static void reply(ServerPlayer p,String view,int request,State s,Lease lease){
        Net.toPlayer(p,"survivalLobbyResult",snapshot(s,p.m_20148_(),lease,view,request,Reentry.guarded(p)).toString());
    }
    private static boolean rate(Lease lease,long now){
        if(lease.limitedAt!=Long.MIN_VALUE && !elapsed(now,lease.limitedAt,REQUEST_GAP))return false;
        lease.limitedAt=now;return true;
    }
    private static boolean joinAttempt(Lease lease,long now){
        if(lease.joinSince==Long.MIN_VALUE || elapsed(now,lease.joinSince,JOIN_WINDOW)){lease.joinSince=now;lease.joinCount=0;}
        if(lease.joinCount>=JOIN_ATTEMPTS)return false;lease.joinCount++;return true;
    }

    /** Exclusive, rate-limited correlation for the existing explicit prep sync.
     * A reset never grants a lobby action or routes through generic choose. */
    public static void receiveReset(ServerPlayer p,String payload){
        if(p==null || payload==null || payload.length()>PAYLOAD)return;
        try{
            JsonObject o=parse(payload);
            if(!o.keySet().equals(Set.of("view","request","nonce")))return;
            String view=text(o,"view",36),nonce=text(o,"nonce",36);
            int request=number(o,"request",1,MAX_REQUEST);
            if(!token(view)||!token(nonce)||!eligible(p)||SurvivalLaunch.devicePrepProblem(p)!=null)return;
            MinecraftServer server=server(p);State s=state(server,true);
            if(s==null)return;
            UUID actor=p.m_20148_();long now=now();
            Lease lease=s.leases.get(actor);
            if(lease==null){
                if(s.leases.size()>=LEASE_LIMIT)return;
                lease=new Lease();lease.seen=now;s.leases.put(actor,lease);
            }
            if(lease.open && elapsed(now,lease.seen,VIEW_LEASE))closeView(s,actor,lease);
            if(lease.open && !lease.view.equals(view))return;
            if(!lease.open && lease.retired.contains(view)){
                String latest="";for(String retired:lease.retired)latest=retired;
                if(!latest.equals(view))return;
            }
            // A new actual modal may not have received an open epoch yet. Its
            // unknown view is allowed only with no conflicting active lease.
            // Retire previous reset views; the connection-wide high-water mark
            // also rejects exact old packets after bounded per-view history ages out.
            if(request<=lease.resetRequest || lease.resetRequests.containsKey(view) && !lease.resetView.equals(view))return;
            if(!rate(lease,now))return;
            lease.resetView=view;lease.resetRequest=request;lease.resetRequests.put(view,request);
            while(lease.resetRequests.size()>RETIRED_LIMIT)lease.resetRequests.remove(lease.resetRequests.keySet().iterator().next());
            lease.seen=now;
            if(lease.open)closeView(s,actor,lease);
            // A reset consumes this modal even if its opening packet was lost.
            // A delayed open for it cannot create a new live view.
            lease.retired.add(view);while(lease.retired.size()>RETIRED_LIMIT)lease.retired.remove(lease.retired.iterator().next());
            // Existing cards() includes only the established explicit-sync quote
            // and ordinary normalization, not any warehouse transaction.
            JsonObject cards=SurvivalLaunch.lobbyResetCards(p);
            if(cards==null || !eligible(p) || SurvivalLaunch.devicePrepProblem(p)!=null
                || state(server,false)!=s || s.leases.get(actor)!=lease)return;
            JsonObject result=new JsonObject();result.addProperty("view",view);result.addProperty("request",request);
            result.addProperty("nonce",nonce);result.add("warehouse",cards);
            String response=result.toString();
            if(response.length()<=524288)Net.toPlayer(p,"survivalLobbyResetResult",response);
        }catch(RuntimeException | IOException invalid){/* malformed/offscope requests have no response */}
    }

    /** Exact logical channel only, routed before unrelated packet handlers. Actor
     * is the real network sender; no request contains an actor or member identity. */
    static void soloStarted(ServerPlayer p){
        State s=state(server(p),false);
        if(s!=null)s.watch.remove(p.m_20148_());
    }

    static boolean waiting(ServerPlayer p){
        State s=state(server(p),false);
        Lease lease=s==null?null:s.leases.get(p.m_20148_());
        return lease!=null && lease.open && lease.waiting!=null;
    }

    private static void observe(ServerPlayer p,State s,Lease lease,String op,int request,int rev){
        UUID actor=p.m_20148_();
        if(!lease.departureUi || s.members.containsKey(actor) || rev!=0 || !Reentry.guarded(p)){
            failure(p,lease.view,request,"scope");
            return;
        }
        if(lease.waiting==null && "wait".equals(op)){
            var scope=new PrepWaitingState.Scope(actor,s.session,UUID.fromString(lease.epoch));
            var initial=PrepWaitingState.begin(scope);
            lease.waiting=initial.apply(scope,initial.revision(),PrepWaitingState.Action.WAIT).state();
            s.watch.returned(actor);
        }else if(lease.waiting==null || !("watch".equals(op) || "next".equals(op))){
            failure(p,lease.view,request,"invalid");
            return;
        }
        if(lease.waiting.phase()!=PrepWaitingState.Phase.WAITING)return;
        var players=server(p).m_6846_();
        lease.target=s.watch.select(actor,lease.target,"next".equals(op),id->{
            ServerPlayer target=players.m_11259_(id);
            return target!=null && target.m_284548_()==p.m_284548_() && target.m_6084_()
                && target.f_8941_.m_9290_()==GameType.SURVIVAL && !SurvivalLaunch.pending(target)
                && !Reentry.guarded(target) && target.f_8906_!=null && target.f_8906_.f_9742_.m_129536_()
                && !target.m_20177_(p) && target.m_20280_(p)<64*64;
        });
        JsonObject out=base(lease.view,request,true);
        out.addProperty("target",lease.target==null?"":lease.target.toString());
        Net.toPlayer(p,"survivalLobbyResult",out.toString());
    }

    public static void receive(ServerPlayer p,String payload){
        if(p==null || payload==null || payload.length()>PAYLOAD)return;
        String view="";int request=0;
        try {
            JsonObject o=parse(payload);
            view=text(o,"view",36);request=number(o,"request",1,MAX_REQUEST);
            if(!token(view))return;
            String op=text(o,"op",8);boolean departureUi="open3".equals(op),confirmationUi=departureUi||"open2".equals(op),opening="open".equals(op)||confirmationUi;
            boolean readyRequest="ready".equals(op),confirmRequest="confirm".equals(op),lobbyBound=o.has("lobby");
            Set<String> keys=opening?Set.of("op","view","request"):
                "join".equals(op)?Set.of("op","view","request","epoch","revision","invite"):
                readyRequest?(lobbyBound?Set.of("op","view","request","epoch","revision","ready","lobby"):
                    Set.of("op","view","request","epoch","revision","ready")):
                confirmRequest?Set.of("op","view","request","epoch","revision","confirm","lobby"):
                Set.of("op","view","request","epoch","revision");
            if(!o.keySet().equals(keys) || !Set.of("open","open2","open3","poll","create","join","ready","confirm","rotate","leave","close","wait","watch","next").contains(op))return;
            String epoch=opening?"":text(o,"epoch",36);int rev=opening?0:number(o,"revision",0,MAX_REV);
            if(opening && request!=1 || !opening && !token(epoch))return;
            String invite="join".equals(op)?text(o,"invite",36):"";boolean ready=readyRequest && flag(o,"ready");boolean confirm=confirmRequest && flag(o,"confirm");
            String lobbyId=lobbyBound?text(o,"lobby",36):"";
            if(lobbyBound && !token(lobbyId))return;
            MinecraftServer server=server(p);State s=state(server,false);UUID actor=p.m_20148_();long now=now();
            if(!eligible(p)){if(s!=null)drop(s,actor);return;}
            if(s==null && opening)s=state(server,true);
            if(s==null)return;
            Lease lease=s.leases.get(actor);
            if(lease==null && opening && s.leases.size()<LEASE_LIMIT){lease=new Lease();lease.seen=now;s.leases.put(actor,lease);}
            if(lease==null)return;
            if(lease.open && elapsed(now,lease.seen,VIEW_LEASE))closeView(s,actor,lease);
            // Valid close never waits behind a rate limit; it can only clear own readiness.
            if("close".equals(op) && freshViewRequest(lease,view,epoch,request,now)){
                lease.seen=now;closeView(s,actor,lease);return;
            }
            if(!rate(lease,now)){
                if(lease.rateNoticeAt==Long.MIN_VALUE || elapsed(now,lease.rateNoticeAt,REQUEST_GAP)){lease.rateNoticeAt=now;failure(p,view,request,"rate");}
                return;
            }
            if(opening){
                // Retry the same initial read without creating a new epoch or resetting a ready member.
                if(lease.open){if(lease.view.equals(view) && lease.lastRequest==1 && lease.confirmationUi==confirmationUi && lease.departureUi==departureUi){lease.seen=now;prune(server,s,now);reply(p,view,request,s,lease);}
                    else failure(p,view,request,"closed");return;}
                if(lease.retired.contains(view)){failure(p,view,request,"closed");return;}
                lease.open=true;lease.departureUi=departureUi;lease.confirmationUi=confirmationUi;lease.view=view;lease.epoch=UUID.randomUUID().toString();lease.lastRequest=1;lease.seen=now;
                prune(server,s,now);reply(p,view,request,s,lease);return;
            }
            if(!freshViewRequest(lease,view,epoch,request,now)){failure(p,view,request,"closed");return;}
            // Only authenticated, fresh view requests renew readiness leases. Replays and
            // wrong epochs cannot keep a ready flag alive. Periodic tick handles idle cleanup.
            lease.lastRequest=request;lease.seen=now;prune(server,s,now);
            if("close".equals(op)){closeView(s,actor,lease);return;}
            if(lease.waiting!=null || Set.of("wait","watch","next").contains(op)){
                observe(p,s,lease,op,request,rev);
                return;
            }
            if("poll".equals(op)){reply(p,view,request,s,lease);return;}
            Lobby lobby=s.members.get(actor);
            if(readyRequest || confirmRequest){
                // L2 consent is bound to the exact lobby as well as a fresh view.
                // A stale rev can only WITHDRAW consent in that same lobby, never grant it.
                if(lease.confirmationUi!=lobbyBound || confirmRequest&&!lease.confirmationUi){
                    failure(p,view,request,"invalid");return;
                }
                if(lobbyBound && (lobby==null || !lobby.id.toString().equals(lobbyId))){
                    failure(p,view,request,"stale");return;
                }
            }
            boolean withdrawal=lobbyBound && (readyRequest&&!ready || confirmRequest&&!confirm);
            if(!PrepLobbyAgreement.acceptsRevision(rev,revision(s,actor),withdrawal)){
                failure(p,view,request,"stale");return;
            }
            switch(op){
                case "create" -> {
                    if(lobby!=null || s.invites.size()>=LOBBY_LIMIT){failure(p,view,request,"unavailable");return;}
                    UUID code=newInvite(s),id=newLobbyId(s);if(code==null || id==null){failure(p,view,request,"unavailable");return;}
                    lobby=new Lobby(actor,id,code,name(p));s.invites.put(code,lobby);s.members.put(actor,lobby);s.watch.remove(actor);
                }
                case "join" -> {
                    if(!joinAttempt(lease,now) || lobby!=null || !token(invite)){failure(p,view,request,"unavailable");return;}
                    Lobby target=s.invites.get(UUID.fromString(invite));
                    if(target==null || target.members.size()>=CAP || !advance(s,target)){failure(p,view,request,"unavailable");return;}
                    resetReadiness(target);target.members.put(actor,new Member(name(p)));s.members.put(actor,target);s.watch.remove(actor);
                }
                case "ready" -> {
                    if(lobby==null){failure(p,view,request,"unavailable");return;}
                    Member m=lobby.members.get(actor);
                    if(m.choice.ready()!=ready){
                        var snapshot=ready && lease.departureUi?GroupDeparture.capture(p):null;
                        if(ready && lease.departureUi && snapshot==null){failure(p,view,request,"unavailable");return;}
                        if(advance(s,lobby)){
                            m.prepared=snapshot;
                            PrepLobbyAgreement.setReady(choices(lobby),m.choice,ready);
                        }
                    }
                }
                case "confirm" -> {
                    if(lobby==null || !lease.confirmationUi || confirm&&!confirmationAvailable(s,lobby,now)){
                        failure(p,view,request,"unavailable");return;
                    }
                    Member m=lobby.members.get(actor);
                    if(confirm && (lobby.launching || lease.departureUi && lobby.members.size()<2
                            || !sameConfirmationMode(s,lobby,lease.departureUi))){
                        failure(p,view,request,"unavailable");return;
                    }
                    if(m.choice.confirmed()!=confirm && advance(s,lobby)){
                        PrepLobbyAgreement.confirm(choices(lobby),m.choice,confirm);
                        if(lease.departureUi && confirm && PrepLobbyAgreement.allConfirmed(choices(lobby))){
                            if(!depart(server,s,lobby))failure(p,view,request,"departure");
                            return;
                        }
                    }
                }
                case "rotate" -> {
                    if(lobby==null || !actor.equals(lobby.leader)){failure(p,view,request,"unavailable");return;}
                    UUID code=newInvite(s);if(code==null || !advance(s,lobby)){failure(p,view,request,"unavailable");return;}
                    s.invites.remove(lobby.invite,lobby);lobby.invite=code;s.invites.put(code,lobby);PrepLobbyAgreement.clearConfirmations(choices(lobby));
                }
                case "leave" -> {if(lobby==null){failure(p,view,request,"unavailable");return;}leave(s,actor);}
                default -> {return;}
            }
            reply(p,view,request,s,lease);
        }catch(RuntimeException | IOException invalid){/* malformed input has no response or lease allocation */}
    }
}
