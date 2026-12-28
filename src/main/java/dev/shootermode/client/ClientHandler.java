package dev.shootermode.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.shootermode.data.Settings;
import dev.shootermode.survival.SurvivalScope;
import dev.shootermode.survival.device.client.DeviceClient;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

public final class ClientHandler {
    private ClientHandler() {
    }

    public static void handle(String string, String string1) {
        if ("recoveryRows".equals(string)) { RecoveryScreen.receive(string1); return; }
        if (PrepLobbyScreen.receive(string,string1) || SurvivalShopScreen.receiveLobbyReset(string,string1))return;
        if ("recovery".equals(string) && "prompt".equals(string1)) {
            Minecraft mc=Minecraft.m_91087_();
            if(mc.f_91080_ instanceof PrepLobbyScreen lobby && lobby.containsProtectedPreparation(mc))return;
        }
        if (!RecoveryClient.receive(string, string1)) {
            if (!BoardClient.receive(string, string1)) {
                if (!FieldMovementKeys.receive(string, string1)) {
                    if (!SurvivalControls.receive(string, string1)) {
                        if (!FieldDeviceHud.receive(string, string1)) {
                            if (!SurvivalShopScreen.receiveCatalog(string, string1) && !SurvivalShopScreen.receiveWarehouse(string, string1)) {
                                if (!FieldNotices.receive(string, string1)) {
                                    if (!MatchNotice.receive(string, string1)) {
                                        Minecraft minecraft = Minecraft.m_91087_();

                                        JsonObject jsonObject;
                                        try {
                                            jsonObject = JsonParser.parseString(string1).getAsJsonObject();
                                        } catch (RuntimeException runtimeException) {
                                            return;
                                        }

                                        switch (string) {
                                            case "survivalFieldUi":
                                                FieldUiState.receive(minecraft, jsonObject);
                                                break;
                                            case "npcDialogue":
                                                NpcDialogueScreen.receive(minecraft, jsonObject);
                                                break;
                                            case "settings":
                                                Settings.fromJson(string1);
                                                break;
                                            case "survivalRadio":
                                                DeviceClient.receiveRadio(jsonObject);
                                                break;
                                            case "journal":
                                                DeviceClient.receiveJournal(jsonObject);
                                                break;
                                            case "pdaAccount":
                                                DeviceClient.receiveAccount(jsonObject);
                                                break;
                                            case "survivalReturn":
                                                DeviceClient.receiveReturn(jsonObject);
                                                break;
                                            case "survivalPreview":
                                                if (minecraft.f_91073_ != null
                                                    && SurvivalScope.overworld(minecraft.f_91073_.m_46472_())
                                                    && minecraft.f_91080_ instanceof SurvivalSetupScreen survivalSetupScreen) {
                                                    survivalSetupScreen.receivePreview(jsonObject);
                                                }
                                                break;
                                            case "survivalClasses":
                                                if (minecraft.f_91073_ == null || !SurvivalScope.overworld(minecraft.f_91073_.m_46472_())) {
                                                    return;
                                                }

                                                if(minecraft.f_91080_ instanceof PrepLobbyScreen lobby) {
                                                    lobby.serverReset(jsonObject);
                                                    break;
                                                }
                                                if(minecraft.f_91080_ instanceof PrepPauseScreen pause) {
                                                    pause.receive(minecraft,jsonObject);
                                                    break;
                                                }
                                                // No resume request is pending while native settings are open.
                                                if(PrepPauseScreen.settingsActive(minecraft)) break;
                                                if (minecraft.f_91080_ == null
                                                    || minecraft.f_91080_ instanceof AdminScreen
                                                    || minecraft.f_91080_ instanceof ChatScreen) {
                                                    minecraft.m_91152_(new SurvivalShopScreen(jsonObject));
                                                }
                                                break;
                                            case "survivalLaunchResult":
                                                if (minecraft.f_91080_ instanceof SurvivalSetupScreen.Transition transition) {
                                                    transition.result(jsonObject);
                                                }
                                                break;
                                            case "survivalCancel":
                                                if(minecraft.f_91080_ instanceof PrepLobbyScreen lobby) {
                                                    lobby.serverCancel();
                                                    break;
                                                }
                                                if(minecraft.f_91080_ instanceof PrepPauseScreen pause) {
                                                    pause.invalidate();
                                                    break;
                                                }
                                                if(PrepPauseScreen.cancelSettings(minecraft)) break;
                                                if (minecraft.f_91080_ instanceof SurvivalSetupScreen.Transition
                                                    || minecraft.f_91080_ instanceof SelectScreen selectScreen2 && selectScreen2.survival()) {
                                                    minecraft.m_91152_(null);
                                                }
                                                break;
                                            case "hud":
                                                if ("IDLE".equals(jsonObject.get("st").getAsString())) {
                                                    ClientState.clear();
                                                    if (minecraft.f_91080_ instanceof SelectScreen selectScreen1 && !selectScreen1.survival()) {
                                                        minecraft.m_91152_(null);
                                                    }
                                                } else {
                                                    ClientState.hud = jsonObject;
                                                    ClientState.hudTime = System.currentTimeMillis();
                                                    FieldHudClock.matchSync(minecraft);
                                                }
                                                break;
                                            case "mapinfo":
                                                ClientState.mapInfo = jsonObject;
                                                break;
                                            case "radar":
                                                ClientState.radar = mates(jsonObject.getAsJsonArray("m"));
                                                ClientState.downedMates = (List<ClientState.Mate>)(jsonObject.has("dn")
                                                    ? mates(jsonObject.getAsJsonArray("dn"))
                                                    : new ArrayList<>());
                                                ClientState.radarTime = System.currentTimeMillis();
                                                break;
                                            case "revive":
                                                ClientState.reviveProgress = jsonObject.get("p").getAsFloat();
                                                ClientState.reviveName = jsonObject.has("n") ? jsonObject.get("n").getAsString() : "";
                                                ClientState.reviveTime = System.currentTimeMillis();
                                                break;
                                            case "select":
                                                if (jsonObject.has("close")) {
                                                    if (minecraft.f_91080_ instanceof SelectScreen) {
                                                        minecraft.m_91152_(null);
                                                    }

                                                    return;
                                                }

                                                if (minecraft.f_91080_ instanceof SelectScreen selectScreen) {
                                                    selectScreen.update(jsonObject);
                                                } else {
                                                    minecraft.m_91152_(new SelectScreen(jsonObject));
                                                }
                                                break;
                                            case "admin":
                                                if (minecraft.f_91080_ instanceof AdminScreen adminScreen) {
                                                    adminScreen.update(jsonObject);
                                                } else if (jsonObject.get("open").getAsBoolean()) {
                                                    minecraft.m_91152_(new AdminScreen(jsonObject));
                                                }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static List<ClientState.Mate> mates(JsonArray jsonArray) {
        ArrayList arrayList = new ArrayList();
        if (jsonArray == null) {
            return arrayList;
        } else {
            for (JsonElement jsonElement : jsonArray) {
                JsonObject jsonObject = jsonElement.getAsJsonObject();

                UUID uUID;
                try {
                    uUID = UUID.fromString(jsonObject.get("u").getAsString());
                } catch (RuntimeException runtimeException) {
                    continue;
                }

                arrayList.add(
                    new ClientState.Mate(
                        jsonObject.get("n").getAsString(),
                        uUID,
                        jsonObject.get("x").getAsDouble(),
                        jsonObject.get("y").getAsDouble(),
                        jsonObject.get("z").getAsDouble(),
                        jsonObject.has("d") && jsonObject.get("d").getAsInt() == 1
                    )
                );
            }

            return arrayList;
        }
    }
}
