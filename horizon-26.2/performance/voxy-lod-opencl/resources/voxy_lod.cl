// A work group downsamples one 16^3 section. No atomics across sections.
// Voxy packs voxels in X, Z, Y order. Opacity ties prefer X, then Y, then Z.
inline ulong choose8(ulong v[8], __global const int *opacity, uint states, volatile __local int *invalid) {
    int score = -1;
    ulong result = v[7];
    uint sky = 0, emitted = 0;
    #pragma unroll
    for (uint j=0; j<8; ++j) {
        ulong b = v[j];
        uint id = (uint)(b >> 27) & 1048575u;
        uint light = (uint)(b >> 56);
        sky += (light & 240u);
        emitted += (light & 15u);
        if (id) {
            if (id>=states) { atomic_or(invalid,1); continue; }
            int priority = ((j & 1u)<<2) | ((j & 4u)>>1) | ((j & 2u)>>1);
            int next = opacity[id]*16 + priority;
            if (next>score) { result=b; score=next; }
        }
    }
    if(score>=0) return result;
    ulong light = ((sky>>3)&240u) | ((emitted+7u)>>3);
    return (v[7]&0x00ffffffffffffffUL) | (light<<56);
}

__kernel __attribute__((reqd_work_group_size(128,1,1)))
void voxy_section_lod(__global const ulong *voxels, __global const int *opacity, uint states,
                      __global ulong *lod) {
    const uint group=get_group_id(0), tid=get_local_id(0);
    __local ulong levels[584];
    __local int invalid;
    if(tid==0) invalid=0;
    barrier(CLK_LOCAL_MEM_FENCE);
    __global ulong *dst=lod+group*586;
    ulong values[8];
    for(uint i=tid;i<512;i+=128) {
        uint p=(i&7u)*2+((i>>3)&7u)*32+(i>>6)*512;
        #pragma unroll
        for(uint k=0;k<8;++k)
            values[k]=voxels[group*4096 + p + (k&1u) + ((k&2u)<<3) + ((k&4u)<<6)];
        ulong v=choose8(values,opacity,states,&invalid);
        levels[i]=v;
        dst[i]=v;
    }
    barrier(CLK_LOCAL_MEM_FENCE);
    if(tid<64) {
        uint p=(tid&3u)*2+((tid>>2)&3u)*16+(tid>>4)*128;
        #pragma unroll
        for(uint k=0;k<8;++k)
            values[k]=levels[p+(k&1u)+((k&2u)<<2)+((k&4u)<<4)];
        ulong v=choose8(values,opacity,states,&invalid);
        levels[512+tid]=v;
        dst[512+tid]=v;
    }
    barrier(CLK_LOCAL_MEM_FENCE);
    if(tid<8) {
        uint p=512+(tid&1u)*2+(tid&2u)*4+(tid&4u)*8;
        #pragma unroll
        for(uint k=0;k<8;++k)
            values[k]=levels[p+(k&1u)+((k&2u)<<1)+((k&4u)<<2)];
        ulong v=choose8(values,opacity,states,&invalid);
        levels[576+tid]=v;
        dst[576+tid]=v;
    }
    barrier(CLK_LOCAL_MEM_FENCE);
    if(tid==0) {
        #pragma unroll
        for(uint k=0;k<8;++k)values[k]=levels[576+k];
        dst[584]=choose8(values,opacity,states,&invalid);
        dst[585]=(ulong)invalid;
    }
}
