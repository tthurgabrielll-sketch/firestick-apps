/* Only invoked by the native MediaSession: no page-to-Java interface.
 * Top document and accessible same-origin frames. */
(function (command, value) {
  var media = [];
  function collect(doc, depth) {
    if (!doc || depth > 4) return;
    var nodes = doc.querySelectorAll('video,audio');
    for (var i = 0; i < nodes.length; i++) {
      var m = nodes[i];
      if (m.readyState > 0 || m.currentSrc) media.push(m);
    }
    var frames = doc.querySelectorAll('iframe');
    for (var j = 0; j < frames.length; j++) {
      try { collect(frames[j].contentDocument, depth + 1); } catch (_) {}
    }
  }
  collect(document, 0);
  var last = window.__firetvNativeMedia;
  var selected = null, score = -Infinity;
  for (var k = 0; k < media.length; k++) {
    var item = media[k], rect = item.getBoundingClientRect();
    var size = Math.min(rect.width * rect.height, 1000000);
    var rank = (!item.paused && !item.ended ? 10000000 : 0) +
      (item === last ? 2000000 : 0) + size;
    if (rank > score) { selected = item; score = rank; }
  }
  if (!selected) { window.__firetvNativeMedia = null; return null; }
  window.__firetvNativeMedia = selected;
  var m = selected;
  if (command === 'play') {
    try { var p = m.play(); if (p && p.catch) p.catch(function () {}); } catch (_) {}
  } else if (command === 'pause') {
    m.pause();
  } else if (command === 'seek' || command === 'forward' || command === 'rewind') {
    if (m.seekable && m.seekable.length) {
      var end = m.seekable.end(m.seekable.length - 1);
      var start = m.seekable.start(0);
      var seconds = command === 'seek' ? value / 1000 :
        m.currentTime + (command === 'forward' ? 10 : -10);
      if (isFinite(seconds)) {
        seconds = Math.max(start, Math.min(end, seconds));
        for (var i = 0; i < m.seekable.length; i++) {
          var lo = m.seekable.start(i), hi = m.seekable.end(i);
          if (seconds <= hi) { try { m.currentTime = Math.max(lo, seconds); } catch (_) {} break; }
        }
      }
    }
  }
  return {
    playing: !m.paused && !m.ended,
    buffering: !m.paused && !m.ended && m.readyState < 3,
    position: isFinite(m.currentTime) ? Math.round(m.currentTime * 1000) : -1,
    duration: isFinite(m.duration) ? Math.round(m.duration * 1000) : -1,
    rate: isFinite(m.playbackRate) ? m.playbackRate : 1,
    seekable: !!(m.seekable && m.seekable.length),
    title: (m.ownerDocument.title || document.title || 'Internet').slice(0, 200)
  };
})
