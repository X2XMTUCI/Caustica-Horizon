package dev.keyrin.climate.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.keyrin.climate.ClimatePass;

@Mixin(targets="com.ishland.c2me.opts.accel.opencl.common.compiler.GeneratedCLSource",remap=false)
abstract class SourceMixin {
    @ModifyVariable(method="<init>",at=@At("HEAD"),index=3,argsOnly=true,require=1)
    private static String keyrin$kernel(String src){
        if(!src.contains("kernel void df_biome_multinoise_kernel") || src.contains(ClimatePass.KERNEL))return src;
        return src+ClimatePass.SOURCE;
    }
}
