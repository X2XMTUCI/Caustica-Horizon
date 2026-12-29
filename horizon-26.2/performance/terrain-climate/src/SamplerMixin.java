package dev.keyrin.climate.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import dev.keyrin.climate.ClimatePass;
import net.minecraft.world.level.biome.Climate;

@Mixin(Climate.Sampler.class)
abstract class SamplerMixin {
    @WrapMethod(method="sample")
    private Climate.TargetPoint keyrin$sample(int x,int y,int z,Operation<Climate.TargetPoint> original){
        ClimatePass pass=ClimatePass.ACTIVE.get();
        if(pass!=null){
            Climate.TargetPoint gpu=pass.target(x,y,z);
            if(gpu!=null){
                if(ClimatePass.VALIDATE)pass.compare(gpu,original.call(x,y,z),x,y,z);
                return gpu;
            }
        }
        return original.call(x,y,z);
    }
}
