import dev.keyrin.streaming.SectionOrder;
import dev.keyrin.streaming.mixin.Guard;

public class Check {
    public static void main(String[] args) {
        Guard g=new Guard();
        g.onLoad("");
        if(g.shouldApplyMixin("","") != Boolean.parseBoolean(args[0])) throw new AssertionError("guard");
        for (long r=0;r<=512;r++) for (int dy=0;dy<64;dy++) {
            long base=(r<<16)|dy;
            long score=SectionOrder.adjust(base);
            if ((score&65535)!=dy || score<base || (dy==0 && score!=base)) throw new AssertionError("order");
            if (SectionOrder.adjust(base+1)<=score || SectionOrder.adjust(base+65536)<=score)
                throw new AssertionError("monotonicity");
        }
        if(SectionOrder.adjust(25L<<16)>=SectionOrder.adjust(8)) throw new AssertionError("nearby surface");
        System.out.println("Horizon Streaming PASS");
    }
}
