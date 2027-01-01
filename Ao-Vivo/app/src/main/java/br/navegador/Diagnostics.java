package br.navegador;
import android.app.AlertDialog;
import android.os.*;
import android.text.format.Formatter;
import android.content.pm.PackageInfo;
import android.webkit.WebView;
import androidx.webkit.WebViewCompat;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

final class Diagnostics {
    final AtomicInteger redirects=new AtomicInteger(),network=new AtomicInteger(),media=new AtomicInteger(),downloads=new AtomicInteger();
    private final Deque<String> recent=new ArrayDeque<>();
    synchronized void record(MainActivity a,String h,String rule,boolean redirect){
        if(redirect)redirects.incrementAndGet();else a.total.incrementAndGet();
        if(a.privateMode)return;
        // Somente regras locais e nomes de domínios, sem caminhos, queries ou texto de páginas.
        String host=Rules.host(h);
        if(!Rules.DOMAIN.matcher(host).matches()||host.length()>80)host="(oculto)";
        String text=host+"  •  "+rule;
        if(!text.equals(recent.peekFirst())){
            if(recent.size()==12)recent.removeLast();
            recent.addFirst(text);
        }
    }
    synchronized void show(MainActivity a){
        String web="não identificado";
        try{PackageInfo p=WebViewCompat.getCurrentWebViewPackage(a);if(p!=null)web=p.versionName;}catch(RuntimeException ignored){}
        Runtime rt=Runtime.getRuntime();
        Rules rules=Lists.active;
        StringBuilder report=new StringBuilder("Ao Vivo "+CentralUpdater.VERSION+" ("+CentralUpdater.CODE+")\nWebView "+web+"\n\n")
            .append("Requisições bloqueadas   ").append(a.total.get()).append("\nDesvios e pop-ups   ").append(redirects.get())
            .append("\nFalhas de rede   ").append(network.get()).append("\nErros de mídia   ").append(media.get())
            .append("\nFalhas de download   ").append(downloads.get())
            .append("\n\nHeap Java em uso   ").append(Formatter.formatFileSize(a,rt.totalMemory()-rt.freeMemory()))
            .append("\nArmazenamento   ").append(Espaco.info)
            .append("\n\nBase   ").append(rules.index==null?0:rules.index.count).append(" • ").append(Lists.indexStatus).append(" • ").append(rules.permanent.size()).append(" fixas")
            .append("\n").append(Lists.state).append("\nCentral   ").append(a.updates.state)
            .append("\n\nBloqueios recentes nesta sessão\n");
        if(recent.isEmpty())report.append("Nenhum registro.");
        for(String s:recent)report.append(s).append('\n');
        new AlertDialog.Builder(a).setTitle("Diagnóstico").setMessage(report)
          .setNeutralButton("Listas",(d,i)->Lists.menu(a)).setPositiveButton("Fechar",null)
          .setNegativeButton("Atualizações",(d,i)->a.updates.check(true)).show();
    }
}
