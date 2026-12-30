package br.com.internet.novo;
public final class StoragePolicyTest {
    private static int n;
    private static void check(boolean v,String message){if(!v)throw new AssertionError(message);n++;}
    public static void main(String[] args){
        long m=1024L*1024;
        check(!StoragePolicy.cachePressure(69*m,false),"below 70 MB");
        check(StoragePolicy.cachePressure(70*m,false),"70 MB threshold inclusive");
        check(StoragePolicy.cachePressure(200*m,false),"over budget");
        check(StoragePolicy.cachePressure(65*m,true),"retain economy during decline");
        check(!StoragePolicy.cachePressure(56*m,true),"recovery threshold");
        check(!StoragePolicy.cachePressure(-1,false),"unknown measurement");
        check(StoragePolicy.cachePressure(-1,true),"unknown keeps pressure");
        check(StoragePolicy.shouldClean(70*m,-1,0),"first automatic cleanup");
        check(!StoragePolicy.shouldClean(69*m,-1,0),"no premature cleanup");
        check(!StoragePolicy.shouldClean(90*m,1000,179000),"prevent cleanup loop");
        check(StoragePolicy.shouldClean(90*m,1000,181000),"subsequent cleanup after cooldown");
        check(StoragePolicy.total(10*m,60*m)==70*m,"app plus data, cache counted once");
        check(StoragePolicy.total(-1,10*m)==-1,"unknown size");
        check(StoragePolicy.total(Long.MAX_VALUE,1)==Long.MAX_VALUE,"overflow safe");
        System.out.println(n+" storage policy checks passed");
    }
}
