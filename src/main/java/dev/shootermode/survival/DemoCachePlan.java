package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;

final class DemoCachePlan {
    private DemoCachePlan() {
    }

    static List<DemoCachePlan.DemoPair> pairs(BlockPos blockPos, List<DemoCachePlan.DemoSpot> list, List<DemoCachePlan.DemoSpot> list1) {
        var arrayList = new ArrayList<>(list);
        arrayList.addAll(list1);
        ArrayList arrayList1 = new ArrayList();

        for (DemoCachePlan.DemoSpot demoSpot : arrayList) {
            for (DemoCachePlan.DemoSpot demoSpot1 : arrayList) {
                double d = demoSpot.at().m_123331_(demoSpot1.at());
                if (!(d < 144.0) && !(d > 6400.0) && !(demoSpot.at().m_123331_(blockPos) > 4225.0) && !(demoSpot1.at().m_123331_(blockPos) > 4225.0)) {
                    arrayList1.add(new DemoCachePlan.DemoPair(demoSpot, demoSpot1));
                }
            }
        }

        arrayList1.sort(
            Comparator.<DemoCachePlan.DemoPair>comparingInt(demoPair -> (demoPair.stock().outdoor() ? 1 : 0) + (demoPair.pda().outdoor() ? 1 : 0))
                .thenComparingDouble(demoPair -> Math.max(demoPair.stock().at().m_123331_(blockPos), demoPair.pda().at().m_123331_(blockPos)))
        );
        return List.copyOf(arrayList1);
    }

    record DemoPair(DemoCachePlan.DemoSpot stock, DemoCachePlan.DemoSpot pda) {
    }

    record DemoSpot(BlockPos at, boolean outdoor) {
    }
}
