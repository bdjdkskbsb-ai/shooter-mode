package dev.shootermode.client;

import net.minecraftforge.eventbus.api.Event;

/** Client-side intent only. The inventory handler validates and selects the pocket. */
public final class PocketInput extends Event {
    private final int index;

    PocketInput(int index) {
        if (index < 0 || index >= 4) throw new IllegalArgumentException("pocket");
        this.index = index;
    }

    public int index() {
        return index;
    }
}
