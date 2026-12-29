import dev.keyrin.horizon.SerHint;
public final class Check {
    public static void main(String[] args) {
        String key="caustica.rt.serHint";
        System.clearProperty(key);
        new SerHint().onInitializeClient();
        if(args.length>0){
            if(System.getProperty(key)!=null)throw new AssertionError("should skip unmatched renderer");
        }else if(!"true".equals(System.getProperty(key)))throw new AssertionError("SER not enabled");
        System.setProperty(key,"false");
        new SerHint().onInitializeClient();
        if(!"false".equals(System.getProperty(key)))throw new AssertionError("explicit off was lost");
        System.out.println("PASS");
    }
}