package dev.shootermode.survival;

import java.lang.reflect.Constructor;
import java.util.UUID;
import static dev.shootermode.survival.PrepWaitingState.*;

/** Plain JVM checks: no game world, packets, camera, or player data. */
public final class WaitingChecks {
    private static int checks;
    private static void check(boolean value, String label) {
        checks++;
        if (!value) throw new AssertionError(label);
    }
    private static void reject(PrepWaitingState state, Scope scope, long revision, Action action, Outcome outcome) {
        var result = state.apply(scope, revision, action);
        check(result.state() == state && result.outcome() == outcome, "refusal unchanged: " + outcome);
    }
    private static PrepWaitingState step(PrepWaitingState state, Scope scope, Action action, Phase next) {
        long before = state.revision();
        Phase old = state.phase();
        var result = state.apply(scope, before, action);
        check(result.outcome() == Outcome.APPLIED, "accepted step");
        check(result.state() != state && result.state().phase() == next, "new immutable phase");
        check(result.state().revision() == before + 1, "one revision");
        check(state.revision() == before && state.phase() == old, "source unchanged");
        reject(result.state(), scope, before, action, Outcome.STALE);
        return result.state();
    }
    private static Scope scope(int player, long world, int instance) {
        return new Scope(new UUID(1, player), world, new UUID(2, instance));
    }
    public static void main(String[] args) throws Exception {
        for (int count = 1; count <= 4; count++) {
            Scope[] scopes = new Scope[count];
            PrepWaitingState[] states = new PrepWaitingState[count];
            for (int i = 0; i < count; i++) {
                scopes[i] = scope(i + 1, 7, 1);
                states[i] = PrepWaitingState.begin(scopes[i]);
                check(states[i].phase() == Phase.PREPARATION && states[i].revision() == 1, "fresh preparation");
            }
            for (int i = 0; i < count; i++) {
                Scope own = scopes[i];
                PrepWaitingState start = states[i];
                reject(start, own, 1, Action.RETURN, Outcome.WRONG_PHASE);
                reject(start, own, 0, Action.WAIT, Outcome.STALE);
                reject(start, own, 2, Action.WAIT, Outcome.STALE);
                reject(start, own, 1, null, Outcome.INVALID);
                reject(start, null, 1, Action.WAIT, Outcome.WRONG_SCOPE);
                reject(start, scope(i + 1, 8, 1), 1, Action.WAIT, Outcome.WRONG_SCOPE);
                reject(start, scope(i + 1, 7, 2), 1, Action.WAIT, Outcome.WRONG_SCOPE);
                for (int j = 0; j < count; j++) if (i != j)
                    reject(start, scopes[j], 1, Action.WAIT, Outcome.WRONG_SCOPE);
                PrepWaitingState waiting = step(start, own, Action.WAIT, Phase.WAITING);
                reject(waiting, own, waiting.revision(), Action.WAIT, Outcome.WRONG_PHASE);
                for (int j = 0; j < count; j++) if (i != j)
                    check(states[j].phase() == Phase.PREPARATION && states[j].revision() == 1, "other players unchanged");
                PrepWaitingState returned = step(waiting, own, Action.RETURN, Phase.PREPARATION);
                reject(returned, own, returned.revision(), Action.RETURN, Outcome.WRONG_PHASE);
                PrepWaitingState second = step(returned, own, Action.WAIT, Phase.WAITING);
                reject(second, own, waiting.revision(), Action.RETURN, Outcome.STALE);
                check(second.close(scope(i + 1, 8, 1)) == second, "wrong lifecycle scope unchanged");
                PrepWaitingState retired = second.close(own);
                check(retired.phase() == Phase.CLOSED && retired.revision() == second.revision() + 1, "terminal close");
                check(retired.close(own) == retired, "idempotent close");
                reject(retired, own, retired.revision(), Action.RETURN, Outcome.CLOSED);
                reject(retired, own, retired.revision(), Action.WAIT, Outcome.CLOSED);
                check(start.close(own).phase() == Phase.CLOSED, "close from preparation");
                Scope newScope = scope(i + 1, 7, 2);
                PrepWaitingState rejoined = PrepWaitingState.begin(newScope);
                reject(rejoined, own, 1, Action.WAIT, Outcome.WRONG_SCOPE);
                check(rejoined.phase() == Phase.PREPARATION, "reconnect does not restore waiting");
                step(rejoined, newScope, Action.WAIT, Phase.WAITING);
            }
        }
        // Synthesize the otherwise impractical revision boundary, without a game session.
        Scope own = scope(1, 7, 1);
        Constructor<PrepWaitingState> ctor = PrepWaitingState.class.getDeclaredConstructor(Scope.class, Phase.class, long.class);
        ctor.setAccessible(true);
        PrepWaitingState last = ctor.newInstance(own, Phase.PREPARATION, Long.MAX_VALUE - 1);
        PrepWaitingState full = step(last, own, Action.WAIT, Phase.WAITING);
        reject(full, own, Long.MAX_VALUE, Action.RETURN, Outcome.EXHAUSTED);
        PrepWaitingState closed = full.close(own);
        check(closed.phase() == Phase.CLOSED && closed.revision() == Long.MAX_VALUE, "close without wrap");
        reject(closed, own, Long.MAX_VALUE, Action.RETURN, Outcome.CLOSED);
        System.out.println("WaitingChecks: " + checks + " passed");
    }
}
