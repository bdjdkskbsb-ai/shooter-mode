package dev.shootermode.client;

final class AdminPanelLayout {
    static final int PAD = 12;
    static final int GAP = 4;
    static final int LINE = 21;

    private AdminPanelLayout() {
    }

    static AdminPanelLayout.Header header(int i, int j, int k) {
        int l = Math.max(1, Math.min(k, (i - 24 + 4) / 68));
        int m = (k + l - 1) / l;
        return new AdminPanelLayout.Header(l, m, 37 + m * 21, j - 19);
    }

    static int columnsWidth(int i, int j) {
        return Math.max(1, (i - 24 - (j - 1) * 4) / j);
    }

    static AdminPanelLayout.Controls controls(int i, boolean bl, boolean bl1, int... j) {
        if (j.length == 0) {
            return new AdminPanelLayout.Controls(i, 7, 22, new int[0], new int[0], new int[0]);
        } else {
            int[] k = new int[j.length];
            int[] l = new int[j.length];
            int[] m = new int[j.length];
            int n = 0;

            for (int o = 0; o < m.length; o++) {
                m[o] = Math.max(1, Math.min(i, j[o]));
                n += m[o] + (o == 0 ? 0 : 4);
            }

            boolean bl2 = bl && !bl1 && i - n - 4 >= 120;
            int p = bl2 ? i - n - 4 : i;
            int q = bl2 ? i - n : 0;
            int r = bl && !bl2 ? 17 : 0;

            for (int s = 0; s < m.length; s++) {
                if (q > 0 && q + m[s] > i) {
                    q = 0;
                    r += 21;
                }

                k[s] = q;
                l[s] = r + 3;
                q += m[s] + 4;
            }

            return new AdminPanelLayout.Controls(p, bl2 ? 7 : 4, r + 21 + 2, k, l, m);
        }
    }

    static boolean wideMap(int i, int j) {
        return i >= 380 && j >= 210;
    }

    record Controls(int labelWidth, int labelY, int height, int[] xs, int[] ys, int[] widths) {
    }

    record Header(int columns, int lines, int top, int bottom) {
    }
}
