package com.firetv.tv;

import android.app.Instrumentation;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class RemoteNavigationTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();

    private WebView findWeb(View view) {
        if (view instanceof WebView) return (WebView)view;
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                WebView w=findWeb(group.getChildAt(i));if(w!=null)return w;
            }
        }
        return null;
    }
    private String js(ActivityScenario<MainActivity> scenario,String script) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        scenario.onActivity(a -> {
            WebView w=findWeb(a.getWindow().getDecorView());
            assertNotNull(w);
            w.evaluateJavascript(script,value->{result.set(value);latch.countDown();});
        });
        assertTrue("No WebView JavaScript response",latch.await(5,TimeUnit.SECONDS));
        return result.get();
    }
    private void waitFor(ActivityScenario<MainActivity> scenario,String script,int seconds) throws Exception {
        long deadline=SystemClock.elapsedRealtime()+seconds*1000L;
        String value="";
        do {
            value=js(scenario,script);
            if("true".equals(value))return;
            SystemClock.sleep(150);
        }while(SystemClock.elapsedRealtime()<deadline);
        String state=js(scenario,"JSON.stringify({origin:location.origin,path:location.pathname,title:document.title,ready:document.readyState,remote:!!window.__tvRemote,menu:!!document.querySelector('[data-firetv-menu]'),links:document.querySelectorAll('a,button,[role=button]').length,navs:document.querySelectorAll('nav,[role=navigation]').length,bodyLength:(document.body&&document.body.innerText||'').length,screenText:(document.body&&document.body.innerText||'').slice(0,400),width:innerWidth,height:innerHeight,controls:Array.from(document.querySelectorAll('a,button,[role=button]')).slice(0,20).map(e=>({label:(e.getAttribute('aria-label')||e.getAttribute('title')||e.innerText||'').slice(0,40),tag:e.tagName,parent:(e.parentElement&&e.parentElement.tagName)||'',x:Math.round(e.getBoundingClientRect().x),y:Math.round(e.getBoundingClientRect().y),w:Math.round(e.getBoundingClientRect().width),h:Math.round(e.getBoundingClientRect().height)}))})");
        fail("Timed out: "+script+" last result="+value+" WebView state="+state);
    }
    private void key(int key) {
        instrumentation.sendKeyDownUpSync(key);
        instrumentation.waitForIdleSync();
    }
    private void keyFocus(ActivityScenario<MainActivity> a,int key,String id) throws Exception {
        key(key);waitFor(a,"document.activeElement.id === '"+id+"'",5);
    }
    @Test public void crossesCatalogAndMenuAndRestoresOnBack() throws Exception {
        Context context=instrumentation.getTargetContext();
        UiModeManager mode=(UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
        assertTrue("An Android TV emulator or Fire TV is required",
            mode.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION||
            context.getPackageManager().hasSystemFeature("android.software.leanback"));
        try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){
            String html;
            try(InputStream in=instrumentation.getContext().getAssets().open("remote-fixture.html")){
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                byte[] b=new byte[4096];int n;
                while((n=in.read(b))!=-1)out.write(b,0,n);
                html=new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
            final String fixture=html;
            a.onActivity(activity->{WebView w=findWeb(activity.getWindow().getDecorView());
                assertNotNull(w);w.stopLoading();
                w.loadDataWithBaseURL("https://seeyou.tube/remote-fixture",fixture,"text/html","UTF-8",null);
            });
            waitFor(a,"document.readyState==='complete'&&location.pathname==='/remote-fixture'",20);
            // Inject the exact APK asset into the artificial fixture if the WebView
            // does not dispatch the usual commit callback for loadDataWithBaseURL.
            // The live test separately validates production automatic injection.
            if(!"true".equals(js(a,"!!window.__tvRemote"))){
                try(InputStream in=instrumentation.getTargetContext().getAssets().open("navigation.js")){
                    java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                    byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
                    js(a,new String(out.toByteArray(),StandardCharsets.UTF_8));
                }
            }
            waitFor(a,"!!window.__tvRemote && !!document.querySelector('[data-firetv-menu]')",25);
            waitFor(a,"document.getElementById('bottomNav').getBoundingClientRect().top < 12",5);
            js(a,"document.getElementById('r0').focus()");
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r1");
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r2");
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r3");
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r4");
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r5");
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r6");
            waitFor(a,"document.getElementById('right').scrollTop>0",5);
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r6");
            key(KeyEvent.KEYCODE_MENU);
            waitFor(a,"document.activeElement.id.startsWith('b')",5);
            key(KeyEvent.KEYCODE_DPAD_RIGHT);
            waitFor(a,"document.activeElement.id.startsWith('b')",5);
            keyFocus(a,KeyEvent.KEYCODE_DPAD_DOWN,"r6");
            key(KeyEvent.KEYCODE_DPAD_LEFT);
            waitFor(a,"document.activeElement.id.startsWith('c')||document.activeElement.id==='search'",5);
            key(KeyEvent.KEYCODE_DPAD_RIGHT);
            waitFor(a,"document.activeElement.id.startsWith('r')",5);
            js(a,"document.getElementById('r6').scrollIntoView({block:'nearest'});document.getElementById('r6').focus()");
            String before=js(a,"document.getElementById('right').scrollTop");
            key(KeyEvent.KEYCODE_DPAD_CENTER);
            waitFor(a,"location.hash==='#details' && !document.getElementById('details').hidden",5);
            waitFor(a,"getComputedStyle(document.getElementById('back')).display==='none'",5);
            js(a,"document.getElementById('play').focus()");
            key(KeyEvent.KEYCODE_DPAD_CENTER);
            waitFor(a,"!!document.fullscreenElement||!!document.webkitFullscreenElement",8);
            waitFor(a,"getComputedStyle(document.getElementById('bottomNav')).visibility==='hidden'",5);
            key(KeyEvent.KEYCODE_BACK);
            waitFor(a,"!document.fullscreenElement&&!document.webkitFullscreenElement&&location.hash==='#details'",8);
            key(KeyEvent.KEYCODE_BACK);
            waitFor(a,"location.hash==='' && document.activeElement.id==='r6'",10);
            assertEquals("Restored pane scroll",before,js(a,"document.getElementById('right').scrollTop"));
            assertEquals("One original menu","1",js(a,"document.querySelectorAll('[data-firetv-menu]').length"));
            js(a,"document.getElementById('search').scrollIntoView({block:'nearest'})");
            assertEquals("Voice input still routed","true",js(a,"window.__tvRemote.search('Canal de teste')"));
            assertEquals("\"Canal de teste\"",js(a,"document.getElementById('search').value"));
        }
    }
    @Test public void liveSeeYouMenuAndCatalogRespondToRemote() throws Exception {
        try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){
            waitFor(a,"!!window.__tvRemote&&location.hostname.endsWith('seeyou.tube')&&(!!document.querySelector('[data-firetv-menu]')||Array.from(document.querySelectorAll('button')).some(e=>e.textContent.trim()==='Continuar com Acesso Free'))",60);
            if("true".equals(js(a,"Array.from(document.querySelectorAll('button')).some(e=>e.textContent.trim()==='Continuar com Acesso Free')"))){
                js(a,"Array.from(document.querySelectorAll('button')).find(e=>e.textContent.trim()==='Continuar com Acesso Free').focus()");
                key(KeyEvent.KEYCODE_DPAD_CENTER);
            }
            waitFor(a,"!!document.querySelector('[data-firetv-menu]')",90);
            if("true".equals(js(a,"Array.from(document.querySelectorAll('button')).some(e=>e.textContent.trim()==='Entendi'&&e.offsetWidth>0)"))){
                js(a,"Array.from(document.querySelectorAll('button')).find(e=>e.textContent.trim()==='Entendi'&&e.offsetWidth>0).focus()");
                key(KeyEvent.KEYCODE_DPAD_CENTER);
                SystemClock.sleep(500);
            }
            waitFor(a,"document.querySelector('[data-firetv-menu]').getBoundingClientRect().top < innerHeight*.2",5);
            key(KeyEvent.KEYCODE_MENU);
            waitFor(a,"document.querySelector('[data-firetv-menu]').contains(document.activeElement)",5);
            key(KeyEvent.KEYCODE_DPAD_RIGHT);
            waitFor(a,"document.querySelector('[data-firetv-menu]').contains(document.activeElement)",5);
            key(KeyEvent.KEYCODE_DPAD_DOWN);
            waitFor(a,"document.activeElement!==document.body && !document.querySelector('[data-firetv-menu]').contains(document.activeElement)",10);
            key(KeyEvent.KEYCODE_DPAD_DOWN);
            waitFor(a,"!document.querySelector('[data-firetv-menu]').contains(document.activeElement)",10);
            key(KeyEvent.KEYCODE_DPAD_RIGHT);
            waitFor(a,"!document.querySelector('[data-firetv-menu]').contains(document.activeElement)",10);
            key(KeyEvent.KEYCODE_BACK);
            a.onActivity(activity->assertFalse("Back does not finish activity",activity.isFinishing()));
        }
    }
}
