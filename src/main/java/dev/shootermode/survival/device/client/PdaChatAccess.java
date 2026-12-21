package dev.shootermode.survival.device.client;

final class PdaChatAccess {
    private PdaChatAccess() {
    }

    static PdaChatAccess.Widths footer(int i) {
        int j = Math.max(1, Math.min(28, i / 7));
        int k = Math.max(2, i - 2 * j - 6);
        int l = k * 52 / 100;
        return new PdaChatAccess.Widths(j, l, k - l);
    }

    static boolean sameSession(Object object, Object object1, Object object2, Object object3, Object object4, Object object5, boolean bl) {
        return bl && object != null && object == object1 && object2 != null && object2 == object3 && object4 != null && object4 == object5;
    }

    record Widths(int page, int replay, int chat) {
    }
}
