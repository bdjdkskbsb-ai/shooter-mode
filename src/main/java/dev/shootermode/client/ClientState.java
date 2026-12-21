package dev.shootermode.client;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ClientState {
    public static JsonObject hud;
    public static long hudTime;
    public static JsonObject mapInfo;
    public static List<ClientState.Mate> radar = new ArrayList<>();
    public static List<ClientState.Mate> downedMates = new ArrayList<>();
    public static long radarTime;
    public static float reviveProgress = -1.0F;
    public static String reviveName = "";
    public static long reviveTime;

    private ClientState() {
    }

    public static boolean inMatch() {
        return hud != null && !"IDLE".equals(str("st"));
    }

    public static String str(String string) {
        return hud != null && hud.has(string) ? hud.get(string).getAsString() : "";
    }

    public static int num(String string) {
        return hud != null && hud.has(string) ? hud.get(string).getAsInt() : 0;
    }

    public static boolean flag(String string) {
        return hud != null && hud.has(string) && hud.get(string).getAsBoolean();
    }

    public static String status() {
        return str("stat");
    }

    public static boolean isDowned() {
        return inMatch() && "DOWNED".equals(status());
    }

    public static void clear() {
        FieldHudClock.clearMatch();
        MatchNotice.clear();
        hud = null;
        radar = new ArrayList<>();
        downedMates = new ArrayList<>();
        reviveProgress = -1.0F;
    }

    public record Mate(String name, UUID id, double x, double y, double z, boolean downed) {
    }
}
