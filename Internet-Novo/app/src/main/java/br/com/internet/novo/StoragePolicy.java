package br.com.internet.novo;

/** Pure logic for the rolling storage budget. Measured in MiB (1024*1024). */
public final class StoragePolicy {
    public static final long LIMIT_BYTES=70L*1024*1024;
    public static final long RECOVERY_BYTES=56L*1024*1024;
    public static final long CLEANUP_COOLDOWN_MS=180000L;
    private StoragePolicy(){}
    /** Hysteresis prevents mode changes near the limit. Unknown readings retain the current mode. */
    public static boolean cachePressure(long measured,boolean currentlyPressured){
        if(measured<0L)return currentlyPressured;
        return measured>=LIMIT_BYTES||(currentlyPressured&&measured>RECOVERY_BYTES);
    }
    public static boolean shouldClean(long measured,long lastCleanup,long now){
        return measured>=LIMIT_BYTES&&(lastCleanup<0L||now-lastCleanup>=CLEANUP_COOLDOWN_MS);
    }
    /** Android dataBytes already includes cached bytes; do not double-count cache. */
    public static long total(long appBytes,long dataBytes){
        if(appBytes<0L||dataBytes<0L)return -1L;
        return Long.MAX_VALUE-appBytes<dataBytes?Long.MAX_VALUE:appBytes+dataBytes;
    }
}
