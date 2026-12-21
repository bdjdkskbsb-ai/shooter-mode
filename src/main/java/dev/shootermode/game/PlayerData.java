package dev.shootermode.game;

import java.util.UUID;
import net.minecraft.world.damagesource.DamageSource;

public class PlayerData {
    public final UUID id;
    public String name;
    public int team = -1;
    public String classId;
    public String pendingClass;
    public boolean chose = false;
    public PlayerData.Status status = PlayerData.Status.CHOOSING;
    public int downedTicks;
    public int respawnTicks;
    public int invuln;
    public UUID downer;
    public String downerName;
    public String downWeapon;
    public DamageSource downSource;
    public int respawns;
    public int kills;
    public int deaths;

    public PlayerData(UUID uUID, String string) {
        this.id = uUID;
        this.name = string;
    }

    public boolean living() {
        return this.status == PlayerData.Status.ALIVE || this.status == PlayerData.Status.DOWNED;
    }

    public static enum Status {
        CHOOSING,
        ALIVE,
        DOWNED,
        DEAD,
        OUT,
        SPECTATOR,
        OFFLINE;
    }
}
