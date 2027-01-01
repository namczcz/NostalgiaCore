package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Ageable;
import io.nostalgiacore.entity.ai.EntityAI;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;

/** Port of src/entity/ai/tasks/TaskEatTileGoal.php. */
public class TaskEatTileGoal extends TaskBase {

    public void onStart(EntityAI ai) {
        this.selfCounter = 40;
        io.nostalgiacore.network.protocol.packet.Packets.EntityEventPacket pk =
                new io.nostalgiacore.network.protocol.packet.Packets.EntityEventPacket(ai.entity.eid, 10);
        for (io.nostalgiacore.game.Player player : ai.entity.level.getPlayers()) {
            player.dataPacket(pk);
        }
    }

    public void onEnd(EntityAI ai) {
    }

    public void onUpdate(EntityAI ai) {
        if (ai.isStarted("TaskPanic")) {
            reset();
            return;
        }

        if (--selfCounter == 4) {
            int id = ai.entity.level.getBlockId((int) Math.floor(ai.entity.x), (int) Math.floor(ai.entity.y), (int) Math.floor(ai.entity.z));
            int idb = ai.entity.level.getBlockId((int) Math.floor(ai.entity.x), (int) Math.floor(ai.entity.y) - 1, (int) Math.floor(ai.entity.z));
            if (id == Material.TALL_GRASS) {
                ai.entity.level.fastSetBlockUpdate((int) Math.floor(ai.entity.x), (int) Math.floor(ai.entity.y), (int) Math.floor(ai.entity.z), Material.AIR, 0);
                ai.entity.eatGrass();
            } else if (idb == Material.GRASS) {
                ai.entity.level.fastSetBlockUpdate((int) Math.floor(ai.entity.x), (int) Math.floor(ai.entity.y) - 1, (int) Math.floor(ai.entity.z), Material.DIRT, 0);
                ai.entity.eatGrass();
            }
        }
    }

    public boolean canBeExecuted(EntityAI ai) {
        if (ai.isStarted("TaskRandomWalk") || ai.isStarted("TaskEatTileGoal")) {
            return false;
        }
        boolean baby = ai.entity instanceof Ageable ageable && ageable.isBaby();
        if (MtRandom.mtRand(0, baby ? 50 : 1000) == 0) {
            int[] idm = ai.entity.level.getBlock((int) Math.floor(ai.entity.x), (int) Math.floor(ai.entity.y), (int) Math.floor(ai.entity.z));
            int idb = ai.entity.level.getBlockId((int) Math.floor(ai.entity.x), (int) Math.floor(ai.entity.y) - 1, (int) Math.floor(ai.entity.z));
            return (idm[0] == Material.TALL_GRASS && idm[1] == 1) || idb == Material.GRASS;
        }
        return false;
    }
}
