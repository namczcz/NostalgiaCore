package io.nostalgiacore.entity.ai.path;

import io.nostalgiacore.entity.Living;

import java.util.List;

/** Port of src/entity/ai/path/PathFollower.php. */
public class PathFollower {
    public Living entity;

    public PathFollower(Living entity) {
        this.entity = entity;
    }

    public void followPath() {
        if (entity == null) {
            return;
        }
        if (!entity.hasPath()) {
            return;
        }

        List<Integer> path = entity.path;
        if (entity.currentNode == null) {
            if (entity.currentIndex >= path.size()) {
                return;
            }
            entity.currentNode = path.get(entity.currentIndex);
        }
        int node = entity.currentNode;
        double moveX = (node >> 16 & 0xff) + 0.5;
        double moveY = node & 0xff;
        double moveZ = (node >> 8 & 0xff) + 0.5;
        entity.ai.mobController.setMovingTarget(moveX, moveY, moveZ, 1.0);
        if (entity.boundingBox.isXYZInsideNS(moveX, moveY, moveZ)) {
            ++entity.currentIndex;
            entity.currentNode = null;
        }

        if (entity.currentIndex >= path.size()) {
            io.nostalgiacore.util.Console.debug("path finished.");
            entity.currentNode = null;
            entity.path = null;
            entity.currentIndex = 0;
        }
    }
}
