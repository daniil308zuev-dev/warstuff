package warstuff.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** Во время использования Minecraft вызывает трансформацию только для активной руки. */
public final class BinocularsPose {
    public static final EnumProxy<HumanoidModel.ArmPose> POSE = new EnumProxy<>(
            HumanoidModel.ArmPose.class, true, (IArmPoseTransformer) BinocularsPose::raise);

    private BinocularsPose() {}

    private static void raise(HumanoidModel<?> model, LivingEntity player, HumanoidArm arm) {
        float pitch = Mth.clamp(model.head.xRot - 1.92F - (player.isCrouching() ? .3F : 0F), -2.8F, -.4F);
        float t = (float) Mth.smoothstep(Math.min(1F, player.getTicksUsingItem() / 5F));
        boolean free = player.getOffhandItem().isEmpty() || player.getMainHandItem().isEmpty();
        if (free || arm == HumanoidArm.RIGHT) {
            model.rightArm.xRot = Mth.lerp(t, -.35F, pitch);
            model.rightArm.yRot = (model.head.yRot - .26F) * t;
        }
        if (free || arm == HumanoidArm.LEFT) {
            model.leftArm.xRot = Mth.lerp(t, -.35F, pitch);
            model.leftArm.yRot = (model.head.yRot + .26F) * t;
        }
    }
}
