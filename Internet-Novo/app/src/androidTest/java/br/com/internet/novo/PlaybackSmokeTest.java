package br.com.internet.novo;

import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PlaybackSmokeTest {
    final Instrumentation instrument=InstrumentationRegistry.getInstrumentation();
    static Object field(MainActivity a,String name){
        try{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);}
        catch(Exception e){throw new AssertionError(e);}
    }
    static MainActivity activity(ActivityScenario<MainActivity> scenario){
        AtomicReference<MainActivity> a=new AtomicReference<>();scenario.onActivity(a::set);return a.get();
    }
    JSONObject state(ActivityScenario<MainActivity> scenario)throws Exception{
        CompletableFuture<String> result=new CompletableFuture<>();
        scenario.onActivity(a->{WebView w=(WebView)field(a,"web");w.evaluateJavascript("window.__internetPlaybackTest?window.__internetPlaybackTest():null",result::complete);});
        String v=result.get(5,TimeUnit.SECONDS);return v==null||v.equals("null")?new JSONObject():new JSONObject(v);
    }
    JSONObject await(ActivityScenario<MainActivity> s,double time,int ready)throws Exception{
        long end=SystemClock.elapsedRealtime()+18000;JSONObject last=new JSONObject();
        while(SystemClock.elapsedRealtime()<end){
            last=state(s);
            if(last.optInt("error",0)!=0)throw new AssertionError("Video error: "+last);
            if(last.optInt("ready",0)>=ready&&last.optDouble("time",0)>=time)return last;
            SystemClock.sleep(250);
        }
        throw new AssertionError("Playback did not advance: "+last);
    }
    void key(int code){instrument.sendKeyDownUpSync(code);}
    @Test public void actualWebViewVideoAdvancesWithRemoteAndFullscreen()throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(MainActivity::openPlaybackTest);
            await(scenario,0,1);
            key(KeyEvent.KEYCODE_DPAD_CENTER);
            JSONObject first=await(scenario,0.5,2);
            SystemClock.sleep(900);JSONObject progressed=state(scenario);
            assertTrue("Single OK must start and advance",progressed.optDouble("time",0)>first.optDouble("time",0)+0.35);
            System.out.println("ANDROID_PLAYBACK single OK: "+first+" -> "+progressed);
            scenario.onActivity(MainActivity::openPlaybackTest);
            await(scenario,0,1);SystemClock.sleep(350);
            key(KeyEvent.KEYCODE_DPAD_CENTER);SystemClock.sleep(140);key(KeyEvent.KEYCODE_DPAD_CENTER);
            JSONObject doubleStart=await(scenario,0.5,2);
            SystemClock.sleep(900);JSONObject doubleNext=state(scenario);
            assertTrue("Double OK must start/continue, not pause",!doubleNext.optBoolean("paused",true)&&doubleNext.optDouble("time",0)>doubleStart.optDouble("time",0)+0.35);
            AtomicReference<Boolean> nativeFull=new AtomicReference<>(false),full=new AtomicReference<>(false);
            scenario.onActivity(a->{boolean actual=field(a,"videoFrame")!=null;nativeFull.set(actual);full.set(actual||((View)field(a,"toolbar")).getVisibility()!=View.VISIBLE);if(actual)assertNotNull(field(a,"fullscreenCursor"));});
            assertTrue("Double OK should enter native fullscreen or page fullscreen fallback",full.get());
            AtomicReference<Float> x=new AtomicReference<>();
            scenario.onActivity(a->x.set((Float)field(a,nativeFull.get()?"fullscreenX":"pointerX")));
            key(KeyEvent.KEYCODE_DPAD_RIGHT);SystemClock.sleep(180);
            scenario.onActivity(a->assertTrue("Cursor moves in fullscreen",(Float)field(a,nativeFull.get()?"fullscreenX":"pointerX")>x.get()));
            key(KeyEvent.KEYCODE_BACK);SystemClock.sleep(300);
            scenario.onActivity(a->assertNull("Back closes custom fullscreen",field(a,"videoFrame")));
            System.out.println("ANDROID_PLAYBACK double OK + cursor + back: "+doubleStart+" -> "+doubleNext+" native="+nativeFull.get());
        }
    }
}
