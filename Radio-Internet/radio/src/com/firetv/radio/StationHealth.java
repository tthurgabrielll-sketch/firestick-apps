package com.firetv.radio;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/** Hide exhausted sources temporarily, without deleting favorite IDs or punishing offline devices. */
final class StationHealth {
    private static final long COOLDOWN=24*60*60*1000L;
    private static final String PORTAL="portal-corinto";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("station_health",0);}
    static boolean hidden(Context c,String id){
        return id!=null&&!PORTAL.equals(id)&&prefs(c).getLong(id,0L)>System.currentTimeMillis();
    }
    static void played(Context c,String id){
        if(id!=null&&prefs(c).contains(id))prefs(c).edit().remove(id).apply();
    }
    static boolean networkValidated(Context c){
        try{ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n=cm==null?null:cm.getActiveNetwork();
            NetworkCapabilities caps=n==null?null:cm.getNetworkCapabilities(n);
            return caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        }catch(RuntimeException e){return false;}
    }
    static boolean exhausted(Context c,String id){
        if(id==null||PORTAL.equals(id)||!networkValidated(c))return false;
        prefs(c).edit().putLong(id,System.currentTimeMillis()+COOLDOWN).apply();return true;
    }
    static void reset(Context c){prefs(c).edit().clear().apply();}
}
