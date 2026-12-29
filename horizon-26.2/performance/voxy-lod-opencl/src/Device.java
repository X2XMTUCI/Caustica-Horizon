package dev.keyrin.voxy;

import java.nio.*;
import java.nio.charset.StandardCharsets;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.opencl.CL10.*;

/** One in-order command queue, owned by this extension. All calls under LodPass's lock. */
final class Device implements AutoCloseable {
    static final int CAP=32, BASE=4096, OUT=585, STRIDE=586, STATES=1<<20;
    private long ctx,q,program,kernel,input,table,output;
    private ByteBuffer upload,download;
    LongBuffer source,result;
    IntBuffer opacity;
    int count;
    String name;

    private static void check(int status) {
        if(status!=CL_SUCCESS) throw new IllegalStateException("OpenCL code "+status);
    }
    void open() throws Exception {
        try(var stack=MemoryStack.stackPush()) {
            IntBuffer err=stack.callocInt(1);
            check(clGetPlatformIDs(null,err));
            var platforms=stack.mallocPointer(err.get(0));
            check(clGetPlatformIDs(platforms,(IntBuffer)null));
            long platform=0,device=0;
            var text=stack.calloc(1024);
            for(int i=0;i<platforms.remaining();i++) {
                long p=platforms.get(i);
                if(clGetDeviceIDs(p,CL_DEVICE_TYPE_GPU,null,err)!=0)continue;
                var ids=stack.mallocPointer(err.get(0));
                check(clGetDeviceIDs(p,CL_DEVICE_TYPE_GPU,ids,(IntBuffer)null));
                for(int j=0;j<ids.remaining();j++){
                    long d=ids.get(j);
                    if(clGetDeviceInfo(d,CL_DEVICE_NAME,text,null)!=0)continue;
                    String n=memUTF8(memAddress(text));
                    if(device==0 || n.contains("NVIDIA")){device=d;platform=p;name=n;}
                }
            }
            if(device==0)throw new IllegalStateException("No OpenCL GPU");
            ctx=clCreateContext(stack.pointers(CL_CONTEXT_PLATFORM,platform,0L),device,null,0,err);check(err.get(0));
            q=clCreateCommandQueue(ctx,device,0,err);check(err.get(0));
            try(var in=Device.class.getResourceAsStream("/voxy_lod.cl")){
                program=clCreateProgramWithSource(ctx,new String(in.readAllBytes(),StandardCharsets.UTF_8),err);
            }
            check(err.get(0));
            int rc=clBuildProgram(program,device,"-cl-std=CL1.2",null,0);
            if(rc!=0){
                var msg=stack.calloc(8192);
                clGetProgramBuildInfo(program,device,CL_PROGRAM_BUILD_LOG,msg,null);
                throw new IllegalStateException("Kernel build "+rc+" "+memUTF8(memAddress(msg)));
            }
            kernel=clCreateKernel(program,"voxy_section_lod",err);check(err.get(0));
            input=clCreateBuffer(ctx,CL_MEM_READ_ONLY,CAP*BASE*8L,err);check(err.get(0));
            table=clCreateBuffer(ctx,CL_MEM_READ_ONLY,STATES*4L,err);check(err.get(0));
            output=clCreateBuffer(ctx,CL_MEM_WRITE_ONLY,CAP*STRIDE*8L,err);check(err.get(0));
            check(clSetKernelArg1p(kernel,0,input));check(clSetKernelArg1p(kernel,1,table));
            check(clSetKernelArg1p(kernel,3,output));
            upload=memAlloc(CAP*BASE*8).order(ByteOrder.nativeOrder());
            download=memAlloc(CAP*STRIDE*8).order(ByteOrder.nativeOrder());
            source=upload.asLongBuffer();result=download.asLongBuffer();
            opacity=memAllocInt(STATES);
        }
    }
    void update(int from,int end) {
        if(from<0 || from>=end || end>STATES)throw new IllegalArgumentException("opacity bounds");
        opacity.clear().limit(end).position(from);
        check(clEnqueueWriteBuffer(q,table,true,4L*from,opacity,null,null));
        opacity.clear();
        check(clSetKernelArg1i(kernel,2,end));
        count=end;
    }
    void execute(int n) {
        if(n<1||n>CAP||count<1)throw new IllegalArgumentException("batch size");
        try(var stack=MemoryStack.stackPush()){
            upload.clear().limit(n*BASE*8);
            download.clear().limit(n*STRIDE*8);
            check(clEnqueueWriteBuffer(q,input,false,0,upload,null,null));
            check(clEnqueueNDRangeKernel(q,kernel,1,null,stack.pointers(n*128L),stack.pointers(128L),null,null));
            check(clEnqueueReadBuffer(q,output,true,0,download,null,null));
        }
    }
    public void close(){
        if(q!=0)clFinish(q);
        if(input!=0)clReleaseMemObject(input);
        if(table!=0)clReleaseMemObject(table);
        if(output!=0)clReleaseMemObject(output);
        if(kernel!=0)clReleaseKernel(kernel);
        if(program!=0)clReleaseProgram(program);
        if(q!=0)clReleaseCommandQueue(q);
        if(ctx!=0)clReleaseContext(ctx);
        ctx=q=program=kernel=input=table=output=0;
        if(upload!=null)memFree(upload);
        if(download!=null)memFree(download);
        if(opacity!=null)memFree(opacity);
        upload=download=null;source=result=null;opacity=null;
    }
}
