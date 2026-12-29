package dev.keyrin.streaming;

public final class SectionOrder {
    private SectionOrder(){}
    // RtTerrain stores squared horizontal range in the upper bits, with
    // absolute vertical section distance as a 16-bit tie breaker. Keep the
    // tie breaker and add a finite vertical cost to the primary distance.
    public static long adjust(long rank) {
        long dy=rank & 65535L;
        long cost=(6L*dy*dy)<<16;
        return rank > Long.MAX_VALUE-cost ? rank : rank+cost;
    }
}
