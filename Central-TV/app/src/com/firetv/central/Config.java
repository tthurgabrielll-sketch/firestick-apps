package com.firetv.central;

import android.content.Context;
import android.content.SharedPreferences;
import java.net.URI;

final class Config {
    final String endpoint, token;
    Config(String endpoint, String token) {
        this.endpoint = endpoint == null ? "" : endpoint.trim().replaceAll("/+$", "");
        this.token = token == null ? "" : token.trim();
    }
    boolean valid() {
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && host != null
                    && (host.matches("[a-z0-9]+\\.execute-api\\.[a-z0-9-]+\\.amazonaws\\.com")
                        || host.matches("[a-z0-9-]+\\.onrender\\.com"))
                    && uri.getPort() == -1 && uri.getRawUserInfo() == null && uri.getRawQuery() == null
                    && uri.getRawFragment() == null && (uri.getRawPath()==null || uri.getRawPath().isEmpty())
                    && token.matches("[a-f0-9]{32}");
        } catch (RuntimeException ex) { return false; }
    }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("central_private", Context.MODE_PRIVATE); }
    static Config load(Context c) {
        SharedPreferences p=prefs(c);return new Config(p.getString("endpoint",""),p.getString("token",""));
    }
    void save(Context c) { prefs(c).edit().putString("endpoint",endpoint).putString("token",token).apply(); }
}
