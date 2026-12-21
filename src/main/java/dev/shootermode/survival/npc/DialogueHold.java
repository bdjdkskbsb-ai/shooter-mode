package dev.shootermode.survival.npc;

import java.util.EnumSet;
import java.util.Map.Entry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;

final class DialogueHold extends Goal {
    private final SurvivorNpc npc;

    DialogueHold(SurvivorNpc survivorNpc) {
        this.npc = survivorNpc;
        this.m_7021_(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private ServerPlayer speaker() {
        if (!SurvivorDialogue.OPEN.isEmpty() && !this.npc.m_20159_() && this.npc.dialogueBoardTarget() == null) {
            for (Entry entry : SurvivorDialogue.OPEN.entrySet()) {
                ServerPlayer serverPlayer = (ServerPlayer)entry.getKey();
                SurvivorDialogue.Session session = (SurvivorDialogue.Session)entry.getValue();
                if (serverPlayer != null
                    && session != null
                    && this.npc.m_20148_().equals(session.npc())
                    && SurvivorDialogue.find(serverPlayer, session) == this.npc) {
                    return serverPlayer;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    @Override
    public boolean m_8036_() {
        return this.speaker() != null;
    }

    @Override
    public boolean m_8045_() {
        return this.speaker() != null;
    }

    @Override
    public boolean m_183429_() {
        return true;
    }

    @Override
    public void m_8056_() {
        this.m_8037_();
    }

    @Override
    public void m_8037_() {
        ServerPlayer serverPlayer = this.speaker();
        if (serverPlayer != null) {
            this.npc.m_21573_().m_26573_();
            this.npc.m_21563_().m_24960_(serverPlayer, 25.0F, 30.0F);
        }
    }
}
