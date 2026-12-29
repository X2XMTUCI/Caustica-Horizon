package dev.keyrin.voxy;

import java.util.Random;
import java.util.Arrays;

public final class DeviceTest {
    static long[] mip(long[] input,int[] opacity) {
        long[] data=Arrays.copyOf(input,4681);
        int start=0,next=4096;
        for(int w=16;w>=2;w/=2){
            int src=start;start=next;
            for(int y=0;y<w;y+=2)for(int z=0;z<w;z+=2)for(int x=0;x<w;x+=2){
                int max=-1,sky=0,emitted=0;
                long selected=0,last=0;
                for(int dx=0;dx<2;dx++)for(int dy=0;dy<2;dy++)for(int dz=0;dz<2;dz++){
                    long b=data[src+(y+dy)*w*w+(z+dz)*w+x+dx];
                    int id=(int)(b>>>27)&1048575;
                    if(id!=0 && opacity[id]>=max){max=opacity[id];selected=b;}
                    last=b;sky+=(int)(b>>>60);emitted+=(int)(b>>>56)&15;
                }
                data[next++]=max<0?(last&0x00ffffffffffffffL)|((long)(sky/8)<<60)|((long)((emitted+7)/8)<<56):selected;
            }
        }
        return data;
    }
    public static void main(String[] args) throws Exception {
        var random=new Random(43);
        try(var d=new Device()){
            d.open();
            System.out.println("GPU "+d.name);
            int[] opacity=new int[301];
            for(int i=0;i<opacity.length;i++)d.opacity.put(i,opacity[i]=random.nextInt(16));
            d.update(0,200);d.update(200,301);
            int samples=0;
            for(int n:new int[]{1,2,7,32,31,16,3,32,32,32,32,32,32,32,32,32,32}){
                long[][] ref=new long[n][];
                for(int s=0;s<n;s++){
                    long[] v=new long[4096];
                    for(int i=0;i<4096;i++){
                        int id=s%5==0?0:s%5==1?1:s%5==2?random.nextInt(3):s%5==3&&random.nextInt(128)>0?0:random.nextInt(301);
                        v[i]=((long)random.nextInt(256)<<56)|((long)random.nextInt(512)<<47)|((long)id<<27);
                    }
                    d.source.put(s*4096,v);
                    ref[s]=mip(v,opacity);
                }
                d.execute(n);
                for(int s=0;s<n;s++){
                    if(d.result.get(s*586+585)!=0)throw new AssertionError("invalid");
                    for(int i=0;i<585;i++){
                        if(d.result.get(s*586+i)!=ref[s][i+4096])throw new AssertionError("Mismatch s="+s+" i="+i);
                        samples++;
                    }
                }
            }
            d.source.put(0,400L<<27);d.execute(1);
            if(d.result.get(585)==0)throw new AssertionError("invalid id undetected");
            System.out.println("PASS "+samples+" matching LOD voxels, invalid id detected");
        }
    }
}
