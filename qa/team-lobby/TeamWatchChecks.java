package dev.shootermode.survival;

import java.util.*;

public final class TeamWatchChecks {
    private static int count;
    private static void check(boolean ok){
        if(!ok)throw new AssertionError("team selection "+count);
        count++;
    }
    public static void main(String[] args){
        UUID a=new UUID(0,1),b=new UUID(0,2),c=new UUID(0,3),d=new UUID(0,4),e=new UUID(0,5);
        TeamWatch w=new TeamWatch();
        check(w.select(a,null,false,id->true)==null);
        w.start(List.of(a,b,c));
        w.start(List.of(d,e));
        check(w.select(a,null,false,id->true)==null);
        w.returned(a);
        check(w.select(a,d,true,id->true).equals(b));
        check(w.select(a,b,true,id->true).equals(c));
        check(w.select(a,c,true,id->true).equals(b));
        check(w.select(a,b,false,id->!id.equals(b)).equals(c));
        check(w.select(a,c,false,id->false)==null);
        w.remove(c);
        check(w.select(a,c,false,id->true).equals(b));
        w.start(List.of(b,d));
        check(w.select(a,b,false,id->true)==null);
        w.returned(b);
        check(w.select(b,null,false,id->true).equals(d));
        w.remove(b);
        w.returned(b);
        check(w.select(b,null,false,id->true)==null);
        w.start(List.of(a,b,c,d));
        w.returned(a);
        w.returned(b);
        check(w.select(a,null,false,id->true).equals(c));
        check(w.select(a,c,true,id->true).equals(d));
        w.remove(a);
        check(w.select(a,c,true,id->true)==null);
        System.out.println("TeamWatchChecks: "+count+" passed");
    }
}
