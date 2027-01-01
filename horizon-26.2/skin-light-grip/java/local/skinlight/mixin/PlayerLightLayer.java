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

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;

@Mixin(PlayerItemInHandLayer.class)
abstract class PlayerLightLayer {
    @Inject(method="submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
            at=@At("HEAD"),cancellable=true)
    private void skinlight$submit(AvatarRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm side,
                                  PoseStack poses, SubmitNodeCollector output,int light,CallbackInfo ci){
        if(((PlayerItemInHandLayer<?,?>)(Object)this).getParentModel() instanceof PlayerModel model &&
            LightGrip.draw(model,state,item,stack,side,poses,output,light))ci.cancel();
    }
}
