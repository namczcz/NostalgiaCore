package io.nostalgiacore.entity;

/** Port of src/entity/Breedable.php. */
public interface Breedable {
    boolean isFood(int id);

    Entity spawnChild();

    boolean isInLove();
}
