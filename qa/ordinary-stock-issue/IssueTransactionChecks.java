package dev.shootermode.survival;

/** Tests the production transaction control flow with a deliberately inert state model.
 * These are not Minecraft/Forge runtime tests. */
public final class IssueTransactionChecks {
    private static int checks;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    private static final class State {
        int bread=3, destination=0, other=17, anchor=14, balance=123, commits=0;
        String otherNbt="tagged";
        void restore(){bread=3;destination=0;other=17;anchor=14;balance=123;otherNbt="tagged";}
        boolean original(){return bread==3&&destination==0&&other==17&&anchor==14&&balance==123&&otherNbt.equals("tagged");}
        boolean expected(){return bread==1&&destination==2&&other==17&&anchor==14&&balance==123&&otherNbt.equals("tagged");}
    }
    public static void main(String[] args){
        State s=new State();
        var r=IssueTransaction.run(()->s.destination=2,()->s.destination==2,()->{s.commits++;s.bread=1;return true;},s::expected,s::restore,s::original);
        check(r==IssueTransaction.Result.COMMITTED&&s.expected()&&s.commits==1,"success");
        for(int mode=0;mode<7;mode++) {
            State x=new State();final int m=mode;
            var result=IssueTransaction.run(()->{x.destination=2;if(m==0) throw new IllegalStateException();if(m==1)x.otherNbt="changed";},
                 ()->m!=1&&m!=2,()->{x.commits++;x.bread=1;if(m==3)return false;if(m==4)throw new IllegalStateException();return true;},
                 ()->{if(m==5)x.other=99;if(m==6)x.balance=999;return x.expected();},x::restore,x::original);
            check(result==IssueTransaction.Result.REFUSED&&x.original(),"failure mode "+mode);
            check((mode<=2?x.commits==0:x.commits==1),"commit gating "+mode);
        }
        State x=new State();
        check(IssueTransaction.run(()->x.destination=2,()->false,()->false,()->false,()->{},x::original)==IssueTransaction.Result.ROLLBACK_FAILED,"incomplete rollback surfaced");
        check(IssueTransaction.run(()->x.destination=2,()->false,()->false,()->false,()->{throw new IllegalStateException();},x::original)==IssueTransaction.Result.ROLLBACK_FAILED,"throwing rollback surfaced");
        System.out.println("IssueTransaction control-flow: "+checks+" checks passed (synthetic state, not Forge)");
    }
}
