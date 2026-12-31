package tv.updates;

import android.content.*;
import android.content.pm.PackageManager;

public final class AfterUpdate extends BroadcastReceiver {
 public static void mark(Context c,int version){
  c.getSharedPreferences("tv_install",0).edit().putInt("target",version)
    .putLong("when",System.currentTimeMillis()).commit();
 }
 public void onReceive(Context c,Intent event){
  if(!Intent.ACTION_MY_PACKAGE_REPLACED.equals(event.getAction()))return;
  SharedPreferences p=c.getSharedPreferences("tv_install",0);
  int target=p.getInt("target",-1);
  long elapsed=System.currentTimeMillis()-p.getLong("when",0);
  p.edit().clear().commit();
  try{
   String id=c.getPackageName();
   PackageManager pm=c.getPackageManager();
   if(elapsed<0 || elapsed>1800000L || target!=pm.getPackageInfo(id,0).versionCode)return;
   Intent launch=pm.getLeanbackLaunchIntentForPackage(id);
   if(launch==null)launch=pm.getLaunchIntentForPackage(id);
   if(launch!=null)c.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));
  }catch(Exception unavailable){android.util.Log.w("TVUpdate","Abra o app pelo menu do Fire TV");}
 }
}
