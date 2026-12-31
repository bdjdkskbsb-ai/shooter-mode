package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercise the production commit/compensation loop without simulating Minecraft networking. */
public final class DepartureChecks {
    enum Fault { NONE, MOVE, THROW, DRIFT, COMMIT }
    static final class Player implements DepartureBatch.Step {
        final Fault fault;
        int moves, writes;
        Player(Fault fault){this.fault=fault;}
        public boolean move(){
            moves++;
            if(fault==Fault.THROW) throw new IllegalStateException();
            return fault!=Fault.MOVE;
        }
        public boolean arrived(){return fault!=Fault.DRIFT;}
        public void commit(){
            writes++;
            if(fault==Fault.COMMIT) throw new IllegalStateException();
        }
        public void undo(){writes--;}
        public void restore(){moves--;}
    }

    static int cases;
    static void run(int n, int index, Fault fault, int invalidation) {
        var players=new ArrayList<Player>();
        for(int i=0;i<n;i++) players.add(new Player(i==index?fault:Fault.NONE));
        var batch=new DepartureBatch(players);
        boolean expected=n>=2 && n<=4 && fault==Fault.NONE && invalidation==0;
        AtomicInteger checks=new AtomicInteger();
        boolean ok=false;
        try { ok=batch.run(()->checks.incrementAndGet()!=invalidation); }
        catch(IllegalStateException error){
            if(fault!=Fault.THROW && fault!=Fault.COMMIT)throw error;
        }
        if(ok!=expected || batch.run(()->true))throw new AssertionError("outcome or duplicate");
        int target=expected?1:0;
        for(var player:players)if(player.moves!=target || player.writes!=target)
            throw new AssertionError("partial batch "+n+"/"+index+"/"+fault);
        cases++;
    }
    public static void main(String[] args){
        for(int n=0;n<=5;n++)run(n,-1,Fault.NONE,0);
        for(int n=2;n<=4;n++){
            for(int phase=1;phase<=2;phase++)run(n,-1,Fault.NONE,phase);
            for(int i=0;i<n;i++)for(Fault f:Fault.values())if(f!=Fault.NONE)run(n,i,f,0);
        }
        System.out.println(cases+" departure batch scenarios passed");
    }
}
