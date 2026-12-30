package com.firetv.common;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;

/** Handles delivered Android intents; cannot intercept Alexa's system microphone. */
public final class VoiceRouter {
    private VoiceRouter(){}
    public static VoiceCommand incoming(Intent i, VoiceCommand.App local) {
        if(i==null)return null;
        try{
            String action=i.getAction(),q=null;
            boolean play=MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH.equals(action);
            if(Intent.ACTION_SEARCH.equals(action)||play){
                q=i.getStringExtra(SearchManager.QUERY);
                if(q==null)q=i.getStringExtra(Intent.EXTRA_TEXT);
            }else if(Intent.ACTION_VIEW.equals(action)&&i.getData()!=null){
                Uri u=i.getData();
                if(!"firetv-apps".equals(u.getScheme())||!local.name().equalsIgnoreCase(u.getHost()))return null;
                q=u.getQueryParameter("q");play="1".equals(u.getQueryParameter("play"));
            }else return null;
            return VoiceCommand.parse(q==null?"":q,local,play);
        }catch(RuntimeException e){return null;}
    }
    public static boolean forward(Activity activity,VoiceCommand command,VoiceCommand.App local){
        if(command==null||command.app==local)return false;
        try{
            Intent intent;
            if(command.app==VoiceCommand.App.YOUTUBE){
                if(command.query.isEmpty()){
                    intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage("org.smarttube.stable");
                }else{
                    Uri uri=new Uri.Builder().scheme("youtube").authority("search").appendQueryParameter("query",command.query).appendQueryParameter("isVoice","true").appendQueryParameter("method",command.play?"play":"search").build();
                    intent=new Intent(Intent.ACTION_VIEW,uri).setPackage("org.smarttube.stable");
                }
            }else{
                String pkg="com.firetv."+command.app.name().toLowerCase(java.util.Locale.ROOT);
                intent=new Intent(command.play?MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH:Intent.ACTION_SEARCH).setComponent(new ComponentName(pkg,pkg+".MainActivity")).putExtra(SearchManager.QUERY,command.query);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        }catch(RuntimeException e){Ui.toast(activity,"Aplicativo não encontrado ou indisponível: "+command.app.name());}
        return true;
    }
}
