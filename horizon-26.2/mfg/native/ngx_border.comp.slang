#include "border.hlsli"
// Repair only the unsupported edge of the original NGX output.
struct View {
    float4 x;
    float4 y;
    float4 w;
    float4 size;
};
[[vk::push_constant]] View view;
[[vk::binding(0,0)]] [format("rgba8")] RWTexture2D<float4> outputScene;
[[vk::binding(1,0)]] Sampler2D<float4> inputScene;
[shader("compute")]
[numthreads(16,16,1)]
void main(uint3 id : SV_DispatchThreadID) {
    if (any(id.xy >= uint2(view.size.xy))) return;
    float2 pos = (float2(id.xy)+0.5f) * view.size.zw;
    float4 target = float4((pos-0.5f)*float2(2,-2),0.001f,1.0f);
    float2 clip = float2(dot(target,view.x),dot(target,view.y)) / max(0.01f,dot(target,view.w));
    float2 delta=clip-target.xy;
    float2 guard=min(float2(0.125,0.125),72.0f*view.size.zw);
    if(all(1.0-sign(delta)*target.xy>=3.0*abs(delta)) &&
       all(max(abs(target.xy),abs(clip)) < 1.0-guard)) return;
    outputScene[id.xy]=inputScene.SampleLevel(boundedTurn(target.xy,clip)*float2(0.5,-0.5)+0.5,0);
}
