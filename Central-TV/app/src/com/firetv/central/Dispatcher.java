package com.firetv.central;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import org.json.JSONObject;

final class Dispatcher {
    static final String ACTION = "com.firetv.central.OPEN";
    static final String VERB = "com.firetv.central.VERB";
    static Intent intent(String app, String action, String query) {
        if (!("open".equals(action)||"play".equals(action)||"search".equals(action)||"tune".equals(action))) return null;
        if (query==null || query.length()>240 || query.matches("(?s).*[\\x00-\\x1f].*")) return null;
        if (!"open".equals(action)&&query.trim().isEmpty())return null;
        String pkg, cls;
        switch(app) {
            case "youtube": pkg="org.smarttube.stable";cls="com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity";break;
            case "internet": pkg="com.firetv.internet";cls="com.firetv.internet.MainActivity";break;
            case "tv": pkg="com.firetv.tv";cls="com.firetv.tv.MainActivity";break;
            default:return null;
        }
        return new Intent(ACTION).setComponent(new ComponentName(pkg,cls))
                .putExtra(SearchManager.QUERY,query).putExtra(VERB,action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
    static Intent intent(JSONObject cmd) {
        return intent(cmd.optString("app"),cmd.optString("action"),cmd.optString("query"));
    }
    static boolean compatible(Context c,Intent i) {
        if(i==null)return false;
        try {
            Intent probe=new Intent(ACTION).addCategory(Intent.CATEGORY_DEFAULT).setPackage(i.getComponent().getPackageName());
            return c.getPackageManager().resolveActivity(probe,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)!=null;
        } catch (RuntimeException e) {return false;}
    }
    static boolean canLaunchBackground(Context c) {
        return Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(c);
    }
    static String launch(Context c, Intent i) {
        if(!compatible(c,i))return "not_installed";
        if(!(c instanceof Activity)&&!canLaunchBackground(c))return "needs_permission";
        try { c.startActivity(i);return "dispatched"; }
        catch(SecurityException e){return "needs_permission";}
        catch(RuntimeException e){return "error";}
    }
}
