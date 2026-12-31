package br.tv.internet.sala;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

final class Shield {
  static final String[] feeds = {
    "https://easylist.to/easylist/easylist.txt",
    "https://easylist.to/easylist/easyprivacy.txt",
    "https://filters.adtidy.org/android/filters/2.txt"
  };
  static final Pattern domain = Pattern.compile("([a-z0-9_-]+[.])+[a-z]{2,}");
  static final Pattern betting =
      Pattern.compile(
          "(^|[.])(bet365|betano|betfair|betway|sportingbet|blaze|betnacional|superbet|pixbet|bet|casino)[.]");
  volatile Set<String> rules = Collections.emptySet();

  boolean deny(String host, String path) {
    if (host == null) return true;
    String h = host.toLowerCase(Locale.ROOT);
    if (betting.matcher(h).find() || h.endsWith(".bet") || h.endsWith(".bet.br")) return true;
    if (path != null
        && (path.startsWith("/pagead/")
            || path.startsWith("/api/stats/ads")
            || path.startsWith("/ad_break/"))) return true;
    Set<String> snapshot = rules;
    while (h.contains(".")) {
      if (snapshot.contains(h)
          || h.equals("doubleclick.net")
          || h.equals("googlesyndication.com")
          || h.equals("googleadservices.com")
          || h.equals("google-analytics.com")
          || h.equals("popads.net")) return true;
      h = h.substring(h.indexOf('.') + 1);
    }
    return false;
  }

  static boolean same(String a, String b) {
    return a != null
        && b != null
        && a.replaceFirst("^www[.]", "").equalsIgnoreCase(b.replaceFirst("^www[.]", ""));
  }

  static void parse(BufferedReader in, Set<String> out) throws IOException {
    int bytes = 0;
    for (String s; (s = in.readLine()) != null; ) {
      bytes += s.length() + 1;
      if (bytes > 16000000) throw new IOException();
      if (s.startsWith("||") && s.endsWith("^") && s.length() < 160) {
        String h = s.substring(2, s.length() - 1);
        if (domain.matcher(h).matches() && out.size() < 45000) out.add(h);
      }
    }
  }

  void load(File dir) {
    Set<String> cached = new HashSet<>();
    for (int i = 0; i < feeds.length; i++) {
      try (BufferedReader reader =
          new BufferedReader(new FileReader(new File(dir, "domains" + i)))) {
        for (String s; (s = reader.readLine()) != null; ) cached.add(s);
      } catch (IOException ignored) {
      }
    }
    rules = cached;
  }

  void refresh(File dir) {
    boolean changed = false;
    for (int i = 0; i < feeds.length; i++) {
      File f = new File(dir, "domains" + i), tmp = new File(dir, "domains" + i + ".new");
      tmp.delete();
      if (System.currentTimeMillis() - f.lastModified() > 86400000L) {
        try {
          HttpURLConnection c = (HttpURLConnection) new URL(feeds[i]).openConnection();
          c.setConnectTimeout(7000);
          c.setReadTimeout(10000);
          Set<String> next = new HashSet<>();
          try (BufferedReader reader =
              new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
            parse(reader, next);
          } finally {
            c.disconnect();
          }
          if (next.size() > 100) {
            try (BufferedWriter w = new BufferedWriter(new FileWriter(tmp))) {
              for (String s : next) {
                w.write(s);
                w.newLine();
              }
            }
            changed = tmp.renameTo(f) || changed;
          }
        } catch (IOException ignored) {
        } finally {
          tmp.delete();
        }
      }
    }
    if (changed) load(dir);
  }
}
