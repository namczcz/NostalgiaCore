package io.nostalgiacore.entity.registry;

/** Port of src/entity/registry/PropertyEntity.php (used as the registry value type). */
public class PropertyEntity {
    public int classType;
    public int type;
    public String className;
    public String dispName;
    public int eid = 0;
    public boolean spawned = false;
    public int controllingPlayerEID = 0;
    public double radius = 0.0;

    public PropertyEntity(int classType, int type, String className, String dispName) {
        this.classType = classType;
        this.type = type;
        this.className = className;
        this.dispName = dispName;
    }
}
