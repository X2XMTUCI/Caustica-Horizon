package local.skinlight.mixin;

import local.skinlight.LightGrip;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="traben.entity_model_features.models.parts.EMFModelPartRoot", remap=false)
abstract class FreshAnimation {
    @Inject(method={"animate","animateNoPause"},at=@At("RETURN"),require=0,remap=false)
    private void skinlight$finish(CallbackInfo ci){
        LightGrip.afterAnimation((ModelPart)(Object)this);
    }
}
