package dev.keyrin.voxy.mixin;

import dev.keyrin.voxy.LodBatch;
import java.util.concurrent.atomic.AtomicInteger;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.other.Mapper;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.world.service.VoxelIngestService;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=VoxelIngestService.class,remap=false)
abstract class IngestMixin {
    // One credit after the original queue insertion, before Service.execute().
    // Service still receives one wakeup per job. A wakeup whose credit was
    // consumed by an earlier batch returns immediately. No size() on the deque.
    @Unique private final AtomicInteger keyrin$available=new AtomicInteger();
    @Inject(method={"enqueueIngest","rawIngest0"},at=@At(value="INVOKE",
        target="Lme/cortex/voxy/common/thread/Service;execute()V"),require=3,allow=3)
    private void keyrin$credit(CallbackInfoReturnable<Boolean> ci){
        keyrin$available.incrementAndGet();
    }

    @WrapMethod(method="processJob")
    private void keyrin$batch(Operation<Void> original){
        int left=Math.min(LodBatch.CAP,keyrin$available.getAndUpdate(v->Math.max(0,v-LodBatch.CAP)));
        if(left==0)return;
        LodBatch b=LodBatch.begin(false);
        try{
            while(left>0){left--;original.call();}
        }finally{
            if(left>0)keyrin$available.addAndGet(left);
            b.flush();
        }
    }

    @Redirect(method="processJob",at=@At(value="INVOKE",target="Lme/cortex/voxy/common/voxelization/WorldVoxilizedSectionMipper;mipSection(Lme/cortex/voxy/common/voxelization/VoxelizedSection;Lme/cortex/voxy/common/world/other/Mapper;)V"),require=1,allow=1)
    private void keyrin$deferMip(VoxelizedSection section,Mapper mapper){LodBatch.request(section,mapper);}
    @Redirect(method="processJob",at=@At(value="INVOKE",target="Lme/cortex/voxy/common/world/WorldUpdater;insertUpdate(Lme/cortex/voxy/common/world/WorldEngine;Lme/cortex/voxy/common/voxelization/VoxelizedSection;)V"),require=2,allow=2)
    private void keyrin$insert(WorldEngine world,VoxelizedSection section){LodBatch.insert(world,section);}
}
