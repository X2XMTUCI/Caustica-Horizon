package dev.keyrin.voxy;

import java.util.Arrays;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldUpdater;
import me.cortex.voxy.common.world.other.Mapper;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.voxelization.WorldVoxilizedSectionMipper;

/** A batch stays on its original Voxy worker. Keep the world referenced until
 * every corresponding update has returned. Never retain the producer's reused array. */
public final class LodBatch {
    public static final int CAP=Device.CAP;
    private static final ThreadLocal<LodBatch> LOCAL=ThreadLocal.withInitial(LodBatch::new);
    private final VoxelizedSection[] slots=new VoxelizedSection[CAP], jobs=new VoxelizedSection[CAP];
    private int used,n;
    private boolean seed;
    private WorldEngine world;
    private VoxelizedSection pending;
    public static LodBatch begin(boolean seed){
        var b=LOCAL.get();
        if(b.used!=0||b.pending!=null)throw new IllegalStateException("Nested Voxy batch");
        b.seed=seed;
        return b;
    }
    public static void request(VoxelizedSection s,Mapper m){
        LOCAL.get().pending=s;
    }
    public static void insert(WorldEngine world,VoxelizedSection s){
        var b=LOCAL.get();
        boolean mip=(b.pending==s);b.pending=null;
        if(b.world!=null && (b.world!=world||b.used>=CAP))b.flush();
        if(b.world==null){world.acquireRef();b.world=world;}
        var copy=b.slots[b.used];
        if(copy==null)b.slots[b.used]=copy=VoxelizedSection.createEmpty();
        copy.setPosition(s.x,s.y,s.z);copy.lvl0NonAirCount=s.lvl0NonAirCount;
        System.arraycopy(s.section,0,copy.section,0,mip?Device.BASE:Device.BASE+Device.OUT);
        if(mip)b.jobs[b.n++]=copy;
        b.used++;
    }
    public void flush(){
        pending=null;
        if(world==null)return;
        try{
            if(n!=0 && !LodPass.compute(jobs,n,world.getMapper(),seed)){
                for(int i=0;i<n;i++)WorldVoxilizedSectionMipper.mipSection(jobs[i],world.getMapper());
            }
            for(int i=0;i<used;i++)WorldUpdater.insertUpdate(world,slots[i]);
        }finally{
            var finished=world;
            world=null;used=n=0;
            finished.releaseRef();
        }
    }
}
