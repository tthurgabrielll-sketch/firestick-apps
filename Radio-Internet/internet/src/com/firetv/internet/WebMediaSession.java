package com.firetv.internet;

import android.app.Activity;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Fire OS transports -> HTMLMediaElement methods; never synthesizes a click. */
final class WebMediaSession {
    private final MediaSession session;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String script;
    private WebView web;
    private boolean visible, active, released, inFlight;
    private int generation, latest;
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!visible || web == null || released) return;
            if (!inFlight) read("state", 0);
            handler.postDelayed(this, 1200);
        }
    };

    WebMediaSession(Activity owner) {
        String source = "";
        try (InputStream in = owner.getAssets().open("firetv-media.js");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[4096]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            source = out.toString("UTF-8").trim();
        } catch (Exception e) {
            android.util.Log.w("FireTVMedia", "Media script unavailable", e);
        }
        script = source;
        session = new MediaSession(owner, "InternetFireTV");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS |
                MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { command("play", 0); }
            @Override public void onPause() { command("pause", 0); }
            @Override public void onStop() { command("pause", 0); }
            @Override public void onSeekTo(long pos) { command("seek", Math.max(0, pos)); }
            @Override public void onFastForward() { command("forward", 0); }
            @Override public void onRewind() { command("rewind", 0); }
        }, handler);
    }

    void attach(WebView view) {
        if (released) return;
        if (web != view) {
            reset();
            web = view;
        }
        schedule();
    }

    void setVisible(boolean value) {
        visible = value;
        if (!value) reset(); else schedule();
    }

    /** Invalidate callbacks from the previous page, including a pending poll. */
    void reset() {
        generation++;
        inFlight = false;
        handler.removeCallbacks(poll);
        active = false;
        if (!released) {
            session.setPlaybackState(new PlaybackState.Builder()
                    .setState(PlaybackState.STATE_NONE, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0).build());
            session.setActive(false);
        }
    }

    private void schedule() {
        handler.removeCallbacks(poll);
        if (visible && web != null && !released && !script.isEmpty()) handler.post(poll);
    }

    private void command(String action, long value) {
        if (active && visible && web != null && !released) read(action, value);
    }

    private void read(String action, long value) {
        final WebView target = web;
        final int page = generation, request = ++latest;
        inFlight = true;
        try {
            target.evaluateJavascript(script + "(" + JSONObject.quote(action) + "," + value + ")", result -> {
                if (released || !visible || target != web || page != generation || request != latest) return;
                inFlight = false;
                try {
                    JSONObject state = new JSONObject(result);
                    boolean playing = state.optBoolean("playing");
                    boolean buffering = state.optBoolean("buffering");
                    long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE |
                            PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP;
                    if (state.optBoolean("seekable")) actions |= PlaybackState.ACTION_SEEK_TO |
                            PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND;
                    session.setMetadata(new MediaMetadata.Builder()
                            .putString(MediaMetadata.METADATA_KEY_TITLE, state.optString("title", "Internet"))
                            .putLong(MediaMetadata.METADATA_KEY_DURATION, state.optLong("duration", -1)).build());
                    session.setPlaybackState(new PlaybackState.Builder().setActions(actions)
                            .setState(buffering ? PlaybackState.STATE_BUFFERING :
                                    playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                                    state.optLong("position", -1),
                                    playing && !buffering ? (float) state.optDouble("rate", 1) : 0)
                            .build());
                    if (!active) { session.setActive(true); active = true; }
                } catch (Exception e) {
                    if (active) {
                        session.setPlaybackState(new PlaybackState.Builder()
                                .setState(PlaybackState.STATE_NONE, -1, 0).build());
                        session.setActive(false); active = false;
                    }
                }
            });
        } catch (RuntimeException e) {
            reset();
            schedule();
        }
    }

    void release() {
        reset();
        released = true;
        web = null;
        session.release();
    }
}
