package br.tv.internet.sala;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class Home extends Activity {
  FrameLayout root;
  LinearLayout home;
  WebView web;
  View pointer, full;
  WebChromeClient.CustomViewCallback callback;
  ProgressBar progress;
  int width, height, chosen, openedFrom, attempt;
  float x, y;
  long lastMove, epoch;
  String[] sites;
  String script, current;
  boolean paused, asking, playing;
  Shield shield = new Shield();
  ExecutorService worker = Executors.newSingleThreadExecutor();
  Handler ui = new Handler(Looper.getMainLooper());

  String read(String name) {
    try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open(name)))) {
      StringBuilder b = new StringBuilder();
      for (String s; (s = r.readLine()) != null; ) b.append(s).append('\n');
      return b.toString().trim();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  protected void onCreate(Bundle state) {
    super.onCreate(state);
    sites = read("sites").split("\n");
    script = read("player.js");
    root = new FrameLayout(this);
    setContentView(root);
    root.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[] {0xff112a4b, 0xff070e1c, 0xff050913}));
    root.post(
        () -> {
          width = root.getWidth();
          height = root.getHeight();
          landing();
        });
    worker.execute(
        () -> {
          shield.load(getFilesDir());
          shield.refresh(getFilesDir());
        });
  }

  int unit(float size) {
    return Math.round(Math.min(width / 960f, height / 540f) * size);
  }

  GradientDrawable shape(int color, int border, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(unit(radius));
    d.setStroke(unit(2), border);
    return d;
  }

  void label(TextView t, String value, int size, int color) {
    t.setText(value);
    t.setTextColor(color);
    t.setTextSize(0, unit(size));
    t.setSingleLine();
  }

  void landing() {
    home = new LinearLayout(this);
    home.setOrientation(1);
    home.setPadding(width / 16, height / 17, width / 16, height / 16);
    root.addView(home);
    LinearLayout top = new LinearLayout(this);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextClock clock = new TextClock(this);
    label(clock, "", 47, Color.WHITE);
    clock.setFormat24Hour("HH:mm");
    clock.setFormat12Hour("HH:mm");
    top.addView(clock, new LinearLayout.LayoutParams(0, -2, 1));
    TextView brand = new TextView(this);
    label(brand, "Internet   ", 23, 0xff9ecbff);
    top.addView(brand);
    View search =
        new View(this) {
          protected void onDraw(Canvas c) {
            Paint p = new Paint(1);
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(unit(3));
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawCircle(unit(21), unit(21), unit(9), p);
            c.drawLine(unit(28), unit(28), unit(35), unit(35), p);
          }
        };
    search.setContentDescription("Pesquisar no Google");
    focus(search, 9);
    top.addView(search, unit(48), unit(48));
    home.addView(top, -1, unit(79));
    TextView title = new TextView(this);
    label(title, "ACESSO RÁPIDO", 13, 0xff8dbdfc);
    title.setLetterSpacing(.14f);
    title.setGravity(16);
    home.addView(title, -1, unit(44));
    String[] names = {
      "Google",
      "YouTube",
      "FuteMAX",
      "Multicanais",
      "Multicanais HD",
      "Multicanais HD",
      "Pobreflix TV",
      "Pobreflix",
      "Filme Favoritos"
    };
    for (int row = 0; row < 3; row++) {
      LinearLayout line = new LinearLayout(this);
      home.addView(line, new LinearLayout.LayoutParams(-1, 0, 1));
      for (int col = 0; col < 3; col++) {
        int i = row * 3 + col;
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(1);
        tile.setGravity(16);
        tile.setPadding(unit(19), 0, 0, 0);
        TextView name = new TextView(this), host = new TextView(this);
        label(name, names[i], 22, Color.WHITE);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        label(host, sites[i], 14, 0xffb7cce6);
        host.setPadding(0, unit(5), 0, 0);
        tile.addView(name);
        tile.addView(host);
        focus(tile, i);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
        int m = unit(6);
        lp.setMargins(m, m, m, m);
        line.addView(tile, lp);
      }
    }
    home.findViewWithTag(chosen).requestFocus();
  }

  void focus(View v, int i) {
    v.setTag(i);
    v.setFocusable(true);
    v.setFocusableInTouchMode(true);
    v.setBackground(shape(0xff142236, 0xff223650, 14));
    v.setOnFocusChangeListener(
        (a, f) -> {
          a.setBackground(
              f ? shape(0xff1254a7, 0xff8ccaff, 14) : shape(0xff142236, 0xff223650, 14));
          if (f) chosen = i;
        });
    v.setOnClickListener(
        a -> {
          openedFrom = i;
          open(sites[i % 9]);
        });
  }

  void open(String host) {
    if (web != null || isFinishing()) return;
    current = host;
    home.setVisibility(8);
    attempt = 0;
    asking = false;
    playing = false;
    WebView w;
    try {
      w = new WebView(this);
    } catch (RuntimeException unavailable) {
      home.setVisibility(0);
      home.findViewWithTag(openedFrom).requestFocus();
      toast("WebView indisponível. Atualize o Fire OS.");
      return;
    }
    web = w;
    root.addView(w);
    w.setBackgroundColor(Color.BLACK);
    w.setKeepScreenOn(false);
    w.requestFocus();
    WebSettings s = w.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    s.setSupportMultipleWindows(true);
    s.setJavaScriptCanOpenWindowsAutomatically(false);
    s.setMediaPlaybackRequiresUserGesture(true);
    s.setUseWideViewPort(true);
    s.setLoadWithOverviewMode(true);
    if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);
    CookieManager.getInstance().setAcceptCookie(true);
    CookieManager.getInstance().setAcceptThirdPartyCookies(w, false);
    w.setDownloadListener((a, b, c, d, e) -> toast("Download bloqueado"));
    progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    root.addView(progress, -1, unit(4));
    w.setWebChromeClient(
        new WebChromeClient() {
          public void onProgressChanged(WebView view, int n) {
            if (view == web) {
              progress.setProgress(n);
              progress.setVisibility(n == 100 ? 8 : 0);
            }
          }

          public void onShowCustomView(View v, CustomViewCallback cb) {
            if (web != w || full != null) {
              cb.onCustomViewHidden();
              return;
            }
            full = v;
            callback = cb;
            root.addView(v, -1, -1);
            pointer.bringToFront();
          }

          public void onHideCustomView() {
            if (web == w) exitVideo();
          }
        });
    w.setWebViewClient(
        new WebViewClient() {
          public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            if ("http".equals(u.getScheme())
                || ("https".equals(u.getScheme()) && shield.deny(u.getHost(), u.getPath())))
              return new WebResourceResponse(
                  "text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
            return null;
          }

          public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return guard(view, Uri.parse(url), true);
          }

          public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) {
            return guard(view, r.getUrl(), r.isForMainFrame());
          }

          public void onPageStarted(WebView view, String url, Bitmap icon) {
            if (view != web) return;
            current = Uri.parse(url).getHost();
            epoch++;
            playing = false;
            showCursor();
          }

          public void onPageFinished(WebView view, String url) {
            if (view != web) return;
            String h = Uri.parse(url).getHost();
            view.getSettings()
                .setTextZoom(
                    h != null && (h.equals("youtube.com") || h.endsWith(".youtube.com"))
                        ? 120
                        : 100);
            view.evaluateJavascript(script, null);
            worker.execute(() -> CookieManager.getInstance().flush());
          }

          public void onReceivedError(WebView view, WebResourceRequest r, WebResourceError e) {
            if (view != web || !r.isForMainFrame()) return;
            int code = e.getErrorCode();
            if ((code == ERROR_CONNECT || code == ERROR_TIMEOUT || code == ERROR_HOST_LOOKUP)
                && attempt < 2
                && "GET".equals(r.getMethod())) {
              long id = epoch;
              ui.postDelayed(
                  () -> {
                    if (web == view && epoch == id && !paused) view.loadUrl(r.getUrl().toString());
                  },
                  1500L << attempt++);
            } else toast("Falha ao abrir a página");
          }

          public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (web == view) {
              closePage(true);
              toast("Página encerrada pelo sistema");
            }
            return true;
          }
        });
    pointer = new View(this);
    pointer.setBackground(shape(0xeeffffff, 0xff1783fa, 20));
    root.addView(pointer, unit(16), unit(16));
    x = width / 2;
    y = height / 2;
    showCursor();
    ui.post(check);
    w.loadUrl("https://" + host + "/");
  }

  boolean guard(WebView view, Uri u, boolean main) {
    if (view != web
        || !"https".equals(u.getScheme())
        || u.getUserInfo() != null
        || shield.deny(u.getHost(), u.getPath())) return true;
    if (!main || Shield.same(current, u.getHost())) return false;
    if (!asking && !isFinishing()) {
      asking = true;
      AlertDialog d =
          new AlertDialog.Builder(this)
              .setTitle("Abrir outro domínio?")
              .setMessage(u.getHost() + "\nNão escaneie códigos QR de origem desconhecida.")
              .setNegativeButton("Cancelar", null)
              .setPositiveButton(
                  "Abrir",
                  (a, b) -> {
                    if (web == view) view.loadUrl(u.toString());
                  })
              .create();
      d.setOnDismissListener(a -> asking = false);
      d.show();
      d.getButton(-2).requestFocus();
    }
    return true;
  }

  void toast(String msg) {
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
  }

  void exitVideo() {
    if (full == null) return;
    root.removeView(full);
    full = null;
    WebChromeClient.CustomViewCallback oldCallback = callback;
    callback = null;
    oldCallback.onCustomViewHidden();
    web.requestFocus();
    showCursor();
  }

  void showCursor() {
    lastMove = SystemClock.uptimeMillis();
    pointer.setVisibility(0);
    pointer.setX(x - unit(8));
    pointer.setY(y - unit(8));
  }

  Runnable check =
      new Runnable() {
        public void run() {
          WebView w = web;
          if (w == null || paused) return;
          w.evaluateJavascript(
              "!!(typeof window.__tvPlaying==='function'&&window.__tvPlaying())",
              v -> {
                if (w != web) return;
                playing = "true".equals(v);
                w.setKeepScreenOn(playing);
                pointer.setVisibility(
                    playing && SystemClock.uptimeMillis() - lastMove > 1800 ? 8 : 0);
              });
          ui.postDelayed(this, 900);
        }
      };
  int direction;
  long start;
  Runnable motion =
      new Runnable() {
        public void run() {
          if (web == null || direction == 0) return;
          int step = unit(Math.min(15, 4 + (SystemClock.uptimeMillis() - start) / 60f));
          int dx = direction == 21 ? -step : direction == 22 ? step : 0;
          int dy = direction == 19 ? -step : direction == 20 ? step : 0;
          x = Math.max(2, Math.min(width - 2, x + dx));
          y = Math.max(2, Math.min(height - 2, y + dy));
          if (full == null && ((dy < 0 && y <= 2) || (dy > 0 && y >= height - 2)))
            web.scrollBy(0, dy * 2);
          showCursor();
          root.postOnAnimation(this);
        }
      };

  void stopMotion() {
    direction = 0;
    root.removeCallbacks(motion);
  }

  public boolean dispatchKeyEvent(KeyEvent e) {
    int k = e.getKeyCode();
    boolean down = e.getAction() == 0;
    if (web == null) {
      if (home != null && k >= 19 && k <= 22) {
        if (down) home.findViewWithTag(Controls.next(chosen, k)).requestFocus();
        return true;
      }
      return super.dispatchKeyEvent(e);
    }
    if (k >= 19 && k <= 22) {
      if (down && direction != k) {
        stopMotion();
        direction = k;
        start = SystemClock.uptimeMillis();
        motion.run();
      }
      if (!down && direction == k) stopMotion();
      return true;
    }
    if (k == 23 || k == 66) {
      if (down && e.getRepeatCount() == 0) {
        long t = SystemClock.uptimeMillis();
        showCursor();
        View dest = full == null ? web : full;
        for (int action = 0; action <= 1; action++) {
          MotionEvent m = MotionEvent.obtain(t, t, action, x, y, 0);
          m.setSource(InputDevice.SOURCE_TOUCHSCREEN);
          dest.dispatchTouchEvent(m);
          m.recycle();
        }
      }
      return true;
    }
    return super.dispatchKeyEvent(e);
  }

  public void onWindowFocusChanged(boolean f) {
    super.onWindowFocusChanged(f);
    if (!f && root != null) stopMotion();
  }

  public void onBackPressed() {
    if (web == null) {
      finish();
      return;
    }
    if (full != null) {
      exitVideo();
      return;
    }
    if (web.canGoBack()) web.goBack();
    else closePage(false);
  }

  void closePage(boolean crashed) {
    stopMotion();
    ui.removeCallbacks(check);
    if (!crashed) exitVideo();
    else if (full != null) {
      root.removeView(full);
      full = null;
    }
    WebView old = web;
    web = null;
    root.removeView(old);
    root.removeView(pointer);
    root.removeView(progress);
    old.destroy();
    home.setVisibility(0);
    home.findViewWithTag(openedFrom).requestFocus();
    if (!crashed) {
      measure();
      attempt = 0;
    }
  }

  long size(File f) {
    if (!f.isDirectory()) return f.length();
    long n = 0;
    File[] list = f.listFiles();
    if (list != null) for (File a : list) n += size(a);
    return n;
  }

  void purge(File folder) {
    File[] list = folder.listFiles();
    if (list != null)
      for (File a : list) {
        if (a.isDirectory()) purge(a);
        a.delete();
      }
  }

  void measure() {
    worker.execute(
        () -> {
          File c = getCacheDir(), temp = getCodeCacheDir();
          long bytes = size(c) + size(temp),
              data = Math.max(0, size(new File(getApplicationInfo().dataDir)) - bytes);
          android.util.Log.i(
              "Internet",
              "apk="
                  + new File(getApplicationInfo().sourceDir).length()
                  + " data="
                  + data
                  + " cache="
                  + bytes);
          SharedPreferences prefs = getSharedPreferences("maintenance", 0);
          if (Controls.cleanup(bytes, System.currentTimeMillis() - prefs.getLong("last", 0))) {
            ui.post(
                () -> {
                  if (web != null || paused || isDestroyed() || isFinishing()) return;
                  WebView cleaner = new WebView(this);
                  cleaner.clearCache(true);
                  cleaner.destroy();
                  prefs.edit().putLong("last", System.currentTimeMillis()).apply();
                  worker.execute(() -> purge(new File(c, "temporary")));
                });
          }
        });
  }

  protected void onPause() {
    paused = true;
    stopMotion();
    ui.removeCallbacks(check);
    if (web != null) {
      web.onPause();
      worker.execute(() -> CookieManager.getInstance().flush());
    }
    super.onPause();
  }

  protected void onResume() {
    super.onResume();
    paused = false;
    if (web != null) {
      web.onResume();
      ui.post(check);
    }
  }

  protected void onDestroy() {
    ui.removeCallbacksAndMessages(null);
    if (web != null) {
      root.removeView(web);
      web.destroy();
      web = null;
    }
    worker.shutdown();
    super.onDestroy();
  }
}
