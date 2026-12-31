package dev.shootermode.survival;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import java.lang.reflect.*;
import java.util.*;
import java.io.IOException;

/**
 * Exercise the actual production lobby helpers with disposable in-memory state.
 * This is not a Forge world, real connection or manual GUI test.
 */
public final class LifecycleChecks {
    private static int checks;
    private static final Class<?> LOBBY=inner("Lobby"),STATE=inner("State"),MEMBER=inner("Member"),LEASE=inner("Lease");
    private static Class<?> inner(String n) {
        try{return Class.forName("dev.shootermode.survival.PrepLobby$"+n);}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static Object newObj(Class<?> c,Class<?>[] sig,Object... args)throws Exception{
        var ctor=c.getDeclaredConstructor(sig);ctor.setAccessible(true);return ctor.newInstance(args);
    }
    private static Object field(Object o,String n)throws Exception{
        var f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);
    }
    private static void field(Object o,String n,Object value)throws Exception{
        var f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,value);
    }
    private static Object call(String n,Class<?>[] sig,Object... args)throws Exception{
        var m=PrepLobby.class.getDeclaredMethod(n,sig);m.setAccessible(true);return m.invoke(null,args);
    }
    @SuppressWarnings("unchecked")
    private static <K,V> Map<K,V> map(Object o,String n)throws Exception{return (Map<K,V>)field(o,n);}
    @SuppressWarnings("unchecked")
    private static List<PrepLobbyAgreement.Choice> choices(Object lobby)throws Exception{
        return (List<PrepLobbyAgreement.Choice>)call("choices",new Class<?>[]{LOBBY},lobby);
    }
    private static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    private static void all(Object l)throws Exception{
        var cs=choices(l);
        for(var c:cs)PrepLobbyAgreement.setReady(cs,c,true);
        for(var c:cs)PrepLobbyAgreement.confirm(cs,c,true);
        check(PrepLobbyAgreement.allConfirmed(cs),"initial agreement");
    }
    private static void add(Object s,Object l,UUID u,String n)throws Exception{
        // Join handling: advance, reset readiness, then insert a fresh member as receive() does.
        check((Boolean)call("advance",new Class<?>[]{STATE,LOBBY},s,l),"join revision");
        call("resetReadiness",new Class<?>[]{LOBBY},l);
        map(l,"members").put(u,newObj(MEMBER,new Class<?>[]{String.class},n));
        map(s,"members").put(u,l);
    }
    private static void bad(String input)throws Exception{
        try{call("parse",new Class<?>[]{String.class},input);}
        catch(InvocationTargetException e){
            check(e.getCause() instanceof IllegalArgumentException || e.getCause() instanceof IOException,"malformed rejected");return;
        }
        check(false,"malformed accepted");
    }
    private static Object openL2(Object s,UUID u)throws Exception{
        Object lease=newObj(LEASE,new Class<?>[]{});
        field(lease,"open",true);field(lease,"confirmationUi",true);
        field(lease,"seen",System.nanoTime());
        field(lease,"view",UUID.randomUUID().toString());
        field(lease,"epoch",UUID.randomUUID().toString());
        map(s,"leases").put(u,lease);return lease;
    }
    private static JsonObject snapshot(Object s,UUID u,Object lease)throws Exception{
        return (JsonObject)call("snapshot",new Class<?>[]{STATE,UUID.class,LEASE,String.class,int.class,boolean.class},
            s,u,lease,field(lease,"view"),2,true);
    }
    private static Map<String,String> roster(JsonObject o){
        Map<String,String> rows=new LinkedHashMap<>();
        for(JsonElement e:o.getAsJsonArray("members")){
            var row=e.getAsJsonObject();
            rows.put(row.get("name").getAsString(),row.get("leader")+":"+row.get("ready")+":"+row.get("confirmed")+":"+row.get("canConfirm"));
        }
        return rows;
    }
    private static void pair(Object s,UUID a,Object av,UUID b,Object bv,int size,boolean ready,boolean confirmed)throws Exception{
        JsonObject left=snapshot(s,a,av),right=snapshot(s,b,bv);
        check(left.get("lobby").equals(right.get("lobby"))&&left.get("revision").equals(right.get("revision")),"two views: lobby/revision agree");
        check(roster(left).equals(roster(right))&&roster(left).size()==size,"two views: exact same roster statuses");
        for(JsonElement e:left.getAsJsonArray("members")){
            var row=e.getAsJsonObject();
            check(row.get("ready").getAsBoolean()==ready&&row.get("confirmed").getAsBoolean()==confirmed,"two views: expected choices");
        }
    }
    /** Test two independent instances of the actual client-side history against
     * server-generated snapshots. No Minecraft renderer or connection. */
    private static Object history()throws Exception{
        return newObj(Class.forName("dev.shootermode.client.PrepLobbyScreen$ViewHistory"),new Class<?>[]{});
    }
    private static void accept(Object history,String op,JsonObject o)throws Exception{
        List<Object> rows=new ArrayList<>();
        Class<?> row=Class.forName("dev.shootermode.client.PrepLobbyScreen$Row");
        for(JsonElement e:o.getAsJsonArray("members")){
            var r=e.getAsJsonObject();
            rows.add(newObj(row,new Class<?>[]{String.class,boolean.class,boolean.class,boolean.class,boolean.class,boolean.class},
                r.get("name").getAsString(),r.get("me").getAsBoolean(),r.get("leader").getAsBoolean(),r.get("ready").getAsBoolean(),r.get("confirmed").getAsBoolean(),r.get("canConfirm").getAsBoolean()));
        }
        var m=history.getClass().getDeclaredMethod("validateTransition",String.class,boolean.class,String.class,int.class,boolean.class,String.class,List.class);
        m.setAccessible(true);m.invoke(history,op,o.get("member").getAsBoolean(),o.get("lobby").getAsString(),o.get("revision").getAsInt(),
            o.get("leader").getAsBoolean(),o.get("invite").getAsString(),rows);
        check(field(history,"lastRevision").equals(o.get("revision").getAsInt())&&field(history,"lastLeader").equals(o.get("leader").getAsBoolean()),"client history accepted current revision/role");
    }
    private static void stale(Object history,JsonObject o)throws Exception{
        try{accept(history,"poll",o);}
        catch(InvocationTargetException e){check(e.getCause() instanceof IllegalArgumentException,"client history rejects stale roster");return;}
        check(false,"stale client history accepted");
    }
    private static void agree(Object s,Object l)throws Exception{
        var cs=choices(l);
        for(var c:cs)if(!c.ready()){
            check((Boolean)call("advance",new Class<?>[]{STATE,LOBBY},s,l),"ready revision");
            PrepLobbyAgreement.setReady(cs,c,true);
        }
        for(var c:cs)if(!c.confirmed()){
            check((Boolean)call("advance",new Class<?>[]{STATE,LOBBY},s,l),"confirmation revision");
            PrepLobbyAgreement.confirm(cs,c,true);
        }
        check(PrepLobbyAgreement.allConfirmed(cs),"current agreement");
    }
    private static void succession()throws Exception{
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID(),id=UUID.randomUUID(),code=UUID.randomUUID();
        Object s=newObj(STATE,new Class<?>[]{long.class},2L);
        Object l=newObj(LOBBY,new Class<?>[]{UUID.class,UUID.class,UUID.class,String.class},a,id,code,"Alice");
        map(s,"members").put(a,l);map(s,"invites").put(code,l);
        Object av=openL2(s,a),bv=openL2(s,b),cv=openL2(s,c);
        add(s,l,b,"Bob");add(s,l,c,"Carol");agree(s,l);
        pair(s,a,av,b,bv,3,true,true);
        Object ah=history(),bh=history(),ch=history();
        accept(ah,"open2",snapshot(s,a,av));accept(bh,"open2",snapshot(s,b,bv));accept(ch,"open2",snapshot(s,c,cv));
        int rev=(int)field(l,"revision");
        call("unready",new Class<?>[]{STATE,UUID.class},s,b);
        JsonObject as=snapshot(s,a,av),bs=snapshot(s,b,bv);
        check(roster(as).equals(roster(bs))&&as.get("revision").getAsInt()==rev+1,"withdrawal revision on both views");
        check(as.getAsJsonArray("members").asList().stream().noneMatch(r->r.getAsJsonObject().get("confirmed").getAsBoolean()),"withdrawal clears all confirmations");
        check(!bs.getAsJsonArray("members").asList().stream().filter(r->r.getAsJsonObject().get("me").getAsBoolean()).findFirst().orElseThrow().getAsJsonObject().get("ready").getAsBoolean(),"withdrawal clears own Ready");
        accept(ah,"poll",as);accept(bh,"ready",bs);
        agree(s,l);
        call("leave",new Class<?>[]{STATE,UUID.class},s,c);
        pair(s,a,av,b,bv,2,false,false);
        check(!snapshot(s,c,cv).get("member").getAsBoolean(),"departed view has no membership");
        accept(ah,"poll",snapshot(s,a,av));accept(bh,"poll",snapshot(s,b,bv));accept(ch,"leave",snapshot(s,c,cv));
        add(s,l,c,"Carol");agree(s,l);pair(s,a,av,b,bv,3,true,true);
        accept(ch,"join",snapshot(s,c,cv));
        call("drop",new Class<?>[]{STATE,UUID.class},s,c);
        pair(s,a,av,b,bv,2,false,false);
        check(!map(s,"leases").containsKey(c),"disconnected view retired");
        cv=openL2(s,c);ch=history();accept(ch,"open2",snapshot(s,c,cv));
        add(s,l,c,"Carol");pair(s,a,av,c,cv,3,false,false);accept(ch,"join",snapshot(s,c,cv));agree(s,l);
        JsonObject beforeB=snapshot(s,b,bv),beforeC=snapshot(s,c,cv);
        accept(bh,"poll",beforeB);accept(ch,"poll",beforeC);
        rev=(int)field(l,"revision");
        call("leave",new Class<?>[]{STATE,UUID.class},s,a);
        check(field(l,"leader").equals(b)&&field(l,"id").equals(id),"first remaining member succeeds, same lobby");
        check((int)field(l,"revision")==rev+1,"succession single revision");
        check(!map(s,"members").containsKey(a)&&!map(s,"invites").containsKey(code),"former leader and invite removed");
        check(map(s,"invites").get(field(l,"invite"))==l,"new invite bound to same lobby");
        pair(s,b,bv,c,cv,2,false,false);
        JsonObject nextLeader=snapshot(s,b,bv),peer=snapshot(s,c,cv),former=snapshot(s,a,av);
        check(nextLeader.get("leader").getAsBoolean()&&!nextLeader.get("invite").getAsString().isEmpty(),"new leader sees new invite");
        check(!peer.get("leader").getAsBoolean()&&peer.get("invite").getAsString().isEmpty(),"peer receives no invite");
        check(!former.get("member").getAsBoolean()&&former.getAsJsonArray("members").isEmpty()&&former.get("invite").getAsString().isEmpty(),"former leader sees no private roster");
        accept(ah,"leave",former);accept(bh,"poll",nextLeader);accept(ch,"poll",peer);
        stale(bh,beforeB);stale(ch,beforeC);
        accept(bh,"poll",nextLeader);accept(ch,"poll",peer);
        check(!(boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY,long.class},s,l,System.nanoTime()),"new roster cannot confirm until ready");
        add(s,l,a,"Alice");agree(s,l);pair(s,b,bv,a,av,3,true,true);
        accept(ah,"join",snapshot(s,a,av));accept(bh,"poll",snapshot(s,b,bv));
        call("drop",new Class<?>[]{STATE,UUID.class},s,b);
        check(field(l,"leader").equals(c)&&!map(s,"leases").containsKey(b),"leader disconnect selects next and drops old lease");
        pair(s,c,cv,a,av,2,false,false);
        accept(ch,"poll",snapshot(s,c,cv));accept(ah,"poll",snapshot(s,a,av));
        field(av,"confirmationUi",false);
        call("leave",new Class<?>[]{STATE,UUID.class},s,c);
        check(map(s,"members").isEmpty()&&map(s,"invites").isEmpty(),"mixed-view succession preserves dissolution");
        Object expired=newObj(LOBBY,new Class<?>[]{UUID.class,UUID.class,UUID.class,String.class},a,UUID.randomUUID(),code,"Alice");
        map(s,"members").put(a,expired);map(s,"invites").put(code,expired);
        av=openL2(s,a);add(s,expired,b,"Bob");bv=openL2(s,b);field(bv,"seen",System.nanoTime()-6_000_000_000L);
        call("leave",new Class<?>[]{STATE,UUID.class},s,a);
        check(map(s,"members").isEmpty()&&map(s,"invites").isEmpty(),"expired successor view cannot inherit lobby");
        Object legacy=newObj(LOBBY,new Class<?>[]{UUID.class,UUID.class,UUID.class,String.class},a,UUID.randomUUID(),code,"Alice");
        map(s,"members").put(a,legacy);map(s,"invites").put(code,legacy);
        av=openL2(s,a);field(av,"confirmationUi",false);bv=openL2(s,b);add(s,legacy,b,"Bob");
        call("leave",new Class<?>[]{STATE,UUID.class},s,a);
        check(map(s,"members").isEmpty()&&map(s,"invites").isEmpty(),"legacy departing leader preserves dissolution");
    }
    private static boolean available(Object s,Object l,long now)throws Exception{
        return (boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY,long.class},s,l,now);
    }
    private static boolean fresh(Object lease,String view,String epoch,int request,long now)throws Exception{
        return (boolean)call("freshViewRequest",new Class<?>[]{LEASE,String.class,String.class,int.class,long.class},lease,view,epoch,request,now);
    }
    /** Neutral consent checks only. Synthetic leases and indexes are not online connections. */
    private static void consistency()throws Exception{
        for(int count=2;count<=4;count++){
            UUID a=UUID.randomUUID(),id=UUID.randomUUID(),code=UUID.randomUUID();
            Object s=newObj(STATE,new Class<?>[]{long.class},3L);
            Object l=newObj(LOBBY,new Class<?>[]{UUID.class,UUID.class,UUID.class,String.class},a,id,code,"Member0");
            map(s,"members").put(a,l);map(s,"invites").put(code,l);
            List<UUID> members=new ArrayList<>();members.add(a);
            List<Object> leases=new ArrayList<>();leases.add(openL2(s,a));
            for(int i=1;i<count;i++){
                UUID u=UUID.randomUUID();members.add(u);add(s,l,u,"Member"+i);leases.add(openL2(s,u));
            }
            // Fixed monotonic sample: exact lease boundary, no timing sleeps.
            long now=10_000_000_000L;
            for(Object lease:leases)field(lease,"seen",now);
            check(!available(s,l,now),"unready roster refused "+count);
            agree(s,l);
            check(available(s,l,now),"consistent ready roster "+count);
            int rev=(int)field(l,"revision");
            for(int i=0;i<count;i++){
                UUID u=members.get(i);Object lease=leases.get(i);
                field(lease,"seen",now-4_999_999_999L);
                check(available(s,l,now),"lease just inside limit");
                field(lease,"seen",now-5_000_000_000L);
                check(!available(s,l,now),"one expired member refuses entire roster");
                field(lease,"seen",now);
                field(lease,"open",false);
                check(!available(s,l,now),"one closed view refuses entire roster");
                field(lease,"open",true);
                map(s,"leases").remove(u);
                check(!available(s,l,now),"one missing lease refuses entire roster");
                map(s,"leases").put(u,lease);
                map(s,"members").remove(u);
                check(!available(s,l,now),"one missing membership refuses entire roster");
                map(s,"members").put(u,l);
                check((int)field(l,"revision")==rev&&PrepLobbyAgreement.allConfirmed(choices(l)),"read-only refusal does not mutate consent");
                String view=(String)field(lease,"view"),epoch=(String)field(lease,"epoch");
                field(lease,"lastRequest",8);
                check(!fresh(lease,view,epoch,8,now),"duplicate request rejected");
                check(!fresh(lease,view,epoch,7,now),"old request rejected");
                check(!fresh(lease,view,UUID.randomUUID().toString(),9,now),"old epoch rejected");
                check(!fresh(lease,UUID.randomUUID().toString(),epoch,9,now),"old view rejected");
                check(fresh(lease,view,epoch,9,now),"fresh exact request accepted");
                check((int)field(lease,"lastRequest")==8,"read-only sequence check does not consume request");
            }
            UUID extra=UUID.randomUUID();map(s,"members").put(extra,l);
            check(!available(s,l,now),"extra reverse-index membership refused");
            map(s,"members").remove(extra);
            map(s,"invites").remove(code);
            check(!available(s,l,now),"detached lobby refused");
            map(s,"invites").put(code,l);
            check(!PrepLobbyAgreement.acceptsRevision(rev-1,rev,false),"stale revision refused");
            var cs=choices(l);
            check((boolean)call("advance",new Class<?>[]{STATE,LOBBY},s,l),"refusal revision advances");
            PrepLobbyAgreement.confirm(cs,cs.get(count-1),false);
            check(PrepLobbyAgreement.allReady(cs)&&cs.stream().noneMatch(PrepLobbyAgreement.Choice::confirmed),"one refusal clears all agreement, preserves Ready");
            agree(s,l);
            call("unready",new Class<?>[]{STATE,UUID.class},s,members.get(count-1));
            check(!available(s,l,now)&&choices(l).stream().noneMatch(PrepLobbyAgreement.Choice::confirmed),"withdrawal invalidates all");
            agree(s,l);
            call("drop",new Class<?>[]{STATE,UUID.class},s,members.get(count-1));
            check(!available(s,l,now)&&choices(l).stream().noneMatch(c->c.ready()||c.confirmed()),"exit clears survivors");
        }
    }
    public static void main(String[] args)throws Exception{
        UUID leader=UUID.randomUUID(),member=UUID.randomUUID(),code=UUID.randomUUID(),id=UUID.randomUUID();
        Object s=newObj(STATE,new Class<?>[]{long.class},1L);
        Object l=newObj(LOBBY,new Class<?>[]{UUID.class,UUID.class,UUID.class,String.class},leader,id,code,"Leader");
        map(s,"members").put(leader,l);map(s,"invites").put(code,l);
        all(l);
        add(s,l,member,"Member");
        check(choices(l).size()==2,"member joined");
        check(choices(l).stream().noneMatch(c->c.ready()||c.confirmed()),"new roster reset");
        all(l);
        Object leaderLease=newObj(LEASE,new Class<?>[]{});
        field(leaderLease,"open",true);field(leaderLease,"confirmationUi",true);field(leaderLease,"seen",System.nanoTime());
        Object memberLease=newObj(LEASE,new Class<?>[]{});
        field(memberLease,"open",true);field(memberLease,"seen",System.nanoTime());
        map(s,"leases").put(leader,leaderLease);map(s,"leases").put(member,memberLease);
        check(!(boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY,long.class},s,l,System.nanoTime()),"mixed L1/L2 blocks consent grant");
        field(memberLease,"confirmationUi",true);
        check((boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY,long.class},s,l,System.nanoTime()),"all current L2 views can confirm");
        field(leaderLease,"departureUi",true);
        check(!(boolean)call("sameConfirmationMode",new Class<?>[]{STATE,LOBBY,boolean.class},s,l,true),"old informational consent cannot authorize launch");
        field(memberLease,"departureUi",true);
        check((boolean)call("sameConfirmationMode",new Class<?>[]{STATE,LOBBY,boolean.class},s,l,true),"all members negotiated launch");
        field(leaderLease,"departureUi",false);field(memberLease,"departureUi",false);
        field(memberLease,"open",false);
        check(!(boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY,long.class},s,l,System.nanoTime()),"closed view blocks grant");
        map(s,"leases").clear();
        Object lease=newObj(LEASE,new Class<?>[]{});
        field(lease,"open",true);field(lease,"confirmationUi",true);field(lease,"view",UUID.randomUUID().toString());
        int before=(int)field(l,"revision");
        call("closeView",new Class<?>[]{STATE,UUID.class,LEASE},s,member,lease);
        check((int)field(l,"revision")==before+1,"close/expiry increments revision");
        check(choices(l).stream().noneMatch(PrepLobbyAgreement.Choice::confirmed),"close invalidates all");
        check(!(boolean)field(lease,"open")&&!(boolean)field(lease,"confirmationUi"),"lease retired");
        all(l);
        call("leave",new Class<?>[]{STATE,UUID.class},s,member);
        check(!map(s,"members").containsKey(member)&&choices(l).size()==1,"leave removed");
        check(choices(l).stream().noneMatch(c->c.ready()||c.confirmed()),"leave resets survivor");
        add(s,l,member,"Member");all(l);
        map(s,"leases").put(member,lease);
        call("drop",new Class<?>[]{STATE,UUID.class},s,member);
        check(!map(s,"leases").containsKey(member)&&!map(s,"members").containsKey(member),"disconnect removes lease and membership");
        check(choices(l).stream().noneMatch(c->c.ready()||c.confirmed()),"disconnect invalidates survivor");
        add(s,l,member,"Member");
        check(choices(l).stream().noneMatch(c->c.ready()||c.confirmed()),"rejoin has no old consent");
        all(l);
        call("leave",new Class<?>[]{STATE,UUID.class},s,leader);
        check(map(s,"members").isEmpty()&&map(s,"invites").isEmpty()&&choices(l).isEmpty(),"leader exit dissolves team");
        Object overflow=newObj(LOBBY,new Class<?>[]{UUID.class,UUID.class,UUID.class,String.class},leader,id,code,"Leader");
        map(s,"members").put(leader,overflow);map(s,"invites").put(code,overflow);
        field(overflow,"revision",999_999_999);
        check(!(boolean)call("advance",new Class<?>[]{STATE,LOBBY},s,overflow),"revision overflow rejected");
        check(map(s,"members").isEmpty()&&map(s,"invites").isEmpty(),"overflow dissolved");
        String v=UUID.randomUUID().toString();
        String request="{\"op\":\"confirm\",\"view\":\""+v+"\",\"request\":2,\"epoch\":\""+v+"\",\"revision\":1,\"confirm\":true,\"lobby\":\""+v+"\"}";
        JsonObject parsed=(JsonObject)call("parse",new Class<?>[]{String.class},request);
        check(parsed.size()==7&&parsed.get("confirm").getAsBoolean(),"seven-field L2 packet parses");
        bad("{\"x\":0,\"x\":1}");
        bad("{\"x\":[1]}");
        bad("{\"x\":1.5}");
        bad("{\"a\":1,\"b\":2,\"c\":3,\"d\":4,\"e\":5,\"f\":6,\"g\":7,\"h\":8}");
        succession();
        consistency();
        System.out.println("LifecycleChecks: "+checks+" passed");
    }
}
