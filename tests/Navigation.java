package br.tv.internet.sala;

import java.util.*;

public class Navigation {
  public static void main(String[] args) {
    for (int start = 0; start < 10; start++) {
      Set<Integer> reached = new HashSet<>();
      reached.add(start);
      for (int i = 0; i < 10; i++)
        for (int tile : new HashSet<>(reached))
          for (int key = 19; key <= 22; key++) {
            int next = Controls.next(tile, key);
            assert next >= 0 && next <= 9;
            reached.add(next);
          }
      assert reached.size() == 10;
    }
    long limit = 70 * 1024 * 1024L;
    assert !Controls.cleanup(limit - 1, 999999);
    assert Controls.cleanup(limit, 900000);
    assert !Controls.cleanup(limit + 100, 899999);
    assert Controls.cleanup(limit + 1, 1000000);
    System.out.println("100 reachable pairs, 4 cache boundaries OK");
  }
}
