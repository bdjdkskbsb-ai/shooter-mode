package dev.shootermode.survival;

import com.google.gson.JsonObject;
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
        field(leaderLease,"open",true);field(leaderLease,"confirmationUi",true);
        Object memberLease=newObj(LEASE,new Class<?>[]{});
        field(memberLease,"open",true);
        map(s,"leases").put(leader,leaderLease);map(s,"leases").put(member,memberLease);
        check(!(boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY},s,l),"mixed L1/L2 blocks consent grant");
        field(memberLease,"confirmationUi",true);
        check((boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY},s,l),"all current L2 views can confirm");
        field(memberLease,"open",false);
        check(!(boolean)call("confirmationAvailable",new Class<?>[]{STATE,LOBBY},s,l),"closed view blocks grant");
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
        System.out.println("LifecycleChecks: "+checks+" passed");
    }
}
