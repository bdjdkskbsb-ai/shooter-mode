package dev.shootermode.client;

final class LaunchCurtain {
    private static final long FADE_IN_MS = 350L;
    private static final long BLACKOUT_MS = 3000L;
    private static final long FADE_OUT_MS = 550L;
    private static final long TIMEOUT_MS = 15000L;
    private long revealAt = -1L;
    private boolean sent;
    private boolean opaqueFrame;
    private boolean confirmed;

    int opacity(long l) {
        double d = this.revealAt < 0L ? Math.min(1.0, l / 350.0) : Math.max(0.0, 1.0 - (l - this.revealAt) / 550.0);
        return (int)Math.round(255.0 * d);
    }

    void rendered(int i) {
        if (i == 255) {
            this.opaqueFrame = true;
        }
    }

    boolean takeSend(long l) {
        if (!this.sent && this.opaqueFrame && l >= 3000L && !this.timedOut(l)) {
            this.sent = true;
            return true;
        } else {
            return false;
        }
    }

    boolean acceptsResult() {
        return this.sent && !this.confirmed;
    }

    void acknowledge() {
        if (this.sent) {
            this.confirmed = true;
        }
    }

    void tick(long l) {
        if (this.confirmed && this.revealAt < 0L) {
            this.revealAt = l;
        }
    }

    boolean finished(long l) {
        return this.revealAt >= 0L && l - this.revealAt >= 550L;
    }

    boolean timedOut(long l) {
        return !this.confirmed && l > 15000L;
    }
}
