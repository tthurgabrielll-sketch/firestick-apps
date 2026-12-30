package com.firetv.central;

import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

final class Relay {
    private final Config config;
    Relay(Config config){this.config=config;}
    JSONObject poll() throws Exception {return request("GET","/poll",null);}
    void ack(String id,String status) throws Exception {
        request("POST","/ack",new JSONObject().put("id",id).put("status",status));
    }
    private JSONObject request(String method,String path,JSONObject body) throws Exception {
        if(!config.valid())throw new IllegalArgumentException("config");
        HttpsURLConnection c=(HttpsURLConnection)new URL(config.endpoint+path).openConnection();
        try {
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(7000);
            c.setRequestMethod(method);c.setRequestProperty("Authorization","Bearer "+config.token);
            c.setRequestProperty("Accept","application/json");c.setUseCaches(false);
            if(body!=null){
                byte[] raw=body.toString().getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);c.setFixedLengthStreamingMode(raw.length);c.setRequestProperty("Content-Type","application/json");
                try(java.io.OutputStream out=c.getOutputStream()){out.write(raw);}
            }
            int code=c.getResponseCode();if(code==401)throw new SecurityException("Token inválido");
            if(code!=200)throw new java.io.IOException("HTTP "+code);
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[1024];int n;
                while((n=in.read(buffer))!=-1){if(out.size()+n>16384)throw new java.io.IOException("Resposta grande");out.write(buffer,0,n);}
                return new JSONObject(out.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
}
