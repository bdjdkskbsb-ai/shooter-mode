package dev.shootermode.survival;

import java.util.Objects;
import java.util.UUID;

/**
 * Detached, session-local model for leaving and returning to the preparation UI.
 * Not a world transition, network handler, permission, camera or player controller.
 * No production caller is wired: a future adapter must derive the scope from the
 * authoritative session, serialize actions and discard the state when eligibility ends.
 */
final class PrepWaitingState {
    enum Phase { PREPARATION, WAITING, CLOSED }
    enum Action { WAIT, RETURN }
    enum Outcome { APPLIED, WRONG_SCOPE, STALE, WRONG_PHASE, CLOSED, EXHAUSTED, INVALID }

    /** The instance must be replaced on every new preparation lifetime, including reconnect. */
    record Scope(UUID owner, long worldSession, UUID instance) {
        Scope {
            Objects.requireNonNull(owner, "owner");
            Objects.requireNonNull(instance, "instance");
        }
    }

    record Result(PrepWaitingState state, Outcome outcome) {}

    private final Scope scope;
    private final Phase phase;
    private final long revision;

    private PrepWaitingState(Scope scope, Phase phase, long revision) {
        this.scope = Objects.requireNonNull(scope);
        this.phase = Objects.requireNonNull(phase);
        this.revision = revision;
    }

    static PrepWaitingState begin(Scope trustedScope) {
        return new PrepWaitingState(trustedScope, Phase.PREPARATION, 1);
    }

    Phase phase() { return phase; }
    long revision() { return revision; }

    /** The caller supplies authoritative scope, not an identity selected by a client.
     * Each accepted step requires the current revision; a replay cannot change state.
     * The result is a proposed immutable value, not a commit to a live game session. */
    Result apply(Scope trustedScope, long expectedRevision, Action action) {
        if (!scope.equals(trustedScope)) return refused(Outcome.WRONG_SCOPE);
        if (phase == Phase.CLOSED) return refused(Outcome.CLOSED);
        if (expectedRevision != revision) return refused(Outcome.STALE);
        if (action == null) return refused(Outcome.INVALID);
        Phase next = switch (action) {
            case WAIT -> phase == Phase.PREPARATION ? Phase.WAITING : null;
            case RETURN -> phase == Phase.WAITING ? Phase.PREPARATION : null;
        };
        if (next == null) return refused(Outcome.WRONG_PHASE);
        if (revision == Long.MAX_VALUE) return refused(Outcome.EXHAUSTED);
        return new Result(new PrepWaitingState(scope, next, revision + 1), Outcome.APPLIED);
    }

    /** Lifecycle invalidation is terminal. A retired instance must never be reused. */
    PrepWaitingState close(Scope trustedScope) {
        if (!scope.equals(trustedScope) || phase == Phase.CLOSED) return this;
        return new PrepWaitingState(scope, Phase.CLOSED, revision == Long.MAX_VALUE ? revision : revision + 1);
    }

    private Result refused(Outcome outcome) { return new Result(this, outcome); }
}
