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

@Mixin(value=PlayerModel.class,priority=300)
abstract class PlayerPose {
    // Models submitted by the renderer go through the erased bridge. Animation mods
    // can still restore their own arm pose after the typed method's return injection.
    @Inject(method="setupAnim(Ljava/lang/Object;)V",at=@At("RETURN"),order=2000)
    private void skinlight$finalPose(Object state,CallbackInfo ci){
        if(state instanceof AvatarRenderState s)LightGrip.pose((PlayerModel)(Object)this,s);
    }
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",at=@At("RETURN"),order=2000)
    private void skinlight$pose(AvatarRenderState state,CallbackInfo ci){
        LightGrip.pose((PlayerModel)(Object)this,state);
    }
}
