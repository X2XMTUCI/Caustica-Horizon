package dev.keyrin.streaming.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.multiplayer.ClientChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import dev.keyrin.streaming.SectionOrder;

// Restrict the change to selecting missing sections. Existing groups of
// edits and remeshes retain the renderer's own priority and synchronization.
@Mixin(targets="dev.comfyfluffy.caustica.rt.terrain.RtTerrain",remap=false)
abstract class QueueMixin {
    @Shadow private boolean neighborChunksReady(ClientChunkCache chunks,int x,int z) { throw new AssertionError(); }
    @Shadow private static int sectionX(long key) { throw new AssertionError(); }
    @Shadow private static int sectionZ(long key) { throw new AssertionError(); }

    // One readiness check per column per dispatch pass. No references to a
    // level or to any chunk are retained. The renderer still validates again
    // immediately before dispatching.
    @Unique private final Long2ByteOpenHashMap horizon$ready=new Long2ByteOpenHashMap();
    @Inject(method="dispatchMissingBuilds",at=@At("HEAD"),require=1)
    private void horizon$reset(CallbackInfo ci) {
        horizon$ready.clear();
    }
    @ModifyExpressionValue(method="dispatchMissingBuilds", at=@At(value="INVOKE",
        target="Ldev/comfyfluffy/caustica/rt/terrain/RtTerrain;distanceRank(JIII)J"),require=1,allow=1)
    private long horizon$distance(long rank,@Local(ordinal=0) long key,
                                  @Local(argsOnly=true) ClientChunkCache chunks) {
        // RtTerrain encodes the signed section Y in the high 12 bits.
        long column=key & 0x000fffffffffffffL;
        byte state=horizon$ready.get(column);
        if(state==0){
            state=(byte)(neighborChunksReady(chunks,sectionX(key),sectionZ(key))?1:-1);
            horizon$ready.put(column,state);
        }
        // Keep unavailable edges out of the limited candidate heap while
        // there is eligible work. They remain queued until neighbors arrive.
        return state>0 ? SectionOrder.adjust(rank) : Long.MAX_VALUE;
    }
}
