package dev.shootermode.survival;

import java.util.List;
import java.util.function.BooleanSupplier;

/** Server-thread, single-use batch. Include a failing step in compensation even if it threw. */
final class DepartureBatch {
    interface Step {
        boolean move();
        boolean arrived();
        void commit();
        void undo();
        void restore();
    }

    private final List<? extends Step> steps;
    private boolean attempted;
    DepartureBatch(List<? extends Step> steps) { this.steps=List.copyOf(steps); }

    boolean run(BooleanSupplier current) {
        if (attempted || steps.size()<2 || steps.size()>4) return false;
        attempted=true;
        if (!current.getAsBoolean()) return false;
        int moved=0, written=0;
        boolean committed=false;
        try {
            for (Step step:steps) {
                moved++;
                if (!step.move()) return false;
            }
            if (!current.getAsBoolean() || !steps.stream().allMatch(Step::arrived)) return false;
            for (Step step:steps) {
                written++;
                step.commit();
            }
            committed=true;
            return true;
        } finally {
            if (!committed) {
                RuntimeException failure=null;
                for (int i=written-1;i>=0;i--) {
                    try { steps.get(i).undo(); }
                    catch (RuntimeException ex) { failure=ex; }
                }
                for (int i=moved-1;i>=0;i--) {
                    try { steps.get(i).restore(); }
                    catch (RuntimeException ex) { failure=ex; }
                }
                if (failure!=null) throw failure;
            }
        }
    }
}
