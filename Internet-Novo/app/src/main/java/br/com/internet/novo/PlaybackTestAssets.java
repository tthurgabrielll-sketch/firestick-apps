package br.com.internet.novo;

import android.content.Context;
import android.webkit.WebResourceResponse;
import java.io.*;
import java.net.URI;
import java.util.*;

/** Exactly two bundled diagnostic assets on a synthetic HTTPS origin; never contacts the network. */
final class PlaybackTestAssets {
    static final String HOST="internet-teste.invalid";
    static final String PAGE="https://"+HOST+"/playback-test.html";
    private final Context app;
    private volatile byte[] video;
    PlaybackTestAssets(Context context){app=context.getApplicationContext();}
    WebResourceResponse intercept(String url,Map<String,String> requestHeaders){
        if(!HOST.equals(Protection.host(url)))return null;
        try{
            URI uri=URI.create(url);
            if(!Protection.isHttps(url))return error(403,"Forbidden");
            String path=uri.getPath();
            if("/playback-test.html".equals(path))return response("text/html",200,"OK",read("playback-test.html"),0,-1,false);
            if(!"/playback-test.mp4".equals(path))return error(404,"Not Found");
            byte[] data=video;if(data==null){data=read("playback-test.mp4");video=data;}
            String range=MediaRequestPolicy.header(requestHeaders,"Range");
            if(range.isEmpty())return response("video/mp4",200,"OK",data,0,data.length-1,true);
            if(!range.matches("bytes=[0-9]*-[0-9]*")||range.equals("bytes=-"))return errorRange(data.length);
            String[] bounds=range.substring(6).split("-",-1);
            long start=bounds[0].isEmpty()?Math.max(0L,data.length-Long.parseLong(bounds[1])):Long.parseLong(bounds[0]);
            long end=bounds[0].isEmpty()||bounds[1].isEmpty()?data.length-1:Math.min(data.length-1,Long.parseLong(bounds[1]));
            if(start<0||start>=data.length||end<start)return errorRange(data.length);
            return response("video/mp4",206,"Partial Content",data,(int)start,(int)end,true);
        }catch(Exception e){return error(404,"Not Found");}
    }
    private byte[] read(String asset)throws IOException{
        try(InputStream in=app.getAssets().open(asset);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>500000)throw new IOException("asset bounds");}
            return out.toByteArray();
        }
    }
    private static WebResourceResponse response(String mime,int status,String text,byte[] data,int start,int end,boolean ranges){
        if(end<0)end=data.length-1;
        Map<String,String> h=new HashMap<>();h.put("Cache-Control","no-store");h.put("Content-Length",Integer.toString(end-start+1));
        if(ranges)h.put("Accept-Ranges","bytes");
        if(status==206)h.put("Content-Range","bytes "+start+"-"+end+"/"+data.length);
        return new WebResourceResponse(mime,mime.equals("text/html")?"UTF-8":null,status,text,h,new ByteArrayInputStream(data,start,end-start+1));
    }
    private static WebResourceResponse error(int status,String text){return new WebResourceResponse("text/plain","UTF-8",status,text,Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
    private static WebResourceResponse errorRange(int length){return new WebResourceResponse("text/plain","UTF-8",416,"Range Not Satisfiable",Collections.singletonMap("Content-Range","bytes */"+length),new ByteArrayInputStream(new byte[0]));}
}
