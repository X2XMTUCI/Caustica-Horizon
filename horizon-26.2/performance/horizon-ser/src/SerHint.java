package dev.keyrin.horizon;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import net.fabricmc.api.ClientModInitializer;

/** Same as -Dcaustica.rt.serHint=true for the matched local build only.
 * Never overwrite a JVM option and never edit the TOML or the original mod. */
public final class SerHint implements ClientModInitializer {
    @Override public void onInitializeClient(){
        try(InputStream in=SerHint.class.getResourceAsStream("/dev/comfyfluffy/caustica/rt/RtComposite.class")){
            if(in==null || !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()))
                .equals("5fb11b30dca2352f1caf975f340c707a7e1ddec2207d73d65990159951bc5b8e"))return;
            Object old=System.getProperties().putIfAbsent("caustica.rt.serHint","true");
            System.out.println("Horizon SER | caustica.rt.serHint="+(old==null?"true":old));
        }catch(Exception ex){
            System.err.println("Horizon SER | skipping hint: "+ex);
        }
    }
}