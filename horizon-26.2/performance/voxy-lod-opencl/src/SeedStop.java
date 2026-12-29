package dev.keyrin.voxy;

import mobius.voxyseedgen.voxy.SeedFill;

public final class SeedStop {
    private SeedStop(){}
    public static void beforeStorageClose(){
        // Called before VoxyCommon unpublishes the instance. Stop without
        // changing SeedGen's "continuous" preference. Do not deadlock the renderer.
        if(!SeedFill.stopForWorldClosing())return;
        long start=System.nanoTime();
        while(SeedFill.stillWorking() && System.nanoTime()-start<5_000_000_000L){
            try{Thread.sleep(10);}catch(InterruptedException ex){Thread.currentThread().interrupt();break;}
        }
        System.out.printf("Voxy LOD | SeedGen stopped=%b waitMs=%d%n",!SeedFill.stillWorking(),(System.nanoTime()-start)/1000000);
    }
}
