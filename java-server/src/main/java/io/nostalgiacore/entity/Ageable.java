package io.nostalgiacore.entity;

/** Port of src/entity/Ageable.php. */
public interface Ageable {
    boolean isBaby();

    int getAge();

    void setAge(int age);
}
