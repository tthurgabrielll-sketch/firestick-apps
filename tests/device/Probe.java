package br.tv.internet.qa;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import java.io.*;
import java.util.concurrent.*;

public class Probe extends Instrumentation {
  Activity a;
  WebView web;
  ViewGroup root;
  boolean attached;
  float before, after;
  String result = "";

  void check(boolean ok, String name) {
    if (!ok) throw new AssertionError(name);
    result += " " + name;
    android.util.Log.i("InternetQA", result);
  }

  public void onCreate(Bundle args) {
    super.onCreate(args);
    start();
  }

  int selected;

  void key(int k, int expected) {
    sendKeyDownUpSync(k);
    waitForIdleSync();
    runOnMainSync(
        () -> {
          View focus = a.getCurrentFocus();
          selected = focus == null ? -1 : (int) focus.getTag();
        });
    check(selected == expected, "focus" + expected);
  }

  public void onStart() {
    Bundle out = new Bundle();
    try {
      Intent i =
          new Intent()
              .setClassName("br.tv.internet.sala", "br.tv.internet.sala.Home")
              .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      a = startActivitySync(i);
      waitForIdleSync();
      key(19, 9);
      key(20, 2);
      key(21, 1);
      key(21, 0);
      key(20, 3);
      key(22, 4);
      key(22, 5);
      key(20, 8);
      key(21, 7);
      key(21, 6);
      sendKeyDownUpSync(23);
      waitForIdleSync();
      runOnMainSync(
          () -> {
            root = (ViewGroup) ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
            for (int n = 0; n < root.getChildCount(); n++)
              if (root.getChildAt(n) instanceof WebView) web = (WebView) root.getChildAt(n);
          });
      check(web != null, "web");
      CountDownLatch loaded = new CountDownLatch(1);
      runOnMainSync(
          () -> {
            web.stopLoading();
            web.setWebViewClient(
                new WebViewClient() {
                  public void onPageFinished(WebView w, String url) {
                    if (url.contains("example.org")) loaded.countDown();
                  }
                });
            web.loadDataWithBaseURL(
                "https://example.org/",
                "<html><body>Teste</body></html>",
                "text/html",
                "UTF-8",
                null);
          });
      check(loaded.await(90, TimeUnit.SECONDS), "html");
      CountDownLatch saved = new CountDownLatch(1);
      runOnMainSync(
          () ->
              web.evaluateJavascript(
                  "document.cookie='qa=ok; Secure';localStorage.setItem('qa','ok');document.cookie",
                  s -> {
                    result += s;
                    saved.countDown();
                  }));
      check(saved.await(30, TimeUnit.SECONDS) && result.contains("qa=ok"), "cookie");
      CountDownLatch done = new CountDownLatch(1);
      runOnMainSync(
          () -> {
            web.clearCache(true);
            web.evaluateJavascript(
                "document.cookie.includes('qa=ok') && localStorage.getItem('qa')==='ok'",
                s -> {
                  result += s;
                  done.countDown();
                });
          });
      check(done.await(30, TimeUnit.SECONDS) && result.endsWith("true"), "cache");
      runOnMainSync(() -> before = root.getChildAt(root.getChildCount() - 1).getX());
      sendKeyDownUpSync(22);
      waitForIdleSync();
      runOnMainSync(() -> after = root.getChildAt(root.getChildCount() - 1).getX());
      check(after > before, "cursor");
      for (int iBack = 0; iBack < 3; iBack++) {
        runOnMainSync(() -> attached = web.getParent() != null);
        if (!attached) break;
        sendKeyDownUpSync(4);
        waitForIdleSync();
        SystemClock.sleep(600);
        result += " back";
      }
      runOnMainSync(() -> selected = (int) a.getCurrentFocus().getTag());
      check(selected == 6, "restored" + selected);
      waitForIdleSync();
      key(19, 3);
      out.putString("passed", result);
      finish(Activity.RESULT_OK, out);
    } catch (Throwable t) {
      out.putString("failed", result + " " + t);
      finish(Activity.RESULT_CANCELED, out);
    }
  }
}
