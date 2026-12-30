/* Compatibility for older WebView: standard RFC 4122 v4 UUID, backed only by Web Crypto. */
(function () {
  'use strict';
  if (window.isSecureContext === false || !window.crypto ||
      typeof window.crypto.getRandomValues !== 'function' ||
      typeof window.crypto.randomUUID === 'function') return;
  function randomUUID() {
    var bytes = new Uint8Array(16);
    window.crypto.getRandomValues(bytes);
    bytes[6] = (bytes[6] & 15) | 64;
    bytes[8] = (bytes[8] & 63) | 128;
    var out = '';
    for (var i = 0; i < bytes.length; i++) {
      if (i === 4 || i === 6 || i === 8 || i === 10) out += '-';
      out += ('0' + bytes[i].toString(16)).slice(-2);
    }
    return out;
  }
  try {
    Object.defineProperty(window.crypto, 'randomUUID', {
      value: randomUUID, configurable: true, writable: true
    });
  } catch (ignored) {}
})();
