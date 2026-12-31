package br.tv.internet.sala;

/** Remote navigation independent of screen size or Android's geometric focus search. */
final class Controls {
  static int next(int tile, int key) {
    if (tile == 9) return key == 20 ? 2 : 9;
    switch (key) {
      case 19:
        return tile < 3 ? 9 : tile - 3;
      case 20:
        return tile >= 6 ? tile : tile + 3;
      case 21:
        return tile % 3 == 0 ? tile : tile - 1;
      case 22:
        return tile % 3 == 2 ? tile : tile + 1;
      default:
        return tile;
    }
  }

  static boolean cleanup(long bytes, long elapsed) {
    return bytes >= 70L * 1024 * 1024 && (elapsed >= 900000L || elapsed < 0);
  }
}
