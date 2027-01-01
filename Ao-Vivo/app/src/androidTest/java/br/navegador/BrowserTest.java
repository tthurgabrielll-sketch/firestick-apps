package br.navegador;

import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class BrowserTest {
    private ActivityScenario<MainActivity> screen;
    private MainActivity a;
    private void ui(Runnable task){InstrumentationRegistry.getInstrumentation().runOnMainSync(task);}
    private String js(String script)throws Exception{
        ArrayBlockingQueue<String> q=new ArrayBlockingQueue<>(1);
        ui(()->a.web.evaluateJavascript(script,value->q.offer(String.valueOf(value))));
        return q.poll(5,TimeUnit.SECONDS);
    }
    private void waitJs(String condition)throws Exception{
        for(int n=0;n<80;n++){
            if("true".equals(js("!!("+condition+")")))return;
            SystemClock.sleep(150);
        }
        fail("Condição ausente: "+condition);
    }
    private void key(int k){
        ui(()->{a.dispatchKeyEvent(new KeyEvent(0,k));a.dispatchKeyEvent(new KeyEvent(1,k));});
    }
    @Before public void start()throws Exception{
        screen=ActivityScenario.launch(MainActivity.class);
        screen.onActivity(activity->a=activity);
        waitJs("typeof mv==='function' && document.querySelectorAll('#g a').length>=1");
        for(int n=0;n<80;n++){
            AtomicBoolean r=new AtomicBoolean();
            ui(()->r.set(a.controls.ready));if(r.get())return;SystemClock.sleep(100);
        }
        fail("Listas não iniciaram");
    }
    @After public void finish(){if(screen!=null)screen.close();}
    @Test public void homeAndDirection()throws Exception{
        ui(()->{assertTrue(a.home());assertEquals(7,a.controls.links.items.size());});
        key(KeyEvent.KEYCODE_DPAD_DOWN);key(KeyEvent.KEYCODE_DPAD_RIGHT);
        waitJs("document.activeElement.textContent.indexOf('Multicanais HD')!==-1");
        key(KeyEvent.KEYCODE_DPAD_DOWN);waitJs("document.activeElement.id==='add'");
        key(KeyEvent.KEYCODE_DPAD_UP);waitJs("document.activeElement!==add");
    }
    @Test public void shortcutsAndRecreation()throws Exception{
        ui(()->{
            Shortcuts s=a.controls.links;
            s.items.add(new Shortcuts.Item("Teste","https://example.org",0));s.save(8);
        });
        waitJs("grid.children.length===9 && grid.lastChild.textContent.includes('Teste')");
        ui(()->{
            Shortcuts s=a.controls.links;
            s.items.get(7).name="Nome editado";Collections.swap(s.items,0,7);s.save(1);
        });
        screen.recreate();screen.onActivity(activity->a=activity);
        waitJs("typeof grid!=='undefined' && grid.children[1].textContent.includes('Nome editado')");
        ui(()->{
            Shortcuts s=a.controls.links;Collections.swap(s.items,0,7);s.items.remove(7);s.save(1);
            assertEquals("Google",new Shortcuts(a,a.controls.prefs).items.get(0).name);
        });
        waitJs("grid.children.length===8");
    }
    @Test public void rulesAndRemote(){
        ui(()->{
            assertTrue(a.controls.valid("https://www.youtube.com/watch?v=normal"));
            assertTrue(a.controls.valid("https://example.org/video.m3u8?next=/pagead/a"));
            assertFalse(a.controls.valid("javascript:alert(1)"));
            assertFalse(a.controls.valid("https://usuario@dominio.test/"));
            assertFalse(a.controls.valid("intent://arquivo"));
            assertFalse(a.controls.valid("https://sub.doubleclick.net/"));
            assertFalse(a.controls.saveable("https://example.org/?token=simulado"));
            assertFalse(a.controls.saveable("https://accounts.google.com/login"));
            assertFalse(a.web.getSettings().getAllowFileAccess());
            assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW,a.web.getSettings().getMixedContentMode());
            assertEquals(0,a.controls.current);
            assertFalse(a.web.getSettings().getJavaScriptCanOpenWindowsAutomatically());
            a.move(-1,-1,0);float x=a.x;a.move(1,0,10);assertTrue(a.x>x);
            for(int i=0;i<300;i++)a.move(1,1,i);
            assertTrue(a.x<a.root.getWidth()&&a.y<a.root.getHeight());
        });
    }
    @Test public void fullscreenAndBack()throws Exception{
        AtomicInteger count=new AtomicInteger();
        ui(()->{
            View full=new View(a);a.root.addView(full);a.full=full;a.fullCb=count::incrementAndGet;
            a.onBackPressed();assertNull(a.full);assertNull(a.fullCb);assertEquals(1,count.get());assertFalse(a.isFinishing());
            a.web.loadDataWithBaseURL("https://example.org/","<body id='pagina'>Página</body>","text/html","UTF-8",null);
        });
        waitJs("document.body && document.body.id==='pagina'");
        ui(()->{a.web.clearHistory();a.onBackPressed();});
        waitJs("typeof mv==='function'");ui(()->assertTrue(a.home()));
    }
    @Test public void protectionsInWebView()throws Exception{
        ui(()->a.web.loadDataWithBaseURL("https://example.org/","<body><div class='ad-banner'>ad</div><video controls></video><button>OK</button></body>","text/html","UTF-8",null));
        waitJs("document.querySelector('video')");
        ui(()->a.js(Lists.js));
        waitJs("getComputedStyle(document.querySelector('.ad-banner')).display==='none'");
        assertEquals("2",js("document.querySelectorAll('video,button').length"));
        ui(()->{a.onNewIntent(new Intent(Intent.ACTION_SEARCH).putExtra("query","pausar"));a.toHome();});
        waitJs("typeof ok==='function'");
    }
    @Test public void managerNamesAndPrefs(){
        ui(()->{
            assertFalse(FileDownloads.safeName("https://example.org/file.apk","attachment; filename=\"../site.apk\"","application/vnd.android.package-archive").contains("/"));
            a.controls.selectSize(false,null,2);
            assertEquals(165,new Controls(a).prefs.getInt("speed",0));
            a.controls.selectSize(false,null,1);
            a.controls.prefs.edit().putBoolean("history",true).apply();
            a.controls.remember("https://example.org/principal?busca=privada#item");
            assertEquals("https://example.org/principal",a.controls.prefs.getString("recent",""));
            a.controls.prefs.edit().remove("history").remove("recent").apply();
        });
    }
}
