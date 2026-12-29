package dev.keyrin.climate.mixin;
import java.nio.IntBuffer;
import net.minecraft.core.Holder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.ishland.c2me.opts.accel.opencl.common.gen.CLServerWorldContext;
import dev.keyrin.climate.ClimatePass;

@Mixin(targets="com.ishland.c2me.opts.accel.opencl.common.gen.CLServerBatchedBiomeNoiseContext",remap=false)
abstract class BatchMixin {
    @Shadow @Final private ChunkPos startingPos;
    @Shadow @Final private NoiseBasedChunkGenerator generator;
    @Shadow @Final private CLServerWorldContext worldContext;
    @Shadow @Final public static int BATCH_SIZE;
    @Unique private boolean keyrin$enabled;
    @Unique private static final Holder<?>[] keyrin$dispatch=new Holder<?>[0];

    // Element count is consumed by both the pool allocation and host read.
    @ModifyVariable(method="execute0",at=@At("STORE"),index=21,require=1,allow=1)
    private int keyrin$batchSize(int count){
        var source=worldContext.getGeneratedCLSource();
        keyrin$enabled=generator.getBiomeSource() instanceof MultiNoiseBiomeSource &&
            source.getBiomeMappings()==null && source.getGeneratedSource().contains(ClimatePass.KERNEL);
        return keyrin$enabled ? Math.multiplyExact(count,6) : count;
    }
    // Only the enqueue branch needs a non-null mapping. The real biome
    // mappings remain null, so the vanilla/TerraBlender resolver still runs.
    @ModifyExpressionValue(method="execute0",at=@At(value="INVOKE",
        target="Lcom/ishland/c2me/opts/accel/opencl/common/compiler/GeneratedCLSource;getBiomeMappings()[Lnet/minecraft/core/Holder;"),require=1,allow=1)
    private Holder<?>[] keyrin$dispatchClimate(Holder<?>[] original){
        return keyrin$enabled ? keyrin$dispatch : original;
    }
    @ModifyConstant(method="execute0",constant=@Constant(stringValue="df_biome_multinoise_kernel"),require=1)
    private String keyrin$kernelName(String original){
        return keyrin$enabled ? ClimatePass.KERNEL : original;
    }
    @WrapOperation(method="lambda$execute0$4",at=@At(value="INVOKE",
        target="Lcom/ishland/c2me/opts/accel/opencl/common/gen/CLServerBatchedBiomeNoiseContext;genBiomesFallback(Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/util/StaticCache2D;)V"),require=1)
    private void keyrin$resolve(@Coerce Object self,StaticCache2D<ProtoChunk> chunks,StaticCache2D<?> managers,
                                Operation<Void> original,@Local(argsOnly=true) IntBuffer data){
        if(!keyrin$enabled||ClimatePass.ACTIVE.get()!=null){original.call(self,chunks,managers);return;}
        int cx=startingPos.x(),cz=startingPos.z(),y=chunks.get(cx,cz).getHeightAccessorForGeneration().getMinY();
        ClimatePass pass=new ClimatePass(data,cx,cz,y,BATCH_SIZE);
        ClimatePass.ACTIVE.set(pass);
        try{original.call(self,chunks,managers);}
        finally{ClimatePass.ACTIVE.remove();}
        pass.report();
    }
}
