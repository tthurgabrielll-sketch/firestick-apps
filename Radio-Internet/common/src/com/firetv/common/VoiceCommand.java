package com.firetv.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Intent text routing without guessing the source of a spoken command. */
public final class VoiceCommand {
    public enum App { INTERNET, RADIO, TV, YOUTUBE }
    public final App app;
    public final String query;
    public final boolean play;
    private VoiceCommand(App app, String query, boolean play) {
        this.app=app; this.query=query; this.play=play;
    }
    public static String norm(String s) {
        return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFD)
                .replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+"," ").trim();
    }
    private static final Pattern PREFIX=Pattern.compile("(?iu)^\\s*(?:(?:alexa)[,!.: ]+)?(?:(?:por favor)\\s+)?(?:abra|abre|abrir|toque|toca|tocar|reproduza|reproduzir|sintonize|sintoniza|sintonizar|procure|procurar|pesquise|pesquisar|busque|buscar|encontre|encontrar|coloque|coloca|ponha|acessar|acesse)\\b\\s*");
    private static final Pattern PLAY=Pattern.compile("^(?:alexa )?(?:por favor )?(?:toque|toca|tocar|reproduza|reproduzir|sintonize|sintoniza|sintonizar|coloque|coloca|ponha)\\b");
    private static final String YT="(?:youtube|smart\\s*tube)";
    private static final String WEB="(?:internet|navegador)";
    private static final String RADIO="(?:rádio voz|radio voz|rádio|radio)";
    private static final String TV="(?:tv|televisão|televisao|see\\s*you|seeyou)";
    private static final String[][] ALIASES={{YT,"YOUTUBE"},{WEB,"INTERNET"},{RADIO,"RADIO"},{TV,"TV"}};
    public static VoiceCommand parse(String input, App fallback, boolean requestedPlay) {
        String raw=input==null?"":input.trim();
        if(raw.length()>240)raw=raw.substring(0,240);
        boolean play=requestedPlay||PLAY.matcher(norm(raw)).find();
        String q=PREFIX.matcher(raw).replaceFirst("").trim().replaceFirst("(?iu)^(?:alexa)[,!.: ]+","");
        App target=fallback;
        boolean explicit=false;
        for(String[] a:ALIASES) {
            Matcher suffix=Pattern.compile("(?iu)\\s+(?:no|na|pelo|pela|em)\\s+"+a[0]+"\\s*[.!?]*$").matcher(q);
            if(suffix.find()){target=App.valueOf(a[1]);q=q.substring(0,suffix.start()).trim();explicit=true;break;}
        }
        // Prefix recognition only if an app name is the first whole token.
        if(!explicit)for(String[] a:ALIASES){
            Matcher prefix=Pattern.compile("(?iu)^(?:(?:o|a)\\s+)?"+a[0]+"(?:\\s*[:,-]\\s*|\\s+|$)").matcher(q);
            if(prefix.find()){target=App.valueOf(a[1]);q=q.substring(prefix.end()).trim();explicit=true;break;}
        }
        String n=norm(q).replaceFirst("^(?:o|a) ","");
        if(!explicit){
            if(n.matches("portal(?: fm)?(?: (?:de )?corinto)?"))target=App.RADIO;
            else if(n.matches("louvor(?:es)?|música|musica|musicas"))target=App.YOUTUBE;
            else if(n.matches("multicanais(?: (?:hd|im|1|2))?|multinacionais(?: (?:hd|im|1|2))?|fute ?max|pobre ?flix"))target=App.INTERNET;
        }
        if(target==App.RADIO&&n.matches("portal(?: fm)?(?: (?:de )?corinto)?"))q="Portal FM Corinto";
        if(target==App.INTERNET&&n.startsWith("multinacionais"))q=q.replaceFirst("(?iu)multinacionais","Multicanais");
        if(target==App.INTERNET||target==App.RADIO||target==App.TV)q=q.replaceFirst("(?iu)^(?:o|a)\\s+","").trim();
        return new VoiceCommand(target,q,play);
    }
    /** Stable voice matching, exact station name before name+city or token subset. */
    public static int stationScore(String query,String name,String city) {
        String q=norm(query), n=norm(name), all=norm(name+" "+city);
        q=q.replaceFirst("^radio ","").replace(" de "," ").trim();
        if(q.isEmpty())return 0;
        if(q.equals(n))return 100;
        if(q.equals(all))return 99;
        String[] words=q.split(" ");
        for(String word:words)if(!(" "+all+" ").contains(" "+word+" "))return 0;
        return words.length>1?85:65;
    }
}
