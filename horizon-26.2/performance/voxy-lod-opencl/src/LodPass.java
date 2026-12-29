package dev.keyrin.voxy;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.voxelization.WorldVoxilizedSectionMipper;
import me.cortex.voxy.common.world.other.Mapper;
import static dev.keyrin.voxy.Device.*;

/** Batches on Voxy's workers, never on a new rendering or saving thread. */
public final class LodPass {
    private static final boolean VALIDATE=Boolean.getBoolean("voxy.lod.validate");
    private static boolean disabled=Boolean.getBoolean("voxy.lod.off");
    private static Device gpu;
    private static WeakReference<Mapper> last=new WeakReference<>(null);
    private static final long[] totals=new long[2], checks=new long[2];
    private static long batches,retries,errors;
    private static final VoxelizedSection reference=VoxelizedSection.createEmpty();

    private static void uploadPalette(Mapper m){
        int from=last.get()==m?gpu.count:0;
        if(from>0 && from==m.getBlockStateCount())return;
        // getStateEntries takes Voxy's registry lock and returns a stable length.
        int count=m.getStateEntries().length;
        if(count<1||count>STATES)throw new IllegalStateException("Unsupported Voxy palette "+count);
        if(count<from)from=0;
        if(count!=from){
            for(int i=from;i<count;i++)gpu.opacity.put(i,m.getBlockStateOpacity(i));
            gpu.update(from,count);
        }
        last=new WeakReference<>(m);
    }
    static synchronized boolean compute(VoxelizedSection[] jobs,int n,Mapper mapper,boolean seed) {
        if(disabled)return false;
        int kind=seed?1:0;
        try{
            if(gpu==null){
                gpu=new Device();
                gpu.open();
                System.out.println("Voxy LOD | OpenCL ready on "+gpu.name+" levels=4 validation="+VALIDATE);
            }
            uploadPalette(mapper);
            for(int i=0;i<n;i++)gpu.source.put(i*BASE,jobs[i].section,0,BASE);
            gpu.execute(n);
            for(int i=0;i<n;i++){
                if(gpu.result.get(i*STRIDE+OUT)!=0){
                    last.clear();
                    if(++retries<=3)System.out.println("Voxy LOD | unmapped id, using original batch");
                    return false;
                }
                if(VALIDATE || checks[kind]<128){
                    System.arraycopy(jobs[i].section,0,reference.section,0,BASE);
                    WorldVoxilizedSectionMipper.mipSection(reference,mapper);
                    for(int j=0;j<OUT;j++)if(reference.section[BASE+j]!=gpu.result.get(i*STRIDE+j)){
                        errors++;
                        throw new IllegalStateException("Voxy parity mismatch at offset "+j+" of "+OUT);
                    }
                    checks[kind]++;
                }
            }
            for(int i=0;i<n;i++)gpu.result.get(i*STRIDE,jobs[i].section,BASE,OUT);
            long previous=totals[kind];
            totals[kind]+=n;batches++;
            if(previous==0 || previous/4096!=totals[kind]/4096 || previous<128 && totals[kind]>=128)report();
            return true;
        }catch(Exception|LinkageError failure){
            disabled=true;
            System.err.println("Voxy LOD | using Voxy CPU fallback: "+failure);
            failure.printStackTrace();
            closeDevice();
            return false;
        }
    }
    private static void report(){
        System.out.printf("Voxy LOD | batches=%d coreSections=%d seedSections=%d coreChecked=%d seedChecked=%d mismatch=%d retries=%d%n",
                batches,totals[0],totals[1],checks[0],checks[1],errors,retries);
    }
    private static void closeDevice(){
        last.clear();
        if(gpu!=null){gpu.close();gpu=null;}
    }
    public static synchronized void shutdown(){
        if(batches>0)report();
        closeDevice();
        Arrays.fill(totals,0);Arrays.fill(checks,0);
        batches=retries=errors=0;
    }
}
