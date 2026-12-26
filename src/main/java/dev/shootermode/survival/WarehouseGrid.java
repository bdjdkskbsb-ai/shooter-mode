package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;

public final class WarehouseGrid {
    public static final int COLS = 9;
    public static final int ROWS = 6;
    private static final int AREA = 54;

    private WarehouseGrid() {
    }

    public static WarehouseGrid.Size size(String string, boolean bl) {
        WarehouseGrid.Size size = shape(string);
        if (size == null) throw new IllegalArgumentException("unknown warehouse footprint");
        return bl ? new WarehouseGrid.Size(size.h(), size.w()) : size;
    }

    private static WarehouseGrid.Size shape(String string) {
        if (string == null) return null;
        if (string.length() == 6 && string.charAt(0) == '@' && string.charAt(3) == '_') {
            int i = string.charAt(1) - '0';
            int j = string.charAt(2) - '0';
            if (i >= 1 && i <= 9 && j >= 1 && j <= 9) {
                return new WarehouseGrid.Size(i, j);
            }
        }
        return catalogSize(string);
    }

    /** A catalog footprint is trusted only for an explicitly known descriptor. */
    static WarehouseGrid.Size catalogSize(String id) {
        if (StarterShop.knownLegacy(id)) return legacySize(id);
        StarterShop.Extension extension = StarterShop.extension(id);
        return extension == null ? null : new WarehouseGrid.Size(extension.width(), extension.height());
    }

    /** Frozen Alpha122 purchased-row dimensions. New catalog dimensions must not alter these. */
    static WarehouseGrid.Size legacySize(String id) {
        return switch (id) {
            case "field-r" -> new WarehouseGrid.Size(4, 2);
            case "field-s", "knife" -> new WarehouseGrid.Size(3, 1);
            case "side", "pda", "radio" -> new WarehouseGrid.Size(2, 1);
            case "pack", "pro-torso", "pro-legs" -> new WarehouseGrid.Size(2, 2);
            case "pro-head", "pro-feet", "med" -> new WarehouseGrid.Size(2, 1);
            default -> new WarehouseGrid.Size(1, 1);
        };
    }

    private static long mask(String string, WarehouseGrid.Pos pos) {
        if (pos == null) {
            return 0L;
        } else {
            WarehouseGrid.Size base = shape(string);
            if (base == null) return 0L;
            WarehouseGrid.Size size = pos.rotated() ? new WarehouseGrid.Size(base.h(), base.w()) : base;
            if (pos.x() >= 0 && pos.y() >= 0 && pos.x() <= 9 - size.w() && pos.y() <= 6 - size.h()) {
                long l = 0L;
                long m = (1L << size.w()) - 1L;

                for (int i = 0; i < size.h(); i++) {
                    l |= m << pos.x() + 9 * (pos.y() + i);
                }

                return l;
            } else {
                return 0L;
            }
        }
    }

    public static boolean valid(Map<String, WarehouseGrid.Pos> map) {
        long l = 0L;

        for (Entry entry : map.entrySet()) {
            long m = mask((String)entry.getKey(), (WarehouseGrid.Pos)entry.getValue());
            if (m == 0L || (l & m) != 0L) {
                return false;
            }

            l |= m;
        }

        return true;
    }

    public static boolean canMove(Map<String, WarehouseGrid.Pos> map, String string, WarehouseGrid.Pos pos) {
        if (!map.containsKey(string)) {
            return false;
        } else {
            LinkedHashMap linkedHashMap = new LinkedHashMap(map);
            linkedHashMap.put(string, pos);
            return valid(linkedHashMap);
        }
    }

    private static Map<String, WarehouseGrid.Pos> pack(List<String> list, Map<String, WarehouseGrid.Pos> map) {
        LinkedHashMap linkedHashMap = new LinkedHashMap();
        long l = 0L;

        for (String string : list) {
            WarehouseGrid.Pos pos;
            long m = mask(string, pos = (WarehouseGrid.Pos)map.get(string));
            if (m != 0L && (l & m) == 0L) {
                linkedHashMap.put(string, pos);
                l |= m;
            }
        }

        for (String string1 : list) {
            if (!linkedHashMap.containsKey(string1)) {
                boolean bl1 = false;

                for (int j = 0; j < 6 && !bl1; j++) {
                    for (int i = 0; i < 9 && !bl1; i++) {
                        for (boolean bl : new boolean[]{false, true}) {
                            WarehouseGrid.Pos pos1 = new WarehouseGrid.Pos(i, j, bl);
                            long n = mask(string1, pos1);
                            if (n != 0L && (n & l) == 0L) {
                                l |= n;
                                linkedHashMap.put(string1, pos1);
                                bl1 = true;
                                break;
                            }
                        }
                    }
                }
            }
        }

        return linkedHashMap;
    }

    /** Never fallback to clearing existing valid anchors for legacy warehouse ownership. */
    public static Map<String, WarehouseGrid.Pos> preserve(Set<String> set, Map<String, WarehouseGrid.Pos> map) {
        if (set.stream().anyMatch(id -> shape(id) == null)) return Map.of();
        ArrayList<String> ids = new ArrayList<>(set);
        ids.sort(Comparator.<String>comparingInt(id -> size(id, false).w() * size(id, false).h()).reversed().thenComparing(id -> id));
        return pack(ids, map);
    }

    public static Map<String, WarehouseGrid.Pos> repair(Set<String> set, Map<String, WarehouseGrid.Pos> map) {
        if (set.stream().anyMatch(id -> shape(id) == null)) return Map.of();
        ArrayList arrayList = new ArrayList(set);
        arrayList.sort(
            Comparator.<String>comparingInt(string -> size(string, false).w() * size(string, false).h()).reversed().thenComparing(string -> (String)string)
        );
        Map map1 = pack(arrayList, map);
        return map1.size() == set.size() ? map1 : pack(arrayList, Map.of());
    }

    public record Pos(int x, int y, boolean rotated) {
        public int encode() {
            return 1 + this.x + this.y * 9 + (this.rotated ? 54 : 0);
        }

        public static WarehouseGrid.Pos decode(int i) {
            if (i >= 1 && i <= 108) {
                int j = (i - 1) % 54;
                return new WarehouseGrid.Pos(j % 9, j / 9, i > 54);
            } else {
                return null;
            }
        }
    }

    public record Size(int w, int h) {
    }
}
