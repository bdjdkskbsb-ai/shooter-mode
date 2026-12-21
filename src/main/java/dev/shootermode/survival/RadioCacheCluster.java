package dev.shootermode.survival;

import dev.shootermode.survival.journal.ExplorationJournal;
import java.util.List;
import net.minecraft.core.BlockPos;

final class RadioCacheCluster {
    static final int ANCHOR_SPACING = 224;
    static final int MAX_ANCHORS = 512;
    private static final int[] SEARCH_RADII = new int[]{0, 20, 45};

    private RadioCacheCluster() {
    }

    static int wanted(int i) {
        return i < 2 ? 3 : (i < 12 ? 2 : 1);
    }

    static boolean anchorClear(BlockPos blockPos, List<BlockPos> list) {
        return list.stream()
            .noneMatch(blockPos2 -> distance(blockPos.m_123341_(), blockPos.m_123343_(), blockPos2.m_123341_(), blockPos2.m_123343_()) < 50176L);
    }

    static boolean separate(BlockPos blockPos, BlockPos blockPos1) {
        for (int i : SEARCH_RADII) {
            ExplorationJournal.SearchArea searchArea = ExplorationJournal.cacheSearchArea(blockPos, i);
            if (searchArea == null) {
                return false;
            }

            for (int j : SEARCH_RADII) {
                ExplorationJournal.SearchArea searchArea1 = ExplorationJournal.cacheSearchArea(blockPos1, j);
                if (searchArea1 == null || distance(searchArea.x(), searchArea.z(), searchArea1.x(), searchArea1.z()) <= (long)(i + j) * (i + j)) {
                    return false;
                }
            }
        }

        return true;
    }

    private static long distance(int i, int j, int k, int l) {
        long m = (long)i - k;
        long n = (long)j - l;
        return m * m + n * n;
    }
}
