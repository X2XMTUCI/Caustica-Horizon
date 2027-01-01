package local.skinlight.mixin;
import local.skinlight.LightGrip;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=HumanoidModel.class,priority=300)
abstract class ArmorPose {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",at=@At("RETURN"),order=2000)
    private void skinlight$armor(HumanoidRenderState state,CallbackInfo ci){
        if(state instanceof AvatarRenderState avatar && !((Object)this instanceof PlayerModel))
            LightGrip.pose((HumanoidModel<?>)(Object)this,avatar);
    }
}
