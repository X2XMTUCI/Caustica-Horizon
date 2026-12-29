package dev.keyrin.climate.mixin;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class Guard implements IMixinConfigPlugin {
    private boolean ok;
    public void onLoad(String name) {
        if (Boolean.getBoolean("terrain.climate.off")) return;
        ok=known("gen/CLServerBatchedBiomeNoiseContext","18a6811a56c12e83b04b80dac3e32ce1cdf8e385c553e32afe673701c40e2927") &&
           known("compiler/GeneratedCLSource","fbcd3cdb229c6e709dd430045cc6091781e6bc65d261e19c44022f30886ec8f0");
        System.out.println("Terrain Climate | compatible OpenCL module="+ok);
    }
    private static boolean known(String file,String hash) {
        try(InputStream in=Guard.class.getResourceAsStream("/com/ishland/c2me/opts/accel/opencl/common/"+file+".class")) {
            return in!=null && HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes())).equals(hash);
        }catch(Exception ex){return false;}
    }
    public boolean shouldApplyMixin(String target,String mixin){return ok;}
    public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){

    }
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> own,Set<String> other){}
    public List<String> getMixins(){return null;}
    public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
