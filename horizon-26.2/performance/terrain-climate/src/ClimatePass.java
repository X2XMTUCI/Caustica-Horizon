package dev.keyrin.climate;

import java.nio.IntBuffer;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.world.level.biome.Climate;

/** One transient batch per C2ME completion thread. The IntBuffer is owned by
 * C2ME and must never escape the synchronous call into its biome delegate. */
public final class ClimatePass {
    public static final String KERNEL="keyrin_quart_climate_v1";
    public static final String SOURCE="""

        #ifdef DF_COMPILE_BIOME_MULTINOISE_KERNEL
        __attribute__((reqd_work_group_size(8,8,1)))
        kernel void keyrin_quart_climate_v1(global const void *constants, global void *temporary,
            global int *samples, int x0, int z0, int y0, uint width, uint depth, uint height) {
            uint x=get_global_id(0), z=get_global_id(1), y=get_global_id(2);
            if(x>=width || y>=height || z>=depth) return;
            sample_int32_ctx_t p=make_sample_int32_ctx(constants,temporary,
                4*(x0+(int)x),4*(y0+(int)y),4*(z0+(int)z),MASK_enableFlatCache);
            uint index=6*((y*depth+z)*width+x);
            samples[index]=convert_int_sat_rtz(convert_float_rte(df_binding_temperature(p))*10000.0f);
            samples[index+1]=convert_int_sat_rtz(convert_float_rte(df_binding_vegetation(p))*10000.0f);
            samples[index+2]=convert_int_sat_rtz(convert_float_rte(df_binding_continents(p))*10000.0f);
            samples[index+3]=convert_int_sat_rtz(convert_float_rte(df_binding_erosion(p))*10000.0f);
            samples[index+4]=convert_int_sat_rtz(convert_float_rte(df_binding_depth(p))*10000.0f);
            samples[index+5]=convert_int_sat_rtz(convert_float_rte(df_binding_ridges(p))*10000.0f);
        }
        #endif
        """;
    public static final boolean VALIDATE=Boolean.getBoolean("terrain.climate.validate");
    public static final ThreadLocal<ClimatePass> ACTIVE=new ThreadLocal<>();
    private static final AtomicLong batches=new AtomicLong(),points=new AtomicLong(),diffs=new AtomicLong();
    private final IntBuffer data;
    private final int x0,z0,y0,side,height;
    private long reads,differences;
    public ClimatePass(IntBuffer buffer,int cx,int cz,int y,int size){
        data=buffer;x0=cx*4;z0=cz*4;y0=y>>2;side=size*4;
        height=data.limit()/(6*side*side);
    }
    public Climate.TargetPoint target(int x,int y,int z){
        int i=x-x0,j=y-y0,k=z-z0;
        if(i<0||j<0||k<0||i>=side||k>=side||j>=height)return null;
        int offset=6*((j*side+k)*side+i);
        reads++;
        return new Climate.TargetPoint(data.get(offset),data.get(offset+1),data.get(offset+2),
                data.get(offset+3),data.get(offset+4),data.get(offset+5));
    }
    public void compare(Climate.TargetPoint gpu,Climate.TargetPoint cpu,int x,int y,int z){
        if(!gpu.equals(cpu)){
            differences++;
            if(differences==1 && diffs.get()<3)System.out.println("CLIMATE delta "+x+" "+y+" "+z+" "+gpu+" "+cpu);
        }
    }
    public void report(){
        long count=batches.incrementAndGet(),total=points.addAndGet(reads),d=diffs.addAndGet(differences);
        if(VALIDATE||count==1||count==8||count%1024==0)
            System.out.printf("Terrain Climate | OpenCL batches=%d samples=%d validate=%b delta=%d%n",count,total,VALIDATE,d);
    }
}
