package warstuff.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Отсчёт чуть выше пола, чтобы луч не попадал в блок под гранатой. */
final class Cover {
    private Cover() {}

    static boolean clear(Entity source, Vec3 point) {
        return source.level().clip(new ClipContext(source.position().add(0, .12, 0), point,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source)).getType() == HitResult.Type.MISS;
    }

    static boolean exposed(Entity source, Entity target) {
        return clear(source, target.getBoundingBox().getCenter());
    }
}
