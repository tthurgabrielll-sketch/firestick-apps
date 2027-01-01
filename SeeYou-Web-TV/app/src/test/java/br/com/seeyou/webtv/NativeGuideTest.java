package br.com.seeyou.webtv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class NativeGuideTest {
    private Activity activity;
    private Browser web;
    private NativeGuide guide;
    private FrameLayout root;
    private boolean available;
    static class Browser extends WebView {
        int calls, pairs, serial;
        String query="", last="";
        boolean stale,holdRead;
        ValueCallback<String> pending;
        Browser(Activity host){super(host);}
        @Override public String getUrl(){return "https://seeyou.tube/live";}
        String snapshot(){
            try{
                JSONArray rows=new JSONArray();
                for(int i=0;i<55;i++)rows.put(new JSONArray().put("Canal "+i).put("Programa "+i));
                return new JSONObject().put("state","ready").put("serial",++serial)
                    .put("groups",new JSONArray().put("Notícias").put("Cinema")).put("active",0)
                    .put("items",rows).put("term",query).toString();
            }catch(Exception ex){throw new AssertionError(ex);}
        }
        @Override public void evaluateJavascript(String js,ValueCallback<String> reply){
            calls++;last=js;
            if(reply==null)return;
            if(js.contains("'read'")){
                if(holdRead){pending=reply;return;}
                reply.onReceiveValue(snapshot());
            }else if(js.contains("\"prepare\"")){
                reply.onReceiveValue(stale?"{\"state\":\"stale\"}":"{\"state\":\"prepared\"}");
            }else reply.onReceiveValue("{\"state\":\"changed\"}");
        }
        @Override public boolean dispatchKeyEvent(KeyEvent event){
            if(event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_DOWN)pairs++;
            return true;
        }
    }
    private static void waitMs(int ms){shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
    @Before public void setUp(){
        activity=Robolectric.buildActivity(Activity.class).setup().get();
        web=new Browser(activity);
        root=new FrameLayout(activity);
        activity.setContentView(root);
        root.addView(web);
        available=true;
        guide=new NativeGuide(activity,web,root,()->available);
        guide.route(web.getUrl());
        waitMs(200);
        assertTrue(guide.shown());
    }
    private void tap(int key){
        assertTrue(guide.key(new KeyEvent(KeyEvent.ACTION_DOWN,key)));
        assertTrue(guide.key(new KeyEvent(KeyEvent.ACTION_UP,key)));
    }
    private static EditText findField(View view){
        if(view instanceof EditText)return (EditText)view;
        if(view instanceof ViewGroup){
            ViewGroup g=(ViewGroup)view;
            for(int i=0;i<g.getChildCount();i++){
                EditText e=findField(g.getChildAt(i));
                if(e!=null)return e;
            }
        }
        return null;
    }
    @Test public void scrollStaysNativeAndOkActivatesOnce(){
        int initial=web.calls;
        for(int i=0;i<35;i++)tap(KeyEvent.KEYCODE_DPAD_DOWN);
        tap(KeyEvent.KEYCODE_DPAD_LEFT);
        tap(KeyEvent.KEYCODE_DPAD_RIGHT);
        GuideView v=(GuideView)root.getChildAt(1);
        v.layout(0,0,1280,720);
        v.draw(new Canvas(Bitmap.createBitmap(1280,720,Bitmap.Config.ARGB_8888)));
        assertEquals("no WebView call while moving",initial,web.calls);
        tap(KeyEvent.KEYCODE_DPAD_CENTER);
        assertTrue(web.last,web.last.contains(",35,"));
        assertEquals(1,web.pairs);
        assertFalse(guide.shown());
        assertTrue(guide.afterPlayer());
        waitMs(50);
        assertTrue(guide.shown());
        tap(KeyEvent.KEYCODE_DPAD_CENTER);
        assertTrue(web.last,web.last.contains(",35,"));
    }
    @Test public void searchOpensNativeEditorAndMapsToChannel(){
        tap(KeyEvent.KEYCODE_DPAD_LEFT);
        tap(KeyEvent.KEYCODE_DPAD_LEFT);
        tap(KeyEvent.KEYCODE_DPAD_CENTER);
        waitMs(50);
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(dialog);
        EditText field=findField(dialog.getWindow().getDecorView());
        assertNotNull(field);
        field.setText("canal 32");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        waitMs(400);
        tap(KeyEvent.KEYCODE_DPAD_CENTER);
        assertTrue(web.last,web.last.contains(",32,"));
        assertEquals(1,web.pairs);
    }
    @Test public void staleSelectionNeverOpensAndOldReadCannotReshow(){
        web.stale=true;
        web.holdRead=true;
        tap(KeyEvent.KEYCODE_DPAD_CENTER);
        waitMs(100);
        assertEquals(0,web.pairs);
        assertNotNull(web.pending);
        assertTrue(guide.back());
        web.pending.onReceiveValue(web.snapshot());
        assertFalse(guide.shown());
        guide.reset();
        guide.route("https://seeyou.tube/");
        waitMs(500);
        assertFalse(guide.shown());
    }
}
