package io.nostalgiacore.entity.registry;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/entity/registry/EntityList.php. */
public class EntityList {
    public static final class EntityInfo {
        public final Class<?> clazz;
        public final int classType;
        public final int type;
        public final String className;
        public final String dispName;

        public EntityInfo(Class<?> clazz, int classType, int type, String className, String dispName) {
            this.clazz = clazz;
            this.classType = classType;
            this.type = type;
            this.className = className;
            this.dispName = dispName;
        }
    }

    private final Map<Integer, EntityInfo> list = new LinkedHashMap<>();

    public void set(int type, Class<?> clazz, int classType, String className, String dispName) {
        list.put(type, new EntityInfo(clazz, classType, type, className, dispName));
    }

    public EntityInfo get(int type) {
        return list.get(type);
    }

    /** Port of EntityList::getEntityFromTypeAndClass(). */
    public EntityInfo getEntityFromTypeAndClass(int type, int classType) {
        EntityInfo info = list.get(type);
        return info != null && info.classType == classType ? info : null;
    }

    public boolean contains(int type) {
        return list.containsKey(type);
    }

    public boolean containsKey(int type) {
        return list.containsKey(type);
    }

    public Map<Integer, EntityInfo> getAll() {
        return list;
    }
}
