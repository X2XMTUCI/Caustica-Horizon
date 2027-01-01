package local.skinlight;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import local.skinlight.mixin.LayerAccess;
import local.skinlight.mixin.StackAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class LightGrip {
    private static final float RAD=(float)Math.PI/180;
    private static final int TORCH=1, LANTERN=2;
    private static final boolean DEBUG=Boolean.getBoolean("skinlight.debug");
    private static final MethodHandle CAMERA=hook("dev.comfyfluffy.caustica.rt.entity.FirstPersonModelCompat","cameraCapture");
    private static final MethodHandle FIRST=hook("dev.tr7zw.firstperson.api.FirstPersonAPI","isRenderingPlayer");
    private static final LightGrip LEFT=new LightGrip(1), RIGHT=new LightGrip(-1);
    private static MethodHandle hook(String owner,String name) {
        try {
            Class<?> type=Class.forName(owner,false,LightGrip.class.getClassLoader());
            return MethodHandles.publicLookup().findStatic(type,name,MethodType.methodType(boolean.class));
        } catch(ReflectiveOperationException | LinkageError missing){return null;}
    }
    private static boolean camera(){
        if(!Minecraft.getInstance().options.getCameraType().isFirstPerson())return false;
        try {
            return (CAMERA!=null && (boolean)CAMERA.invokeExact()) || (FIRST!=null && (boolean)FIRST.invokeExact());
        } catch(Throwable ex){
            if(ex instanceof Error fatal)throw fatal;
            return false;
        }
    }
    private static boolean eligible(AvatarRenderState s) {
        var p=Minecraft.getInstance().player;
        return p!=null && s.id==p.getId() && !s.isSpectator && !s.isInvisible && !s.isBaby &&
            !s.isFallFlying && !s.isVisuallySwimming && s.swimAmount<.65f && s.deathTime==0 &&
            !s.hasPose(Pose.SLEEPING);
    }
    private static int kind(ItemStack stack) {
        if(stack==null || stack.isEmpty())return 0;
        String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if(id.equals("torch") || id.endsWith("_torch") || id.equals("torch_with_grille"))return TORCH;
        if(id.equals("lantern") || (id.endsWith("_lantern") && !id.equals("jack_o_lantern") && !id.equals("sea_lantern"))
                || id.equals("lamp") || id.equals("oil_lamp") || id.endsWith("_oil_lamp") || id.endsWith("_hand_lamp"))return LANTERN;
        return 0;
    }
    public static void pose(HumanoidModel<?> model,AvatarRenderState s){
        boolean body=model instanceof PlayerModel;
        Lock left=body?LEFT.body:LEFT.armor, right=body?RIGHT.body:RIGHT.armor;
        left.clear();right.clear();
        if(!eligible(s))return;
        int l=kind(s.leftHandItemStack), r=kind(s.rightHandItemStack);
        if((l|r)==0)return;
        boolean view=camera();
        if(l!=0 && !s.leftHandItemState.isEmpty()){
            LEFT.aim(model.leftArm,s,l,view);
            left.store(model.root(),model.leftArm,view);
        }
        if(r!=0 && !s.rightHandItemState.isEmpty()){
            RIGHT.aim(model.rightArm,s,r,view);
            right.store(model.root(),model.rightArm,view);
        }
    }
    public static boolean draw(PlayerModel model,AvatarRenderState s,ItemStackRenderState item,ItemStack stack,
                         HumanoidArm side,PoseStack poses,SubmitNodeCollector out,int light){
        if(item.isEmpty() || !eligible(s))return false;
        int k=kind(stack);
        if(k==0)return false;
        return (side==HumanoidArm.LEFT?LEFT:RIGHT).submit(model,s,item,stack,k,poses,out,light);
    }

    private static final class Lock {
        ModelPart root,part;
        boolean view;
        float x,y,z,pitch,yaw,roll;
        int info;
        void clear(){part=null;root=null;}
        void store(ModelPart root,ModelPart p,boolean camera){
            this.root=root; part=p; view=camera;
            x=p.x; y=p.y; z=p.z; pitch=p.xRot; yaw=p.yRot; roll=p.zRot;
        }
        void apply(String stage){
            if(DEBUG && info<3 && Math.abs(part.xRot-pitch)>.1f){
                info++;
                System.out.println("SkinLightFix "+stage+" "+part.getClass().getName()+" view="+view+" was="+part.xRot+" now="+pitch);
            }
            if(view)part.setPos(x,y,z);
            part.setRotation(pitch,yaw,roll);
        }
    }
    private final Lock body=new Lock(), armor=new Lock();
    public static void restore(ModelPart p){
        if(p==LEFT.body.part)LEFT.body.apply("arm");
        else if(p==RIGHT.body.part)RIGHT.body.apply("arm");
        else if(p==LEFT.armor.part)LEFT.armor.apply("armor");
        else if(p==RIGHT.armor.part)RIGHT.armor.apply("armor");
    }
    public static void afterAnimation(ModelPart root){
        if(root==LEFT.body.root)LEFT.body.apply("root");
        if(root==RIGHT.body.root)RIGHT.body.apply("root");
        if(root==LEFT.armor.root)LEFT.armor.apply("armorRoot");
        if(root==RIGHT.armor.root)RIGHT.armor.apply("armorRoot");
    }

    private final int sign;
    private final Vector3f anchor=new Vector3f(),target=new Vector3f(),angles=new Vector3f();
    private final Quaternionf rotation=new Quaternionf();
    private final PoseStack.Pose layerPose=new PoseStack.Pose();
    private final Matrix4f lastTransform=new Matrix4f(),matrix=new Matrix4f();
    private final Vector3f min=new Vector3f(),max=new Vector3f();
    private net.minecraft.world.item.Item measured;
    private float anchorX,anchorY,anchorZ,unitSize;
    private int reported;
    private LightGrip(int sign){this.sign=sign;}
    private static float yaw(AvatarRenderState s){return Math.clamp(s.yRot,-80f,80f)*RAD;}
    private static float pitch(AvatarRenderState s){return Math.clamp(s.xRot,-78f,85f)*RAD;}

    // Local axes of a Minecraft arm: +Y runs down to the end of the sleeve.
    // The inside edge sits one pixel from the pivot for both wide and slim skins.
    private void grip(int k) {
        anchor.set(sign*.028f,k==TORCH?.513f:.525f,k==TORCH?-.091f:.135f);
    }
    private void aim(ModelPart arm,AvatarRenderState s,int k,boolean view) {
        boolean lamp=k==LANTERN;
        float swing=s.attackArm==(sign==1?HumanoidArm.LEFT:HumanoidArm.RIGHT)?
                  (float)Math.sin(s.attackTime*Math.PI):0;
        float bob=.009f*(float)Math.sin(.12f*s.ageInTicks+sign*.25f)
                +.018f*s.walkAnimationSpeed*(float)Math.sin(s.walkAnimationPos+.6f*sign);
        float pitch=pitch(s),yaw=yaw(s);
        if(view) {
            // In the camera-only pass the torso has been pushed back by First Person Model.
            // Solve the shoulder from a desired grip position, leaving the full body untouched.
            float scale=Math.max(.01f,s.scale);
            float eye=1.501f-(s.eyeHeight/scale+(s.isCrouching?.125f:0))/.9375f;
            float offset=(s.isCrouching?.27f:s.isPassenger?.20f:.25f)/(.9375f*scale);
            float tilt=pitch*.96f;
            boolean slim=s.skin!=null && s.skin.model()==PlayerModelType.SLIM;
            target.set(sign*((lamp?.352f:.362f)-.085f*swing), (lamp?.087f:.250f)+bob+.048f*swing,-.590f-.03f*swing)
                .rotateX(tilt).rotateY(yaw).add(0,eye,-offset);
            rotation.rotationYXZ(yaw,tilt,0).rotateY(sign*(lamp?.52f:(slim?.40f:.37f))).rotateX(-1.571f-(lamp?.16f:.32f)+swing*.25f);
            grip(k);
            rotation.transform(anchor);
            target.sub(anchor).mul(16);
            arm.setPos(target.x,target.y,target.z);
        } else {
            // In F5 and in reflections rotate around the real shoulder pivot.
            rotation.rotationYXZ(yaw*.78f,pitch*.68f,0).rotateY(sign*.09f)
                .rotateX(-1.571f-(lamp?.36f:.12f)+bob*1.6f+swing*.54f);
        }
        rotation.getEulerAnglesZYX(angles);
        arm.setRotation(angles.x,angles.y,angles.z);
    }
    private void measure(ItemStack stack, ItemStackRenderState item, Matrix4f inverse, boolean hanging) {
        if(measured==stack.getItem() && lastTransform.equals(inverse))return;
        measured=stack.getItem();
        lastTransform.set(inverse);
        min.set(Float.POSITIVE_INFINITY);
        max.set(Float.NEGATIVE_INFINITY);
        Vector3f v=new Vector3f();
        item.visitExtents(vertex->{
            inverse.transformPosition(v.set(vertex));
            min.min(v); max.max(v);
        });
        float height=max.y-min.y;
        boolean usable=min.isFinite()&&max.isFinite()&&height>.025f&&height<4;
        boolean flat=!usable||max.z-min.z<.09f;
        anchorX=usable&&!flat?(max.x+min.x)*.5f:.5f;
        anchorZ=usable&&!flat?(max.z+min.z)*.5f:.5f;
        if(hanging){
            anchorY=flat?.73f:min.y+.923f*height;
            unitSize=flat?.32f:Math.clamp(.24f/height,.16f,.45f);
        } else {
            anchorY=flat?.21f:min.y+.275f*height;
            unitSize=flat?.38f:Math.clamp(.407f/height,.21f,.46f);
        }
    }
    private boolean submit(PlayerModel model,AvatarRenderState s,ItemStackRenderState item,ItemStack stack,int k,
                           PoseStack poses,SubmitNodeCollector out,int light){
        ModelPart arm=sign==1?model.leftArm:model.rightArm;
        if(!arm.visible)return false;
        // The player layer may run after a saved equipment pose has been reapplied.
        boolean view=camera();
        aim(arm,s,k,view);
        layerPose.setIdentity();
        var layer=((StackAccess)(Object)item).skinlight$firstLayer();
        ((LayerAccess)(Object)layer).skinlight$apply(layerPose);
        if(Math.abs(layerPose.pose().determinant3x3())<1e-8f)return false;
        Matrix4f inverse=layerPose.pose().invert();
        boolean lamp=k==LANTERN;
        measure(stack,item,inverse,lamp);
        // Use the final arm transform for the anchor, independently of the pack's hand transform.
        grip(k);
        anchor.mul(arm.xScale,arm.yScale,arm.zScale);
        rotation.rotationZYX(arm.zRot,arm.yRot,arm.xRot).transform(anchor);
        anchor.add(arm.x/16,arm.y/16,arm.z/16);
        float angle=yaw(s)*(view?1:.78f);
        float slope=lamp?0:Math.clamp(.12f+pitch(s)*.42f,-.35f,.80f);
        matrix.translation(anchor).rotateY(angle).rotateX(slope).rotateY(sign*(lamp?-.33f:.45f))
             .rotateX((float)Math.PI).scale(unitSize).translate(-anchorX,-anchorY,-anchorZ).mul(inverse);
        if(DEBUG && (reported&(1<<(k+(view?3:0))))==0) {
            reported|=1<<(k+(view?3:0));
            System.out.println("SkinLightGrip side="+sign+" item="+stack.getItem()+" camera="+view+" grip="+anchor+" eye="+s.eyeHeight+" arm="+arm.x+","+arm.y+","+arm.z+" skin="+s.skin.model());
        }
        poses.pushPose();
        try {
            model.root().translateAndRotate(poses);
            poses.mulPose(matrix);
            item.submit(poses,out,light,OverlayTexture.NO_OVERLAY,s.outlineColor);
        } finally {poses.popPose();}
        return true;
    }
}
