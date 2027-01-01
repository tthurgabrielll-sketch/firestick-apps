package com.acabo.tv;
import java.util.*;
import java.util.regex.Pattern;

// User-reported reception is a preference for the matching source, not proof that every URL works.
final class ChannelPolicy {
 static final Set<String> ALLOWED_COUNTRIES=new HashSet<>(Arrays.asList(("br pt us gb uk ie ca au nz es mx ar bo cl co cr cu do ec sv gt hn ni pa py pe pr uy ve gq ao mz cv gw st tl bz gy jm tt bs bb ag dm gd kn lc vc ai bm ky ms tc vg vi fk gi im je gg int").split(" ")));
 static final Set<String> COUNTRIES=new HashSet<>(Arrays.asList(Locale.getISOCountries()));
 static boolean foreignScript(String value){for(int i=0;i<value.length();i++){int c=value.charAt(i);if(c>=0x400&&c<=0x52f||c>=0x3400&&c<=0x9fff||c>=0xac00&&c<=0xd7af||c>=0x3040&&c<=0x30ff||c>=0x590&&c<=0x6ff||c>=0x900&&c<=0x97f||c>=0xe00&&c<=0xe7f||c>=0x370&&c<=0x3ff)return true;}return false;}
 static final Pattern ALLOWED_LANGUAGE=Pattern.compile("(?i)\\b(?:pt|por|pt br|pt pt|portugues|portuguese|en|eng|en us|en gb|english|ingles|es|spa|spanish|espanol|espanhol|castellano)\\b");
 static final Pattern FOREIGN_REGION=Pattern.compile("(?i)\\b(?:china|chinese|chines|russia|russian|russo|germany|german|deutsch|alemanha|alemao|japan|japanese|japones|korea|coreano|arabic|arabia|hindi|turkey|turkish|turquia|france|french|frances|italia|italian|italiano|poland|polish|polones|ukraine|ukrainian|ucrania|vietnam|thai|thailand|indonesia|pakistan|bangladesh|iran|israel|greece|grego|romania|dutch|netherlands|filipino)\\b");
 static String label(M3u.Channel c){return Unified.norm(Unified.clean(c.name)).replaceFirst("^(?:br|brasil|brazil) ","");}
 static boolean allowed(M3u.Channel c){
   String language=Unified.norm(c.language);
   if(!language.isEmpty()&&!language.matches("und|unknown|desconhecido|mul|multi|multilingual|international"))return ALLOWED_LANGUAGE.matcher(language).find();
   if(label(c).equals("milan tv"))return true;
   String country=Unified.norm(c.country);if(!country.isEmpty()){
     boolean recognized=false,allowed=false;for(String v:country.split(" ")){if(COUNTRIES.contains(v.toUpperCase(Locale.ROOT))){recognized=true;if(ALLOWED_COUNTRIES.contains(v))allowed=true;}}
     if(recognized)return allowed;
     if(FOREIGN_REGION.matcher(country).find())return false;
   }
   String id=c.id.toLowerCase(Locale.ROOT);int dot=id.lastIndexOf('.');
   if(dot>=0){String suffix=id.substring(dot+1);if(suffix.length()==2&&COUNTRIES.contains(suffix.toUpperCase(Locale.ROOT)))return ALLOWED_COUNTRIES.contains(suffix);}
   if(foreignScript(c.name))return false;
   if(FOREIGN_REGION.matcher(Unified.norm(c.group)).find())return false;
   return !Unified.norm(c.name).matches(".*\\b(?:chinese|russian|german|deutsch|arabic|hindi|japanese|korean)\\b.*");
 }
 static boolean openConfirmed(String n){return n.matches("(?:arte ?1|cultura(?: fast)?|tv cultura|globo ?news|jovem pan(?: news)?|record(?: tv)?|reserva|sbt news|tv brasil|gazeta|tv gazeta|tve ?rs|tv e rs)");}
 static boolean directConfirmed(String n){return n.matches("(?:x ?sports?|xports|globo sp|sbt(?: nacional)?|adeso tv|araruna tv|aratu on|axn|band ?sports|band ?news|bem mais tv|canal do boi|telecine(?: .*)?|sony(?: .*)?|antes|a e|records|nick(?: online|elodeon)?|nickelodeon(?: online)?|globo novelas|ge fast|com brasil)");}
 static boolean sports(String n){return n.matches(".*\\b(?:tennis|tenis|atp|wta|real madrid|red bull|nfl|nhl|nba|milan tv|espn|x ?sports?|band ?sports|spor ?tv|premiere|combate)\\b.*");}
 static boolean extraConfirmed(String n){return n.matches(".*\\b(?:discovery|dreamworks|food network|suspense|telecine|cinema|movies|filmes)\\b.*");}
 static boolean reportedLinear(M3u.Channel c){String n=label(c);return openConfirmed(n)||directConfirmed(n)||sports(n)||n.matches("(?:discovery(?: .*)?|dreamworks|food network|filmes suspense)");}
 static int rank(M3u.Channel c){String n=label(c);if(openConfirmed(n))return 100;if(directConfirmed(n))return 110;if(sports(n))return 130;if(extraConfirmed(n))return 150;return 1000;}
 static int sourceRank(int index,M3u.Channel c){
   String n=label(c);
   if(index==17&&(directConfirmed(n)||Unified.preferred(c).equals("globo sp")||Unified.preferred(c).equals("sbt")))return 0;
   if((index==1||index==16)&&openConfirmed(n))return 2;
   if(index==18&&sports(n))return 3;
   if((index==10||index==19||index==1||index==16)&&extraConfirmed(n))return 4;
   if(index==17)return 12;if(index==1||index==16)return 14;if(index==5||index==6)return 18;if(index==18||index==19)return 20;if(index==0)return 60;return 30;
 }
 static String group(M3u.Channel c){
   String g=Unified.norm(c.group),n=label(c),p=Unified.preferred(c);
   if(g.equals("sports"))return "Esportes";
   if(g.equals("news")||g.equals("noticias"))return "Notícias";
   if(g.equals("movies")||g.equals("cinema")||g.equals("filmes e series"))return "Filmes e séries";
   if(g.equals("abertos")||g.equals("tv aberta")||g.equals("broadcast"))return "Abertos";
   if(g.isEmpty()||g.equals("outros")||g.equals("undefined")||g.equals("general")){
     if(sports(n)||p.startsWith("sportv")||p.startsWith("espn")||p.startsWith("premiere"))return "Esportes";
     if(n.contains("news")||n.contains("noticias"))return "Notícias";
     if(extraConfirmed(n)||n.matches(".*(?:axn|sony|nickelodeon|telecine).*"))return "Filmes e séries";
     if(openConfirmed(n)||p.startsWith("globo")||p.equals("sbt")||p.equals("record")||p.equals("band"))return "Abertos";
   }
   return c.group;
 }
 static int qualityPenalty(String name){String n=Unified.norm(name);return n.matches(".*\\b(?:4k|uhd|2160p|8k)\\b.*")?5:n.matches(".*\\b(?:sd|480p)\\b.*")?2:0;}
}
