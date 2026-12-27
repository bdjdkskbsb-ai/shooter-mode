package dev.shootermode.survival;

import java.util.Collection;

/**
 * Session-only consent flags for the social preparation lobby. A completed
 * agreement is informational: this class has no session-transition capability.
 */
final class PrepLobbyAgreement {
    private PrepLobbyAgreement() {}

    static final class Choice {
        private boolean ready;
        private boolean confirmed;

        boolean ready() { return ready; }
        boolean confirmed() { return confirmed; }
    }

    static boolean allReady(Collection<Choice> choices) {
        return !choices.isEmpty() && choices.stream().allMatch(Choice::ready);
    }

    static boolean allConfirmed(Collection<Choice> choices) {
        return allReady(choices) && choices.stream().allMatch(Choice::confirmed);
    }

    /** Callers must verify the view and exact lobby before allowing a withdrawal. */
    static boolean acceptsRevision(int given, int current, boolean withdrawal) {
        return given == current || withdrawal && given > 0 && given < current;
    }

    /** Changes in the set of ready members invalidate every prior confirmation. */
    static void setReady(Collection<Choice> choices, Choice actor, boolean value) {
        requireMember(choices, actor);
        if (actor.ready != value) {
            clearConfirmations(choices);
            actor.ready = value;
        }
    }

    /** A confirmation is possible only for the current entirely ready roster. */
    static void confirm(Collection<Choice> choices, Choice actor, boolean value) {
        requireMember(choices, actor);
        if (!allReady(choices)) throw new IllegalStateException("Roster is not ready");
        if (value) actor.confirmed = true;
        else if (actor.confirmed) clearConfirmations(choices);
    }

    static void clearConfirmations(Collection<Choice> choices) {
        for (Choice choice : choices) choice.confirmed = false;
    }

    static void resetReadiness(Collection<Choice> choices) {
        for (Choice choice : choices) {
            choice.ready = false;
            choice.confirmed = false;
        }
    }

    private static void requireMember(Collection<Choice> choices, Choice actor) {
        if (actor == null || !choices.contains(actor)) throw new IllegalArgumentException("Not a member");
    }
}
