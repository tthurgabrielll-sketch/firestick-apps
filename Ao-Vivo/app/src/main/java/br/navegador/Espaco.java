package br.navegador;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import android.os.storage.StorageManager;
import android.system.Os;
import android.system.OsConstants;
import android.util.Log;
import android.view.KeyEvent;
import android.webkit.WebView;
import java.io.File;
import java.io.IOException;


public final class Espaco {
    private static final long MB = 1000000;
    static volatile String info="medindo…";
    private static final int META=110;
    
    private static long last = -600000;
    private static long held = -1;

    public static boolean menu(Activity a, KeyEvent e, WebView web) {
        if (e.getKeyCode() != 82) {
            return false;
        }
        if (e.getAction() != 0) {
            if (held < 0 || e.isCanceled()) {
                return true;
            }
            held = -1L;
            ((MainActivity) a).shortMenu();
            return true;
        }
        if (e.getRepeatCount() == 0) {
            held = e.getEventTime();
        }
        if (e.getRepeatCount() == 1 && held >= 0) {
            held = -2L;
            if (((MainActivity) a).privateMode) {
                ((MainActivity) a).controls.menu();
            } else {
                dialog(a, web);
            }
        }
        return true;
    }

    static void dialog(final Activity a, final WebView web) {
        MainActivity owner=(MainActivity)a;
        int current=owner.controls.prefs.getInt("meta",META);
        new AlertDialog.Builder(a).setTitle("Armazenamento")
            .setMessage(info+"\nMeta de "+current+" MB. Limpar o cache agora? Seus dados pessoais serão mantidos.")
            .setNegativeButton("Cancelar",null)
            .setNeutralButton("Ajustar meta",(d,i)->new AlertDialog.Builder(a).setTitle("Meta de armazenamento")
                .setItems(new String[]{"85 MB","110 MB","150 MB","200 MB"},(x,n)->{
                    owner.controls.prefs.edit().putInt("meta",new int[]{85,110,150,200}[n]).apply();
                    dialog(a,web);
                }).show()).setPositiveButton("Limpar",(d,i)->check(a,true,web)).show();
    }

    private static long bytes(File f) {
        if (!f.isDirectory()) {
            return f.length();
        }
        long n = 0;
        File[] files = f.listFiles();
        if (files != null) {
            for (File child : files) {
                if (!OsConstants.S_ISLNK(mode(child))) {
                    n += bytes(child);
                }
            }
        }
        return n;
    }

    private static int mode(File f) {
        try {
            return Os.lstat(f.getPath()).st_mode;
        } catch (Exception e) {
            return OsConstants.S_IFLNK;
        }
    }

    public static synchronized void check(final Activity a, final boolean manual, final WebView web) {
        long now = SystemClock.elapsedRealtime();
        if (manual || now - last >= 300000) {
            last = now;
            new Thread(new Runnable() {
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        Context c = a.getApplicationContext();
                        File dir = c.getCacheDir();
                        long cache = Espaco.bytes(dir);
                        long total = -1;
                        if (Build.VERSION.SDK_INT >= 26) {
                            try {
                                StorageStats st = ((StorageStatsManager) c.getSystemService(StorageStatsManager.class)).queryStatsForUid(StorageManager.UUID_DEFAULT, Process.myUid());
                                total = st.getAppBytes() + st.getDataBytes();
                                cache = Math.max(cache, st.getCacheBytes());
                            } catch (Exception e) {
                            }
                        }
                        long free = dir.getUsableSpace();
                        if(total<0)total=bytes(c.getDataDir())+new File(c.getApplicationInfo().sourceDir).length();
                        info=(total/MB)+" MB • cache "+(cache/MB)+" MB • livre "+(free/MB)+" MB";
                        long goal=c.getSharedPreferences("voz23",0).getInt("meta",META)*MB;
                        boolean low=free>0&&free<400*MB;
                        File tmp=new File(dir,"verificados");
                        File[] copies=tmp.listFiles();
                        if(copies!=null)for(File item:copies){
                            if(item.isFile()&&item.getName().matches("instalar-[0-9]+[.]apk")&&System.currentTimeMillis()-item.lastModified()>86400000L)item.delete();
                        }
                        if (manual || (low&&cache>5*MB) || (total>goal&&cache>20*MB)) {
                            a.runOnUiThread(new Runnable() {
                                @Override // java.lang.Runnable
                                public void run() {
                                    if (a.isDestroyed() || web == null || ((MainActivity)a).web!=web || (!manual && !((MainActivity)a).home())) {
                                        return;
                                    }
                                    web.clearCache(true);
                                    if(manual)((MainActivity)a).toast("Limpeza de cache solicitada");
                                }
                            });
                        }
                    } catch (Exception error) {
                        info="medição indisponível";
                    }
                }
            }, "EspacoTV").start();
        }
    }
}


