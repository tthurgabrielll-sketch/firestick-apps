package br.com.internet.novo;

import java.util.LinkedHashMap;
import java.util.Map;

/** Small in-memory page summary. No full URLs, query strings, cookies or browsing history. */
final class PlaybackDiagnostics {
    private final Map<String,Integer> hosts=new LinkedHashMap<>();
    private int local,strict,general,mediaAllowed,errors;
    private String lastError="";
    synchronized void reset(){hosts.clear();local=strict=general=mediaAllowed=errors=0;lastError="";}
    synchronized void block(String host,String reason){
        if("local".equals(reason))local++;else if("strict".equals(reason))strict++;else general++;
        if(host==null||host.isEmpty())return;
        String key=reason+" • "+host;
        Integer n=hosts.get(key);
        if(n!=null)hosts.put(key,n+1);else if(hosts.size()<16)hosts.put(key,1);
    }
    synchronized void mediaAllowed(){mediaAllowed++;}
    synchronized void error(String host,int code,String kind){
        errors++;lastError=kind+" "+code+(host==null||host.isEmpty()?"":" • "+host);
    }
    synchronized String report(){
        StringBuilder s=new StringBuilder("Bloqueios nesta página: locais "+local+", pop-ups "+strict+", comunitários "+general+
            "\nMídia compatível permitida: "+mediaAllowed+"\nErros de rede/HTTP: "+errors);
        if(!lastError.isEmpty())s.append("\nÚltimo: ").append(lastError);
        if(!hosts.isEmpty()){s.append("\n\nDomínios bloqueados (até 16):");for(Map.Entry<String,Integer> e:hosts.entrySet())s.append("\n").append(e.getKey()).append(" × ").append(e.getValue());}
        return s.toString();
    }
}
