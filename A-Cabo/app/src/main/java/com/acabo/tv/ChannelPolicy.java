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
 static final Pattern LEADING_BR=Pattern.compile("^(?:br|brasil|brazil) ");
 static final Pattern RADIO=Pattern.compile("(?:^| )radios?(?: |$)");
 static final Pattern AUDIO=Pattern.compile("(?i)\\.(?:mp3|aac|aacp|ogg|opus|flac|m4a|pls)(?:$|[?#])");
 static String label(M3u.Channel c){
   if(c.normalizedLabel==null)c.normalizedLabel=LEADING_BR.matcher(Unified.norm(Unified.clean(c.name))).replaceFirst("");
   return c.normalizedLabel;
 }
 static String stationId(String id){
   int variant=id.indexOf('@');
   return (variant<0?id:id.substring(0,variant)).trim().toLowerCase(Locale.ROOT);
 }
 static boolean audioOnly(M3u.Channel c){
   if(RADIO.matcher(Unified.norm(c.group)).find())return true;
   if(c.streams.isEmpty())return false;
   for(M3u.Stream s:c.streams)if(!AUDIO.matcher(s.url).find())return false;
   return true;
 }
 static boolean allowed(M3u.Channel c){
   if(audioOnly(c))return false;
   String language=Unified.norm(c.language);
   if(!language.isEmpty()&&!language.matches("und|unknown|desconhecido|mul|multi|multilingual|international"))return ALLOWED_LANGUAGE.matcher(language).find();
   if(label(c).equals("milan tv")||label(c).matches("red bull tv(?: br| brasil| us| uk| au| es)?"))return true;
   String country=Unified.norm(c.country);if(!country.isEmpty()){
     boolean recognized=false,allowed=false;for(String v:country.split(" ")){if(COUNTRIES.contains(v.toUpperCase(Locale.ROOT))){recognized=true;if(ALLOWED_COUNTRIES.contains(v))allowed=true;}}
     if(recognized)return allowed;
     if(FOREIGN_REGION.matcher(country).find())return false;
   }
   String id=stationId(c.id);int dot=id.lastIndexOf('.');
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
   if(index==22)return 13;if(index==21)return 25;if(index==17)return 12;if(index==1||index==16)return 14;if(index==5||index==6)return 18;if(index==18||index==19)return 20;if(index==0)return 60;return 30;
 }
 static String group(M3u.Channel c){
   String g=Unified.norm(c.group),n=label(c),p=Unified.preferred(c);
   if(p.startsWith("sportv ")||p.startsWith("espn ")||p.startsWith("premiere ")||p.startsWith("xsports")||p.equals("combate")||sports(n))return "Esportes";
   if(n.contains("news")||g.matches(".*\\b(?:news|noticias)\\b.*"))return "Notícias";
   if(p.startsWith("globo ")||p.equals("record")||p.equals("sbt")||p.equals("band")||g.equals("tv aberta brasil"))return "Abertos";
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
 // Snapshot of 2027-01-02. Match exact addresses only. A replacement URL is a new
 // candidate. Fingerprints keep query strings and playlist details out of the repo.
 static final Set<String> MISSING=new HashSet<>(Arrays.asList(
     "3c486d87-0da1-3755-8c04-638e80d74875",
     "2760c795-52fb-30f3-b710-fc72d154e995",
     "c408fec5-8598-3405-a317-0f8fc4333515",
     "9a63b3d8-80bb-3419-b0c9-a3d2e6caafbf"));
 static final Set<String> TBLACK_MEDIA=new HashSet<>(Arrays.asList(
     "63293688-4f9a-3942-892e-e86a065b1b59",
     "6365b42b-84dc-339c-b5d1-911d45bbd60e",
     "c3a25e27-3d26-3be1-9507-672032c5cdc1",
     "433fe2f2-e64e-3a15-a53e-9b65ca4aa6bc"));
 static final Set<String> SAMPLED_VIDEO=new HashSet<>(Arrays.asList(
     "324fb4f8-f1cc-3f77-9607-e0d0e71bd0d5",
     "e84384e9-6ad4-30e1-bba3-b1fd54c0302a",
     "ece952ce-4592-34c0-926c-7279db9749a2",
     "b12b8f03-a2e4-3257-9162-8f64825caf77",
     "a51ca2e7-a0ec-3534-a20c-49b281b0f677",
     "ad6b9ecd-8cf4-3c48-815c-846d017e8359",
     "a9b30e8b-01d4-34ca-bc30-682002c0f525",
     "e74e3bd1-8779-31ad-bd35-9547661f5068",
     "61e35c9d-bb6d-3c8c-8a53-6d40d4fb7689",
     "641ae195-4d71-322d-a1c1-b1d0ca79f4db",
     "16c77c4c-65f1-358e-9632-d9fa12d241d5",
     "49d4a5ef-f3c2-3d29-9626-edd02a58390b",
     "c35c3918-4b2f-3f37-8b0f-4e0b29ba8d6e",
     "dbec6a18-f27e-34cc-8fc0-73aab1fb1bbf",
     "2a7ac4d8-1627-370b-8687-cf4ba77105b4",
     "e3b5666c-1080-3451-984e-b05293015890",
     "1169b8cc-a62e-363e-8173-36db4a9249ad",
     "4b8a114d-cab3-3c6a-a731-c25b28a4740c",
     "0fc9e09e-dda4-370c-bedd-1e5c2957cdc2",
     "c2df7a81-855b-3b5f-a533-802f0c2fc286",
     "87da8d1c-2ca0-3531-95ce-c609b615ac82",
     "b6fa51e2-b6ad-3418-8f46-7ef23b66e6f2",
     "f93b1d38-1c9c-3cc9-9b96-8f627a222262",
     "7c6e72d9-65f8-30fc-a344-e750a586cba6",
     "5c73bb8d-87db-3a8f-80a3-e8f4f28eaebc",
     "cd237abd-2168-3f93-bfda-de0523e0b941",
     "fa520c53-0010-35a0-993b-cfd7fbc88e3e",
     "88c1e748-8d83-3458-bb06-2595ef8d6922",
     "0e655ad8-707c-38e4-83bd-bd4f13a9b3f1",
     "7785f79c-cbcf-3173-b8b0-acc49f7b8d72",
     "dd747285-efb0-3f7c-9fd0-a021bef980de",
     "22c4f61b-6f8b-3ff0-ac62-0fee6f120399",
     "d3447231-3a03-380e-858c-164d5a791765",
     "2ed3f7b4-a76d-3c25-8b67-98c81c5793b6",
     "886f8c0f-0639-3591-9dc0-04bb6e1cdc53",
     "03c3db60-2d7e-3cbe-9f8d-3080a4d2c5c5",
     "16e3e094-4069-3537-a4e7-f22a090a8ea9",
     "b58fee58-7164-3fa3-a5ae-1efb606073a0",
     "b5dfb6c0-9f38-3347-969d-843654acfb1d",
     "08b6a143-dced-3905-832d-08884ec0a8a4",
     "63293688-4f9a-3942-892e-e86a065b1b59",
     "c3a25e27-3d26-3be1-9507-672032c5cdc1",
     "f33f23ca-e688-3e60-a508-3ba8ac908526",
     "433fe2f2-e64e-3a15-a53e-9b65ca4aa6bc"));
 static boolean include(int source,String url){
   String id=Unified.uuid(url);
   return source==21?TBLACK_MEDIA.contains(id):!MISSING.contains(id);
 }
 static boolean sampled(M3u.Stream s){return SAMPLED_VIDEO.contains(Unified.uuid(s.url));}
 static int qualityPenalty(String name){String n=Unified.norm(name);return n.matches(".*\\b(?:4k|uhd|2160p|8k)\\b.*")?5:n.matches(".*\\b(?:sd|480p)\\b.*")?2:0;}
}
