package dev.shootermode.survival;

import java.util.function.BooleanSupplier;

/** A synchronous transaction boundary. A failed stage, guard or commit always attempts
 * and verifies restoration; an unsuccessful rollback must never be reported as a normal refusal. */
final class IssueTransaction {
    enum Result { COMMITTED, REFUSED, ROLLBACK_FAILED }
    private IssueTransaction() {}

    static Result run(Runnable stage, BooleanSupplier staged, BooleanSupplier commit,
                      BooleanSupplier verified, Runnable rollback, BooleanSupplier restored) {
        try {
            stage.run();
            if (staged.getAsBoolean() && commit.getAsBoolean() && verified.getAsBoolean()) return Result.COMMITTED;
        } catch (RuntimeException failed) {
            // No success acknowledgement until the entire expected state is verified.
        }
        try {
            rollback.run();
            return restored.getAsBoolean() ? Result.REFUSED : Result.ROLLBACK_FAILED;
        } catch (RuntimeException failed) {
            return Result.ROLLBACK_FAILED;
        }
    }
}
