package dev.shootermode.survival.pack;

import dev.shootermode.survival.WarehouseGrid;
import dev.shootermode.survival.pack.PackGridRules.Entry;
import dev.shootermode.survival.pack.PackGridRules.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Run with a stock JDK 17. The reference occupancy map deliberately uses individual cells. */
public final class GridChecks {
    private static int checks;
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);

    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name + " at " + checks);
        checks++;
    }

    private static boolean fits(int rows, List<Entry> entries) {
        boolean[][] used = new boolean[rows][9];
        for (Entry e : entries) {
            int w = e.rotated() ? e.size().height() : e.size().width();
            int h = e.rotated() ? e.size().width() : e.size().height();
            for (int dy = 0; dy < h; dy++) {
                for (int dx = 0; dx < w; dx++) {
                    int x = e.column() + dx, y = e.row() + dy;
                    if (x < 0 || y < 0 || x >= 9 || y >= rows || used[y][x]) return false;
                    used[y][x] = true;
                }
            }
        }
        return true;
    }

    private static void pack(int rows) {
        for (int w = 1; w <= 5; w++) for (int h = 1; h <= 2; h++) {
            Size size = new Size(w, h);
            var origin = new Entry(A, 0, 0, size, false);
            var fixed = new Entry(B, 5, 1, new Size(2, 2), false);
            var initial = new ArrayList<>(List.of(origin, fixed));
            check(PackGridRules.valid(rows, initial), "initial");
            for (boolean turn : List.of(false, true)) {
                Entry first = null;
                for (int y = -1; y <= rows; y++) for (int x = -1; x <= 9; x++) {
                    var candidate = new Entry(A, x, y, size, turn);
                    var expected = List.of(candidate, fixed);
                    boolean valid = fits(rows, expected);
                    if (valid && first == null) first = candidate;
                    check(PackGridRules.valid(rows, expected) == valid, "occupancy");
                    var next = PackGridRules.move(rows, initial, A, x, y, turn);
                    check(next.isPresent() == valid, "acceptance");
                    check(next.isEmpty() || next.get().equals(expected), "identity and orientation");
                    check(initial.equals(List.of(origin, fixed)), "source mutation");
                }
                var found = PackGridRules.find(rows, List.of(fixed), A, size, turn);
                check(java.util.Objects.equals(first, found.orElse(null)), "first free cell");
            }
            check(PackGridRules.move(rows, List.of(fixed), A, 0, 0, false).isEmpty(), "unknown id");
            check(!PackGridRules.valid(rows, List.of(origin, new Entry(A, 8, 0, new Size(1, 1), false))), "duplicate id");
        }
        check(!PackGridRules.valid(rows, List.of(new Entry(A, Integer.MAX_VALUE, 0, new Size(5, 2), false))), "overflow");
    }

    private static void warehouse() {
        for (int i = 1; i <= 108; i++) {
            var pos = WarehouseGrid.Pos.decode(i);
            check(pos != null && pos.encode() == i, "position encoding");
        }
        check(WarehouseGrid.Pos.decode(0) == null && WarehouseGrid.Pos.decode(109) == null, "encoding bounds");
        var other = new WarehouseGrid.Pos(4, 1, false);
        var initial = Map.of("@52_00", new WarehouseGrid.Pos(0, 0, true), "field-r", other);
        check(WarehouseGrid.valid(initial), "warehouse setup");
        for (boolean turn : List.of(false, true)) {
            for (int y = -1; y <= 6; y++) for (int x = -1; x <= 9; x++) {
                var target = new WarehouseGrid.Pos(x, y, turn);
                boolean expected = fits(6, List.of(new Entry(A, x, y, new Size(5, 2), turn),
                    new Entry(B, other.x(), other.y(), new Size(4, 2), false)));
                check(WarehouseGrid.canMove(initial, "@52_00", target) == expected, "warehouse collision");
            }
        }
        check(WarehouseGrid.size("@31_00", false).equals(new WarehouseGrid.Size(3, 1)), "legacy encoded footprint");
        check(!WarehouseGrid.canMove(initial, "missing", other), "absent stock");
    }

    public static void main(String[] args) {
        pack(3);
        pack(4);
        warehouse();
        System.out.println("GridChecks PASS " + checks);
    }
}
