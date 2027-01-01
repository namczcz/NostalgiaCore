package io.nostalgiacore.entity.registry;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.ItemEntity;
import io.nostalgiacore.entity.Arrow;
import io.nostalgiacore.entity.animal.Chicken;
import io.nostalgiacore.entity.animal.Cow;
import io.nostalgiacore.entity.animal.Pig;
import io.nostalgiacore.entity.animal.Sheep;
import io.nostalgiacore.entity.monster.Creeper;
import io.nostalgiacore.entity.monster.PigZombie;
import io.nostalgiacore.entity.monster.Skeleton;
import io.nostalgiacore.entity.monster.Spider;
import io.nostalgiacore.entity.monster.Zombie;
import io.nostalgiacore.entity.object.FallingSand;
import io.nostalgiacore.entity.object.Minecart;
import io.nostalgiacore.entity.object.Painting;
import io.nostalgiacore.entity.object.PrimedTNT;
import io.nostalgiacore.entity.object.ThrownEgg;
import io.nostalgiacore.entity.object.ThrownSnowball;
import io.nostalgiacore.entity.object.TripodCamera;

/** Port of src/entity/registry/EntityRegistry.php. */
public final class EntityRegistry {
    public static final EntityList list = new EntityList();

    static {
        list.set(Entity.MOB_CHICKEN, Chicken.class, Entity.ENTITY_MOB, "Chicken", "Chicken");
        list.set(Entity.MOB_COW, Cow.class, Entity.ENTITY_MOB, "Cow", "Cow");
        list.set(Entity.MOB_PIG, Pig.class, Entity.ENTITY_MOB, "Pig", "Pig");
        list.set(Entity.MOB_SHEEP, Sheep.class, Entity.ENTITY_MOB, "Sheep", "Sheep");

        list.set(Entity.MOB_ZOMBIE, Zombie.class, Entity.ENTITY_MOB, "Zombie", "Zombie");
        list.set(Entity.MOB_CREEPER, Creeper.class, Entity.ENTITY_MOB, "Creeper", "Creeper");
        list.set(Entity.MOB_SKELETON, Skeleton.class, Entity.ENTITY_MOB, "Skeleton", "Skeleton");
        list.set(Entity.MOB_SPIDER, Spider.class, Entity.ENTITY_MOB, "Spider", "Spider");
        list.set(Entity.MOB_PIGMAN, PigZombie.class, Entity.ENTITY_MOB, "PigZombie", "PigZombie");

        list.set(Entity.OBJECT_TRIPOD_CAMERA, TripodCamera.class, Entity.ENTITY_OBJECT, "TripodCamera", "TripodCamera");
        list.set(Entity.ENTITY_ITEM_TYPE, ItemEntity.class, Entity.ENTITY_ITEM, "ItemEntity", "ItemEntity");
        list.set(Entity.OBJECT_PRIMEDTNT, PrimedTNT.class, Entity.ENTITY_OBJECT, "PrimedTNT", "PrimedTNT");
        list.set(Entity.FALLING_SAND, FallingSand.class, Entity.ENTITY_FALLING, "FallingSand", "FallingSand");
        list.set(Entity.OBJECT_ARROW, Arrow.class, Entity.ENTITY_OBJECT, "Arrow", "Arrow");
        list.set(Entity.OBJECT_SNOWBALL, ThrownSnowball.class, Entity.ENTITY_OBJECT, "ThrownSnowball", "ThrownSnowball");
        list.set(Entity.OBJECT_EGG, ThrownEgg.class, Entity.ENTITY_OBJECT, "ThrownEgg", "ThrownEgg");
        list.set(Entity.OBJECT_PAINTING, Painting.class, Entity.ENTITY_OBJECT, "Painting", "Painting");
        list.set(Entity.OBJECT_MINECART, Minecart.class, Entity.ENTITY_OBJECT, "Minecart", "Minecart");
    }

    private EntityRegistry() {
    }

    public static EntityList.EntityInfo getEntityInfo(int type) {
        return list.get(type);
    }

    public static EntityList.EntityInfo getEntityInfo(int type, int classType) {
        return list.getEntityFromTypeAndClass(type, classType);
    }
}
