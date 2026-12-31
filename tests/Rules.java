package br.tv.internet.sala;

import java.io.*;
import java.util.*;

public class Rules {
  public static void main(String[] args) throws Exception {
    Shield sh = new Shield();
    for (String path : args) {
      Set<String> set = new HashSet<>();
      try (BufferedReader r = new BufferedReader(new FileReader(path))) {
        Shield.parse(r, set);
      }
      System.out.println(path + " " + set.size());
      assert set.size() > 100;
      sh.rules = new HashSet<>(sh.rules);
      sh.rules.addAll(set);
    }
    assert sh.deny("a.doubleclick.net", "/");
    assert sh.deny("betano.com", "/");
    assert sh.deny("foo.bet.br", "/");
    assert sh.deny("www.youtube.com", "/api/stats/ads");
    assert !sh.deny("notdoubleclick.net", "/");
    assert Shield.same("www.google.com", "google.com");
    assert !Shield.same("google.com.fake.org", "google.com");
    for (String s : java.nio.file.Files.readAllLines(java.nio.file.Paths.get("assets/sites")))
      assert !sh.deny(s, "/") : s;
    for (String s :
        new String[] {
          "rr1.googlevideo.com", "i.ytimg.com", "accounts.google.com", "video.example.org"
        })
      for (String p : new String[] {"/videoplayback", "/test.m3u8", "/stream.mpd"})
        assert !sh.deny(s, p) : s;
    for (int i = 0; i < 100000; i++) assert sh.deny("test.doubleclick.net", "/");
  }
}
