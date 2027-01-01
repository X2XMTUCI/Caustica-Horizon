// Device-local NVIDIA NGX feature 15. All commands are recorded on the game
// queue. Resources, feature and matrices live until the host's device-idle release.
#include <vulkan/vulkan.h>
#include <nvsdk_ngx_defs_vk.h>
struct VkLate {
    using InitFn=int(__cdecl*)(void*,unsigned long long,const wchar_t*,void*,void*,void*,void*,void*,int,const void*);
    using CreateFn=int(__cdecl*)(void*,void*,int,void*,void**);
    using EvalFn=int(__cdecl*)(void*,void*,const void*,const void*,void*);
    using FreeFn=int(__cdecl*)(void*,void*);
    HMODULE shim{},runtime{};
    PFN_vkCmdUpdateBuffer update{};
    PFN_vkCmdPipelineBarrier barrier{};
    CreateFn create{};EvalFn evaluate{}; FreeFn release{},shutdown{};
    FARPROC createFn{},evalFn{},freeFn{},shutdownFn{};
    VkDevice device{};
    void* feature{};
    mfgunlock::nr::Parameters params;
    NVSDK_NGX_Resource_VK src{},z{},dst{},mat{};
    unsigned index=0;
    fw::runtime::Inputs in{};
    ~VkLate(){
        if(feature && release)release(freeFn,feature);
        if(device && shutdown)shutdown(shutdownFn,device);
        if(runtime)FreeLibrary(runtime);
        if(shim)FreeLibrary(shim);
    }
    static void image(NVSDK_NGX_Resource_VK& r, jlong i, jlong v, int w, int h, VkFormat fmt, bool write){
        r.Type=NVSDK_NGX_RESOURCE_VK_TYPE_VK_IMAGEVIEW;r.ReadWrite=write;
        auto& info=r.Resource.ImageViewInfo;
        info.Image=(VkImage)i;info.ImageView=(VkImageView)v;
        info.Width=w;info.Height=h;info.Format=fmt;
        info.SubresourceRange={VK_IMAGE_ASPECT_COLOR_BIT,0,1,0,1};
    }
    void subrect(const char* label,unsigned w,unsigned h){
        std::string key(label);
        params.Set((key+".Subrect.Base.X").c_str(),0u);
        params.Set((key+".Subrect.Base.Y").c_str(),0u);
        params.Set((key+".Subrect.Width").c_str(),w);
        params.Set((key+".Subrect.Height").c_str(),h);
    }
    int start(VkInstance instance,VkPhysicalDevice gpu,VkDevice dev,jlong* a,int w,int h,int dw,int dh){
        if(!mfgModule||setting(L"HoldNearCm",0)>0||setting(L"Debug",0))return -10;
        wchar_t path[2048]{};
        GetPrivateProfileStringW(L"FrameWarp",L"RuntimePath",L"",path,2048,ini.c_str());
        fw::runtime::Host files;
        files.Locate(dir,*path?std::wstring(path):(dir/L"FrameWarp"/L"nvngx_latewarp.dll").wstring());
        if(!files.located())return -11;
        const auto own=files.VkRuntimeCopy();
        if(own.empty()||!mfgunlock::nr::internal::SignedByNvidia(own))return -12;
        shim=LoadLibraryW(files.VkShim().c_str());
        runtime=LoadLibraryExW(own.c_str(),nullptr,LOAD_WITH_ALTERED_SEARCH_PATH);
        HMODULE vk=GetModuleHandleW(L"vulkan-1.dll");if(!vk||!runtime||!shim)return -13;
        auto gipa=(PFN_vkGetInstanceProcAddr)GetProcAddress(vk,"vkGetInstanceProcAddr");
        auto gdpa=(PFN_vkGetDeviceProcAddr)GetProcAddress(vk,"vkGetDeviceProcAddr");
        if(!gipa||!gdpa)return -14;
        update=(PFN_vkCmdUpdateBuffer)gdpa(dev,"vkCmdUpdateBuffer");
        barrier=(PFN_vkCmdPipelineBarrier)gdpa(dev,"vkCmdPipelineBarrier");
        auto init=(InitFn)GetProcAddress(shim,"MfgNr_VkInit");
        auto initFn=GetProcAddress(runtime,"NVSDK_NGX_VULKAN_Init_Ext2");
        create=(CreateFn)GetProcAddress(shim,"MfgNr_Create");
        evaluate=(EvalFn)GetProcAddress(shim,"MfgNr_Evaluate");
        release=(FreeFn)GetProcAddress(shim,"MfgNr_Release");
        shutdown=(FreeFn)GetProcAddress(shim,"MfgNr_ShutdownDevice");
        createFn=GetProcAddress(runtime,"NVSDK_NGX_VULKAN_CreateFeature");
        evalFn=GetProcAddress(runtime,"NVSDK_NGX_VULKAN_EvaluateFeature");
        freeFn=GetProcAddress(runtime,"NVSDK_NGX_VULKAN_ReleaseFeature");
        shutdownFn=GetProcAddress(runtime,"NVSDK_NGX_VULKAN_Shutdown1");
        if(!update||!barrier||!init||!initFn||!create||!createFn||!evaluate||!evalFn||!freeFn||!release||!shutdown||!shutdownFn)return -15;
        wchar_t tmp[MAX_PATH]{};GetTempPathW(MAX_PATH,tmp);
        int r=init(initFn,0x1000000ull,tmp,instance,gpu,dev,gipa,gdpa,0x15,nullptr);
        if(r!=1)return r;
        device=dev;
        image(src,a[0],a[1],w,h,VK_FORMAT_R8G8B8A8_UNORM,false);
        image(dst,a[2],a[3],w,h,VK_FORMAT_R8G8B8A8_UNORM,true);
        image(z,a[4],a[5],dw,dh,VK_FORMAT_R32_SFLOAT,false);
        mat.Type=NVSDK_NGX_RESOURCE_VK_TYPE_VK_BUFFER;mat.ReadWrite=false;
        mat.Resource.BufferInfo.Buffer=(VkBuffer)a[6];mat.Resource.BufferInfo.SizeInBytes=256;
        params.Set("CreationNodeMask",1u);params.Set("VisibilityNodeMask",1u);
        params.Set("Latewarp.Output.Width",unsigned(w));params.Set("Latewarp.Output.Height",unsigned(h));
        for(auto key:{"Latewarp.HudlessColor","Latewarp.Output","Latewarp.Backbuffer","Latewarp.UIColorAlpha"})
            subrect(key,w,h);
        subrect("Latewarp.Depth",dw,dh);subrect("Latewarp.NoWarpMask",0,0);
        for(auto key:{"Latewarp.NoWarpMask","Latewarp.Backbuffer","Latewarp.UIColorAlpha","MotionVectors"})
            params.Set(key,static_cast<void*>(nullptr));
        params.Set("Latewarp.HudlessColor",(void*)&src);params.Set("Depth",(void*)&z);
        params.Set("Output",(void*)&dst);params.Set("Latewarp.MatrixBuffer",(void*)&mat);
        params.Set("Latewarp.WorldToViewMatrix",(void*)in.target_view.data());
        params.Set("Latewarp.ViewToClipMatrix",(void*)in.target_proj.data());
        params.Set("Latewarp.PrevRenderedWorldToViewMatrix",(void*)in.drawn_view.data());
        params.Set("Latewarp.PrevRenderedViewToClipMatrix",(void*)in.drawn_proj.data());
        params.Set("Latewarp.DepthInverted",1u);params.Set("Latewarp.EvalFlags",0u);
        params.Set("Latewarp.UsePremultiplyUIAlpha",0u);params.Set("Latewarp.IsRenderedFrame",0u);
        return 1;
    }
    int run(VkCommandBuffer cmd,float* matrices,double dx,double dy){
        if(!camera(in,matrices,dx,dy,turnLimit))return -21;
        if(!feature){
            int r=create(createFn,cmd,15,&params,&feature);
            if(r!=1||!feature)return r==1?-22:r;
            logWarp("NVIDIA NGX 15 created on the Minecraft Vulkan device");
        }
        float data[32];
        if(!fw::math::MatrixBuffer(in.target_view.data(),in.target_proj.data(),in.drawn_view.data(),in.drawn_proj.data(),data))return -23;
        update(cmd,mat.Resource.BufferInfo.Buffer,0,sizeof data,data);
        VkMemoryBarrier mem{VK_STRUCTURE_TYPE_MEMORY_BARRIER};
        mem.srcAccessMask=VK_ACCESS_TRANSFER_WRITE_BIT;mem.dstAccessMask=VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_UNIFORM_READ_BIT;
        barrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,0,1,&mem,0,nullptr,0,nullptr);
        params.Set("Latewarp.FrameID",++index);
        const int r=evaluate(evalFn,cmd,feature,&params,nullptr);
        if(r!=1)fprintf(stderr,"[MFG-VK] Vulkan EvaluateFeature error 0x%x\n",r);
        return r;
    }
};
static std::unique_ptr<VkLate> late;
extern "C" JNIEXPORT jint JNI_FN(vkStart)(JNIEnv* env,jclass,jlong inst,jlong pd,jlong dev,jlongArray a,jint w,jint h,jint dw,jint dh){
    try{
        if(late||linkVK||env->GetArrayLength(a)!=7)return -30;
        jlong data[7];env->GetLongArrayRegion(a,0,7,data);
        auto obj=std::make_unique<VkLate>();
        int r=obj->start((VkInstance)inst,(VkPhysicalDevice)pd,(VkDevice)dev,data,w,h,dw,dh);
        if(r==1)late=std::move(obj);
        return r;
    }catch(...){return -31;}
}
extern "C" JNIEXPORT jint JNI_FN(vkRun)(JNIEnv* env,jclass,jlong cmd,jfloatArray a,jdouble x,jdouble y){
    try{
        if(!late||env->GetArrayLength(a)!=32)return -32;
        float m[32];env->GetFloatArrayRegion(a,0,32,m);
        return late->run((VkCommandBuffer)cmd,m,x,y);
    }catch(...){return -33;}
}
extern "C" JNIEXPORT void JNI_FN(vkClose)(JNIEnv*,jclass){
    if(late)fprintf(stderr,"[MFG-VK] NVIDIA Vulkan NGX 15 closed, evaluations=%u\n",late->index);
    late.reset();
}
