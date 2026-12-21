package dev.shootermode.client;

final class LootLayout {
    static final int CHEST = 0;
    static final int SHULKER = 1;
    static final int HOPPER = 2;
    static final int DISPENSER = 3;
    static final int STEP = 18;
    static final int PAD = 6;
    static final int INNER = 5;
    static final int GAP = 8;
    static final int LOOT_Y = 35;
    final int width;
    final int height;
    final int leftWidth;
    final int rightX;
    final int rightWidth;
    final int pCols;
    final int cCols;
    final int loot;
    final int gearX;
    final int gearY;
    final int packX;
    final int packY;
    final int legendY;
    final boolean compact;
    final int[] sx;
    final int[] sy;
    final LootLayout.Zone[] zones;

    private LootLayout(int i, int j, int k, boolean bl) {
        this.loot = k;
        this.compact = bl;
        this.pCols = i;
        this.cCols = j;
        this.leftWidth = 10 + i * 18;
        this.rightX = 6 + this.leftWidth + 8;
        this.rightWidth = 10 + Math.max(90, j * 18);
        this.width = this.rightX + this.rightWidth + 6;
        this.sx = new int[k + 36];
        this.sy = new int[k + 36];
        this.zones = new LootLayout.Zone[4];
        byte b = 11;
        this.gearX = b;
        this.gearY = 35;
        this.packX = bl ? b + 90 : b;
        this.packY = bl ? this.gearY + 5 : 55;

        for (int l = 0; l < k; l++) {
            this.put(l, l, j, this.rightX + (this.rightWidth - j * 18) / 2, 35);
        }

        if (bl) {
            byte c = 54;

            for (int m = 0; m < 36; m++) {
                this.put(k + m, m, i, b, c);
            }

            this.legendY = c + 18 * ceil(36, i);
            this.height = Math.max(this.legendY + 9, 35 + 18 * ceil(k, j)) + 4;
        } else {
            int s = 66;
            int t = k;

            for (int n = 0; n < 4; n++) {
                int o = new int[]{4, 8, 15, 9}[n];
                int p = n == 0 ? 4 : (n == 1 ? Math.min(4, i) : i);
                if (n == 0 && i >= 8) {
                    this.zones[0] = new LootLayout.Zone(b - 2, s, i >= 9 ? 76 : 73, 50);
                    this.zones[1] = new LootLayout.Zone(b + 72 + 2, s, 75, 50);

                    for (int u = 0; u < 4; u++) {
                        this.put(t + u, u, 4, b, s + 12);
                    }

                    for (int v = 0; v < 8; v++) {
                        this.put(t + 4 + v, v, 4, b + 72 + 3, s + 12);
                    }

                    t += 12;
                    s += 53;
                    n++;
                } else {
                    int q = 13 + 18 * ceil(o, p);
                    this.zones[n] = new LootLayout.Zone(b - 2, s, i * 18 + 3, q);

                    for (int r = 0; r < o; r++) {
                        this.put(t + r, r, p, b, s + 12);
                    }

                    t += o;
                    s += q + 3;
                }
            }

            this.legendY = -1;
            this.height = Math.max(s, 35 + 18 * ceil(k, j)) + 11;
        }
    }

    private void put(int i, int j, int k, int l, int m) {
        this.sx[i] = l + j % k * 18;
        this.sy[i] = m + j / k * 18;
    }

    private static int ceil(int i, int j) {
        return (i + j - 1) / j;
    }

    static int group(int i) {
        return i < 4 ? 0 : (i < 12 ? 1 : (i < 27 ? 2 : 3));
    }

    static boolean countMatches(int i, int j) {
        return switch (i) {
            case 0 -> j >= 9 && j <= 54 && j % 9 == 0;
            case 1 -> j == 27;
            case 2 -> j == 5;
            case 3 -> j == 9;
            default -> false;
        };
    }

    static LootLayout fit(int i, int j, int k, int l) {
        if (!countMatches(l, k)) {
            return null;
        } else {
            int m = l == 3 ? 3 : 5;
            int n = l == 3 ? 3 : (l == 2 ? 5 : 9);
            LootLayout lootLayout = null;
            int o = -1;

            for (boolean bl : new boolean[]{false, true}) {
                for (int p = bl ? 6 : 5; p <= 9; p++) {
                    for (int q = m; q <= n; q++) {
                        LootLayout lootLayout1 = new LootLayout(p, q, k, bl);
                        if (lootLayout1.width + 8 <= i && lootLayout1.height + 4 <= j) {
                            int r = (bl ? 0 : 200) + (p + q) * 10 + (q == 9 ? 8 : 0) + (p == 9 ? 6 : 0);
                            if (r > o) {
                                lootLayout = lootLayout1;
                                o = r;
                            }
                        }
                    }
                }
            }

            return lootLayout;
        }
    }

    record Zone(int x, int y, int w, int h) {
    }
}
