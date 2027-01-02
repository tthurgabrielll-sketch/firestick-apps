package com.acabo.tv;

import android.app.AlertDialog;
import java.util.*;
import android.widget.Toast;

// Device-local report: names and counts, not addresses, headers, passwords or tokens.
final class Diagnostics {
    final MainActivity a;
    Diagnostics(MainActivity a){this.a=a;}
    void open(){
        List<M3u.Channel> channels=a.unifiedChannels;List<M3u.Channel> report=new ArrayList<>();
        int confirmed=0,hidden=0,pending=0,alternatives=0,blocked=0;
        for(M3u.Channel c:channels){
            if(a.availability.hidden(c))hidden++;else if(a.availability.proven(c))confirmed++;else pending++;
            alternatives+=c.streams.size();blocked+=c.streams.size()-a.availability.usable(c);
            if(a.isFavorite(c)||a.availability.hidden(c)||a.availability.proven(c))report.add(c);
        }
        String summary=channels.size()+" canais · "+alternatives+" fontes\n"+confirmed+" com vídeo confirmado · "+hidden+" ocultos\n"+
            pending+" a confirmar · "+blocked+" fontes em espera\n"+
            "Nesta sessão, "+a.availability.checked()+" fontes testadas e "+a.availability.found()+" listas HLS reconhecidas.";
        if(a.playing&&a.frameReady)summary+="\n"+a.playingList.get(a.current).name+"  ·  "+a.resolution+"  ·  primeira imagem em "+String.format(Locale.forLanguageTag("pt-BR"),"%.1f s",a.firstFrameMs/1000.0);
        summary+="\nSó a imagem na TV confirma a reprodução.";
        if(a.lounge!=null)summary+="\n\nListas: "+a.lounge.sourceStatus();
        Runtime vm=Runtime.getRuntime();long used=(vm.totalMemory()-vm.freeMemory())/1048576,max=vm.maxMemory()/1048576;
        summary+="\nMemória Java: "+used+" / "+max+" MB"+"\nQualidade: "+PlaybackFactory.QUALITY[a.qualityMode()];
        String fatal=a.settings.getString("lastFatal","");if(!fatal.isEmpty())summary+="\nÚltimo encerramento: "+fatal;
        String memory=a.settings.getString("memoryNotice","");if(!memory.isEmpty())summary+="\n"+memory;
        String[] names=new String[report.size()];for(int i=0;i<report.size();i++){M3u.Channel c=report.get(i);names[i]=c.name+"  •  "+a.availability.state(c)+"  ("+a.availability.usable(c)+"/"+c.streams.size()+")";}
        if(a.playing&&a.current>=0&&a.current<a.playingList.size()&&a.frameReady)
            summary+="\nFonte "+(a.stream+1)+" de "+a.candidates.size();
        AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle("Diagnóstico de canais").setMessage(summary)
          .setPositiveButton("Ver emissoras",(d,w)->new AlertDialog.Builder(a).setTitle("Favoritos, confirmados e suspensos").setItems(names,(x,i)->detail(report.get(i))).setNegativeButton("Voltar",(x,i)->open()).show())
          .setNeutralButton(a.confirmedOnly?"Mostrar todos":"Só confirmados",(d,w)->{a.confirmedOnly=!a.confirmedOnly;if(a.lounge!=null)a.lounge.live(false);a.renderChannels();a.updateCount();if(a.confirmedOnly&&a.visible.isEmpty())Toast.makeText(a,"Nenhum canal confirmado ainda. Volte ao diagnóstico para mostrar todos.",Toast.LENGTH_LONG).show();})
          .setNegativeButton("Fechar",null);
        AlertDialog window=dialog.create();
        window.setOnShowListener(d->{
            android.widget.Button detail=window.getButton(AlertDialog.BUTTON_POSITIVE);
            detail.requestFocus();
            detail.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
            android.util.Log.i("ACabo","Diagnostics opened");
        });
        window.show();
    }
    void detail(M3u.Channel c){
        String msg=a.availability.state(c)+"\n"+a.availability.usable(c)+" de "+c.streams.size()+" fontes disponíveis para testar";
        if(a.availability.hidden(c)||a.availability.usable(c)<c.streams.size())msg+="\nÚltima falha: "+a.availability.failureReason(c);
        new AlertDialog.Builder(a).setTitle(c.name).setMessage(msg)
          .setPositiveButton("Sintonizar",(d,w)->{if(a.availability.hidden(c))a.availability.retry(c);a.tuneDiagnostic(c);})
          .setNeutralButton("Rever fontes",(d,w)->{a.availability.retry(c);a.healthChanged();open();})
          .setNegativeButton("Voltar",(d,w)->open()).show();
    }
}
