package dev.keyrin.voxy.mixin;

import dev.keyrin.voxy.LodBatch;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.other.Mapper;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="mobius.voxyseedgen.voxy.VoxyChunkWriter",remap=false)
abstract class SeedWriterMixin {
    @WrapMethod(method="chunkFinished")
    private void keyrin$batch(int x,int z,Operation<Void> original){
        var b=LodBatch.begin(true);
        try{original.call(x,z);}finally{b.flush();}
    }

    @Redirect(method="chunkFinished",at=@At(value="INVOKE",target="Lme/cortex/voxy/common/voxelization/WorldVoxilizedSectionMipper;mipSection(Lme/cortex/voxy/common/voxelization/VoxelizedSection;Lme/cortex/voxy/common/world/other/Mapper;)V"),require=1,allow=1)
    private void keyrin$deferMip(VoxelizedSection section,Mapper mapper){LodBatch.request(section,mapper);}
    @Redirect(method="chunkFinished",at=@At(value="INVOKE",target="Lme/cortex/voxy/common/world/WorldUpdater;insertUpdate(Lme/cortex/voxy/common/world/WorldEngine;Lme/cortex/voxy/common/voxelization/VoxelizedSection;)V"),require=1,allow=1)
    private void keyrin$insert(WorldEngine world,VoxelizedSection section){LodBatch.insert(world,section);}
}
