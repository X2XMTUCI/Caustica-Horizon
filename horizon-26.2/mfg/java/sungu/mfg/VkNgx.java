package sungu.mfg;

import dev.comfyfluffy.caustica.rt.RtContext;
import dev.comfyfluffy.caustica.rt.accel.RtImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static sungu.mfg.Warp.check;

// Full NVIDIA late warp, followed only by the guard band repair.
final class VkNgx {
    final int width,height;
    final VkDevice vk;
    RtImage src,dst,z;
    dev.comfyfluffy.caustica.rt.accel.RtBuffer mat;
    long sampler,layout,pool,set,pipelineLayout,pipeline;
    VkNgx(RtContext ctx,int w,int h) {
        this.width=w; this.height=h; this.vk=ctx.vk();
    }
    void create(RtContext ctx,RtImage depth) throws Exception {
        try(var s=MemoryStack.stackPush();var stream=VkNgx.class.getResourceAsStream("/native/ngx_border.spv")){
            byte[] binary=stream.readAllBytes();
            var out=s.mallocLong(1);
            var shader=VkShaderModuleCreateInfo.calloc(s).sType$Default().pCode(s.malloc(binary.length).put(binary).flip());
            var sm=VkSamplerCreateInfo.calloc(s).sType$Default().magFilter(VK_FILTER_LINEAR).minFilter(VK_FILTER_LINEAR)
                .addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                .addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE);
            check(vkCreateSampler(vk,sm,null,out),"turn sampler");sampler=out.get(0);
            var bindings=VkDescriptorSetLayoutBinding.calloc(2,s);
            var sizes=VkDescriptorPoolSize.calloc(2,s);
            var types=new int[]{VK_DESCRIPTOR_TYPE_STORAGE_IMAGE,VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER};
            for(int i=0;i<2;++i){
                bindings.get(i).binding(i).descriptorCount(1).descriptorType(types[i]).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
                sizes.get(i).type(types[i]).descriptorCount(1);
            }
            check(vkCreateDescriptorSetLayout(vk,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,out),"turn descriptors");layout=out.get(0);
            check(vkCreateDescriptorPool(vk,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,out),"turn pool");pool=out.get(0);
            check(vkAllocateDescriptorSets(vk,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(layout)),out),"turn set");set=out.get(0);
            var pc=VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT).size(64);
            check(vkCreatePipelineLayout(vk,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(layout)).pPushConstantRanges(pc),null,out),"turn layout");pipelineLayout=out.get(0);
            check(vkCreateShaderModule(vk,shader,null,out),"turn shader");
            long module=out.get(0);
            try {
                var stage=VkPipelineShaderStageCreateInfo.calloc(s).sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(module).pName(s.UTF8("main"));
                var ci=VkComputePipelineCreateInfo.calloc(1,s).sType$Default().stage(stage).layout(pipelineLayout);
                check(vkCreateComputePipelines(vk,0,ci,null,out),"turn pipeline");pipeline=out.get(0);
            }finally{vkDestroyShaderModule(vk,module,null);}
            src=ctx.createStorageImage(width,height,VK_FORMAT_R8G8B8A8_UNORM,"MFG Vulkan unwarped scene");
            dst=ctx.createStorageImage(width,height,VK_FORMAT_R8G8B8A8_UNORM,"MFG Vulkan turned scene");
            z=ctx.createStorageImage(depth.width,depth.height,VK_FORMAT_R32_SFLOAT,"NGX late warp depth");
            mat=ctx.createBuffer(256,VK_BUFFER_USAGE_TRANSFER_DST_BIT|VK_BUFFER_USAGE_STORAGE_BUFFER_BIT|VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,false,"NGX late warp matrices");
            VkPhysicalDevice gpu=vk.getPhysicalDevice();
            int r=Warp.vkStart(gpu.getInstance().address(),gpu.address(),vk.address(),
                      new long[]{src.image,src.view,dst.image,dst.view,z.image,z.view,mat.handle},width,height,z.width,z.height);
            if(r!=1)throw new IllegalStateException("NGX Vulkan initialization 0x"+Integer.toHexString(r));
            var writes=VkWriteDescriptorSet.calloc(2,s);
            for(int i=0;i<2;i++){
                var info=VkDescriptorImageInfo.calloc(1,s).imageLayout(VK_IMAGE_LAYOUT_GENERAL).imageView(i==0?dst.view:src.view).sampler(i==0?0L:sampler);
                writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorType(types[i]).descriptorCount(1).pImageInfo(info);
            }
            vkUpdateDescriptorSets(vk,writes,null);
        }
    }
    private static void barrier(VkCommandBuffer cmd,VkMemoryBarrier.Buffer b,int from,int to,int read,int write){
        b.get(0).srcAccessMask(read).dstAccessMask(write);
        vkCmdPipelineBarrier(cmd,from,to,0,b,null,null);
    }
    private static void flip(VkCommandBuffer cmd,MemoryStack s,long from,long to,int w,int h){
        var b=VkImageBlit.calloc(1,s);
        b.get(0).srcSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);
        b.get(0).dstSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);
        b.get(0).srcOffsets(1).set(w,h,1);
        b.get(0).dstOffsets(0).set(0,h,0);b.get(0).dstOffsets(1).set(w,0,1);
        vkCmdBlitImage(cmd,from,VK_IMAGE_LAYOUT_GENERAL,to,VK_IMAGE_LAYOUT_GENERAL,b,VK_FILTER_NEAREST);
    }
    int record(RtContext ctx,long image,RtImage depth,float[] matrix,double dx,double dy,float[] history){
        try(var s=MemoryStack.stackPush()){
            var commands=ctx.host().commands();
            var cmd=commands.allocateAndBeginTransientCommandBuffer();
            var b=VkMemoryBarrier.calloc(1,s).sType$Default();
            final int all=VK_PIPELINE_STAGE_ALL_COMMANDS_BIT, transfer=VK_PIPELINE_STAGE_TRANSFER_BIT,compute=VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT;
            final int rw=VK_ACCESS_MEMORY_READ_BIT|VK_ACCESS_MEMORY_WRITE_BIT;
            barrier(cmd,b,all,transfer,rw,VK_ACCESS_TRANSFER_READ_BIT|VK_ACCESS_TRANSFER_WRITE_BIT);
            flip(cmd,s,image,src.image,width,height);
            flip(cmd,s,depth.image,z.image,z.width,z.height);
            barrier(cmd,b,transfer,all,VK_ACCESS_TRANSFER_WRITE_BIT,rw);
            int code=Warp.vkRun(cmd.address(),matrix,dx,dy);
            if(code!=1||!Warp.turn(matrix,dx,dy,history)){
                check(vkEndCommandBuffer(cmd),"end NGX initialization");commands.execute(cmd);
                return code==1?-50:code;
            }
            barrier(cmd,b,all,compute,rw,VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT);
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,pipeline);
            vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,pipelineLayout,0,s.longs(set),null);
            var pc=s.mallocFloat(16).put(matrix,0,12).put(width).put(height).put(1.0f/width).put(1.0f/height).flip();
            vkCmdPushConstants(cmd,pipelineLayout,VK_SHADER_STAGE_COMPUTE_BIT,0,pc);
            vkCmdDispatch(cmd,(width+15)/16,(height+15)/16,1);
            barrier(cmd,b,compute,transfer,VK_ACCESS_SHADER_WRITE_BIT,VK_ACCESS_TRANSFER_READ_BIT|VK_ACCESS_TRANSFER_WRITE_BIT);
            flip(cmd,s,dst.image,image,width,height);
            barrier(cmd,b,transfer,all,VK_ACCESS_TRANSFER_WRITE_BIT,rw);
            check(vkEndCommandBuffer(cmd),"end Vulkan turn");commands.execute(cmd);
            return 1;
        }
    }
    void destroy(){
        Warp.vkClose();
        if(mat!=null)mat.destroy();
        if(z!=null)z.destroy();
        if(pipeline!=0)vkDestroyPipeline(vk,pipeline,null);
        if(pipelineLayout!=0)vkDestroyPipelineLayout(vk,pipelineLayout,null);
        if(pool!=0)vkDestroyDescriptorPool(vk,pool,null);
        if(layout!=0)vkDestroyDescriptorSetLayout(vk,layout,null);
        if(sampler!=0)vkDestroySampler(vk,sampler,null);
        if(src!=null)src.destroy();
        if(dst!=null)dst.destroy();
    }
}
