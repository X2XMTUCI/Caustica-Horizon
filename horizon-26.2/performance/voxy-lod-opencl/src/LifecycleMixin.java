package dev.keyrin.voxy.mixin;

import dev.keyrin.voxy.LodPass;
import me.cortex.voxy.commonImpl.VoxyCommon;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=VoxyCommon.class,remap=false)
abstract class LifecycleMixin {
    @Inject(method="shutdownInstance",at=@At("HEAD"))
    private static void keyrin$stopFill(CallbackInfo ci){
        if(VoxyCommon.getInstance()!=null && FabricLoader.getInstance().isModLoaded("voxyseedgen"))
            dev.keyrin.voxy.SeedStop.beforeStorageClose();
    }
    @Inject(method="shutdownInstance",at=@At("RETURN"))
    private static void keyrin$close(CallbackInfo ci){LodPass.shutdown();}
}
