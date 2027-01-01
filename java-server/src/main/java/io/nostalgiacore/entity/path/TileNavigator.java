package io.nostalgiacore.entity.path;

import io.nostalgiacore.entity.Living;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Port of src/astarnavigator/TileNavigator.php. */
public class TileNavigator {
    private static final int[][] OFFSETS = {
            {0, 0, 1},
            {0, 0, -1},
            {1, 0, 0},
            {-1, 0, 0},
    };

    public static int pathfinderAccessed = 0;

    public Living entity;
    public boolean avoidFallDamage = true;
    public boolean tall = false;

    public TileNavigator(Living entity) {
        this.entity = entity;
        this.tall = entity.height > 1;
    }

    private List<Integer> reconstructPath(Map<Integer, Integer> path, int current) {
        Console.debug("path built");
        List<Integer> totalPath = new ArrayList<>();
        totalPath.add(current);
        while (path.containsKey(current)) {
            current = path.get(current);
            totalPath.add(current);
        }
        totalPath.remove(totalPath.size() - 1);
        List<Integer> reversed = new ArrayList<>(totalPath.size());
        for (int i = totalPath.size() - 1; i >= 0; i--) {
            reversed.add(totalPath.get(i));
        }
        return reversed;
    }

    /** Port of TileNavigator::isLocBlocked() (the packing keeps the low 8 bits of every axis). */
    public boolean isLocBlocked(Level level, int loc) {
        int blockX = loc >> 16 & 0xff;
        int blockY = loc & 0xff;
        int blockZ = loc >> 8 & 0xff;
        boolean blocked = level.isSolidBlock(level.getBlockId(blockX, blockY, blockZ));
        if (tall) {
            int upper = loc + 1;
            int upY = upper & 0xff;
            return blocked || level.isSolidBlock(level.getBlockId(blockX, upY, blockZ));
        }
        return blocked;
    }

    private static final class Node {
        final int value;
        final double priority;

        Node(int value, double priority) {
            this.value = value;
            this.priority = priority;
        }
    }

    /**
     * Binary heap with the same ordering rules as PHP's SplPriorityQueue:
     * the highest priority is on top and equal priorities never swap.
     */
    private static final class PhpPriorityQueue {
        private final List<Node> heap = new ArrayList<>();

        boolean isEmpty() {
            return heap.isEmpty();
        }

        Node top() {
            return heap.get(0);
        }

        void insert(int value, double priority) {
            heap.add(new Node(value, priority));
            int i = heap.size() - 1;
            while (i > 0) {
                int parent = (i - 1) >> 1;
                if (Double.compare(heap.get(parent).priority, heap.get(i).priority) < 0) {
                    java.util.Collections.swap(heap, parent, i);
                    i = parent;
                } else {
                    break;
                }
            }
        }

        /** Port of SplPriorityQueue::next() (extracts the top node). */
        void next() {
            Node last = heap.remove(heap.size() - 1);
            if (heap.isEmpty()) {
                return;
            }
            heap.set(0, last);
            int i = 0;
            int n = heap.size();
            while (true) {
                int left = 2 * i + 1;
                if (left >= n) {
                    break;
                }
                int pick = left;
                int right = left + 1;
                if (right < n && Double.compare(heap.get(left).priority, heap.get(right).priority) < 0) {
                    pick = right;
                }
                if (Double.compare(heap.get(i).priority, heap.get(pick).priority) >= 0) {
                    break;
                }
                java.util.Collections.swap(heap, i, pick);
                i = pick;
            }
        }
    }

    public List<Integer> navigate(Level level, int fromX, int fromY, int fromZ, int toX, int toY, int toZ, double maxDist) {
        // Path nodes pack x/z/y into 8 bits each, so the search space is limited to 0..255.
        // Outside that range there is no path instead of a corrupted one.
        if (fromX < 0 || fromX > 255 || fromZ < 0 || fromZ > 255 || fromY < 0 || fromY > 255
                || toX < 0 || toX > 255 || toZ < 0 || toZ > 255 || toY < 0 || toY > 255) {
            return null;
        }
        int from = fromX << 16 | fromZ << 8 | fromY;
        int to = toX << 16 | toZ << 8 | toY;

        PhpPriorityQueue open = new PhpPriorityQueue();
        open.insert(from, 0);
        Map<Integer, Integer> path = new HashMap<>();
        Map<Integer, Double> gScore = new HashMap<>();
        gScore.put(from, 0.0);
        Set<Integer> has = new HashSet<>();
        has.add(from);
        if (isLocBlocked(level, to)) {
            return null;
        }
        Set<Integer> visited = new HashSet<>();
        double maxDistSquared = maxDist * maxDist;
        Integer closestToTarget = null;
        double closestToTargetDist = Double.POSITIVE_INFINITY;

        while (!open.isEmpty()) {
            Node node = open.top();
            int current = node.value;
            int currentX = current >> 16 & 0xff;
            int currentY = current & 0xff;
            int currentZ = current >> 8 & 0xff;
            open.next();
            if (current == to) {
                return reconstructPath(path, current);
            }

            List<Integer> points = new ArrayList<>();
            for (int[] offset : OFFSETS) {
                int newX = offset[0] + currentX;
                int newY = offset[1] + currentY;
                int newZ = offset[2] + currentZ;
                if (newX < 0 || newX > 255 || newY < 0 || newY > 255 || newZ < 0 || newZ > 255) {
                    continue;
                }
                int newNode = newX << 16 | newZ << 8 | newY;

                if (!isLocBlocked(level, newNode)) {
                    if (newY > 0 && !isLocBlocked(level, newNode - 1)) {
                        if (!avoidFallDamage) {
                            newNode -= 1;
                            newY -= 1;
                        } else {
                            if (isLocBlocked(level, newNode - 2)) {
                                newNode -= 1;
                                newY -= 1;
                            } else if (isLocBlocked(level, newNode - 3)) {
                                newNode -= 2;
                                newY -= 2;
                            } else if (isLocBlocked(level, newNode - 4)) {
                                newNode -= 3;
                                newY -= 3;
                            } else {
                                continue;
                            }
                        }
                    }
                    double dist = (fromX - newX) * (fromX - newX) + (fromY - newY) * (fromY - newY) + (fromZ - newZ) * (fromZ - newZ);
                    if (dist > maxDistSquared) {
                        continue;
                    }
                    points.add(newNode);
                } else if (!isLocBlocked(level, current + 1) && !isLocBlocked(level, newNode + 1)) {
                    newNode += 1;
                    newY += 1;
                    double dist = (fromX - newX) * (fromX - newX) + (fromY - newY) * (fromY - newY) + (fromZ - newZ) * (fromZ - newZ);
                    if (dist > maxDistSquared) {
                        continue;
                    }
                    points.add(newNode);
                }
            }

            for (int neighbor : points) {
                if (visited.contains(neighbor)) {
                    continue;
                }
                visited.add(neighbor);

                int diffX = toX - (neighbor >> 16 & 0xff);
                int diffY = toY - (neighbor & 0xff);
                int diffZ = toZ - (neighbor >> 8 & 0xff);
                double targetDist = diffX * diffX + diffY * diffY + diffZ * diffZ;

                int cx = currentX - (neighbor >> 16 & 0xff);
                int cy = currentY - (neighbor & 0xff);
                int cz = currentZ - (neighbor >> 8 & 0xff);
                double distbetweenCost = cx * cx + cy * cy + cz * cz;
                double tentativeG = gScore.getOrDefault(current, 0.0) + distbetweenCost;
                boolean known = has.contains(neighbor);
                if (!known) {
                    // PHP inserts -$tentativeG into a max-heap.
                    open.insert(neighbor, -tentativeG);
                    has.add(neighbor);
                } else if (tentativeG >= gScore.getOrDefault(neighbor, Double.POSITIVE_INFINITY)) {
                    continue;
                }
                if (!gScore.containsKey(neighbor) || distbetweenCost < gScore.get(neighbor)) {
                    path.put(neighbor, current);
                    if (targetDist < closestToTargetDist) {
                        closestToTarget = neighbor;
                        closestToTargetDist = targetDist;
                    }
                }
                gScore.put(neighbor, tentativeG);
            }
        }

        if (closestToTarget != null) {
            return reconstructPath(path, closestToTarget);
        }
        return null;
    }
}
