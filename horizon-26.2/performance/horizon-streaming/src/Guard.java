package dev.keyrin.streaming.mixin;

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
        if (Boolean.getBoolean("horizon.streaming.original")) return;
        try (InputStream in=Guard.class.getResourceAsStream("/dev/comfyfluffy/caustica/rt/terrain/RtTerrain.class")) {
            ok = in != null && HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()))
                .equals("7465a95b804503dfa1e12b8ff7deb70d921fc79945c46d0b8bc05648615b92d7");
        } catch (Exception ex) { ok=false; }
        if (!ok) System.out.println("Horizon Streaming | unrecognized renderer, leaving original order");
    }
    public boolean shouldApplyMixin(String target,String mixin){return ok;}
    public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){
        System.out.println("Horizon Streaming | 3D terrain queue enabled");
    }
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> own,Set<String> other){}
    public List<String> getMixins(){return null;}
    public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
