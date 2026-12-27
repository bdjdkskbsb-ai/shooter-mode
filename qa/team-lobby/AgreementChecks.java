package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.List;

/** No Minecraft or network required: tests only session-neutral consent invariants. */
public final class AgreementChecks {
    private static int checks;
    private static void check(boolean ok, String label) {
        checks++;
        if (!ok) throw new AssertionError(label);
    }
    private static void rejected(Runnable action, String label) {
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) {
            check(true,label); return;
        }
        check(false,label);
    }
    private static List<PrepLobbyAgreement.Choice> roster(int n) {
        var list=new ArrayList<PrepLobbyAgreement.Choice>();
        for(int i=0;i<n;i++)list.add(new PrepLobbyAgreement.Choice());
        return list;
    }
    private static void readyAll(List<PrepLobbyAgreement.Choice> cs) {
        for(var c:cs)PrepLobbyAgreement.setReady(cs,c,true);
    }
    private static void confirmAll(List<PrepLobbyAgreement.Choice> cs) {
        for(var c:cs)PrepLobbyAgreement.confirm(cs,c,true);
    }
    public static void main(String[] args) {
        check(!PrepLobbyAgreement.allReady(roster(0)),"empty not ready");
        check(!PrepLobbyAgreement.allConfirmed(roster(0)),"empty not confirmed");
        for(int n=1;n<=4;n++) {
            var cs=roster(n);
            check(!PrepLobbyAgreement.allReady(cs),"initial-ready "+n);
            check(!PrepLobbyAgreement.allConfirmed(cs),"initial-confirm "+n);
            rejected(()->PrepLobbyAgreement.confirm(cs,cs.get(0),true),"early-confirm "+n);
            for(int i=0;i<n;i++){
                PrepLobbyAgreement.setReady(cs,cs.get(i),true);
                check(PrepLobbyAgreement.allReady(cs)==(i==n-1),"sequential-ready "+n+"/"+i);
                check(!PrepLobbyAgreement.allConfirmed(cs),"not implicitly confirmed");
            }
            for(int i=0;i<n;i++){
                PrepLobbyAgreement.confirm(cs,cs.get(i),true);
                check(PrepLobbyAgreement.allConfirmed(cs)==(i==n-1),"sequential-confirm "+n+"/"+i);
            }
            check(PrepLobbyAgreement.allConfirmed(cs),"all-confirmed "+n);
            PrepLobbyAgreement.setReady(cs,cs.get(0),true);
            check(PrepLobbyAgreement.allConfirmed(cs),"idempotent ready does not revoke");
            PrepLobbyAgreement.confirm(cs,cs.get(0),true);
            check(PrepLobbyAgreement.allConfirmed(cs),"idempotent confirmation");
            PrepLobbyAgreement.confirm(cs,cs.get(0),false);
            check(PrepLobbyAgreement.allReady(cs),"withdrawal keeps Ready");
            check(cs.stream().noneMatch(PrepLobbyAgreement.Choice::confirmed),"withdrawal clears all confirmations");
            confirmAll(cs);
            PrepLobbyAgreement.setReady(cs,cs.get(0),false);
            check(!PrepLobbyAgreement.allReady(cs),"ready withdrawal");
            check(cs.stream().noneMatch(PrepLobbyAgreement.Choice::confirmed),"ready withdrawal clears all confirmations");
            PrepLobbyAgreement.setReady(cs,cs.get(0),true);
            check(!PrepLobbyAgreement.allConfirmed(cs),"new ready round cannot reuse consent");
            confirmAll(cs);
            PrepLobbyAgreement.clearConfirmations(cs);
            check(PrepLobbyAgreement.allReady(cs)&&!PrepLobbyAgreement.allConfirmed(cs),"rotation invalidates confirmations only");
            PrepLobbyAgreement.resetReadiness(cs);
            check(cs.stream().noneMatch(c->c.ready()||c.confirmed()),"roster change resets all flags");
            readyAll(cs);confirmAll(cs);
            rejected(()->PrepLobbyAgreement.confirm(cs,new PrepLobbyAgreement.Choice(),true),"outsider confirmation");
            rejected(()->PrepLobbyAgreement.setReady(cs,new PrepLobbyAgreement.Choice(),true),"outsider ready");
            check(PrepLobbyAgreement.allConfirmed(cs),"outsider cannot change flags");
        }
        check(PrepLobbyAgreement.acceptsRevision(5,5,false),"current grant");
        check(!PrepLobbyAgreement.acceptsRevision(4,5,false),"stale grant refused");
        check(PrepLobbyAgreement.acceptsRevision(4,5,true),"bound stale withdrawal accepted");
        check(!PrepLobbyAgreement.acceptsRevision(6,5,true),"future withdrawal rejected");
        check(!PrepLobbyAgreement.acceptsRevision(0,5,true),"zero withdrawal rejected");
        check(!PrepLobbyAgreement.acceptsRevision(4,5,false),"unbound stale legacy rejected");
        System.out.println("AgreementChecks: "+checks+" passed");
    }
}
