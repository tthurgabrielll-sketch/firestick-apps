package com.acabo.tv;

import java.util.Locale;

// Deterministic rules, testable without Android. HTTP HEAD confirms only server contact.
final class HealthPolicy {
 static final long MIN=60_000L,HOUR=60*MIN,DAY=24*HOUR,GOOD=3*DAY,HEAD_FRESH=3*HOUR;
 static final int UNKNOWN=0,REACHABLE=1,ABSENT=2;
 static int classifyHead(int code){return code==404||code==410?ABSENT:code>=200&&code<300?REACHABLE:UNKNOWN;}
 static boolean definitivePlayback(int code){return code==401||code==403||code==404||code==410||code==451;}
 static long quarantine(int failures,boolean definite){if(definite)return 6*HOUR;return Math.min(2*HOUR,5*MIN*(1L<<Math.min(5,Math.max(0,failures-1))));}
 static int rank(long now,long good,long contacted,String url){
   if(good>0&&now-good<GOOD)return 0;
   if(contacted>0&&now-contacted<HEAD_FRESH)return 1;
   return 2;
 }
 static String message(int http,String detail){
   if(http==401||http==403||http==451)return "Acesso não autorizado pela fonte";
   if(http==404||http==410)return "Endereço não encontrado";
   if(http>=500)return "Servidor indisponível";
   if(http>0)return "HTTP "+http;
   String s=detail==null?"":detail.toLowerCase(Locale.ROOT);
   if(s.contains("tempo")||s.contains("timeout"))return "Tempo de sintonia esgotado";
   if(s.contains("decoder")||s.contains("decoding"))return "Formato/decodificador incompatível";
   if(s.contains("ended"))return "Transmissão encerrada";
   return "Falha de reprodução";
 }
}
