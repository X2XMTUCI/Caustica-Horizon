package local.skinlight.mixin;

import local.skinlight.LightGrip;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// FA+ Player evaluates its keyframes after setupAnim. Apply only the local hand override
// at the last point before EMF passes its vanilla arm down to the render path.
@Pseudo
@Mixin(targets="traben.entity_model_features.models.parts.EMFModelPartVanilla", remap=false)
abstract class FreshArm {
    @Inject(method="render",at=@At("HEAD"),require=0,remap=false)
    private void skinlight$apply(CallbackInfo ci){
        LightGrip.restore((ModelPart)(Object)this);
    }
}
