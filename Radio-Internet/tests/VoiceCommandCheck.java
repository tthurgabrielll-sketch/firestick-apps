package com.firetv.common;
public final class VoiceCommandCheck {
    static int count=0;
    static void check(String s, VoiceCommand.App fallback, VoiceCommand.App app, String q, boolean play){
        VoiceCommand c=VoiceCommand.parse(s,fallback,false);
        if(c.app!=app||!c.query.equals(q)||c.play!=play)throw new AssertionError(s+" -> "+c.app+" / "+c.query+" / "+c.play);
        count++;
    }
    public static void main(String[] args){
        check("Alexa, abra o YouTube",VoiceCommand.App.TV,VoiceCommand.App.YOUTUBE,"",false);
        check("Alexa toque O sol já nasceu no YouTube",VoiceCommand.App.RADIO,VoiceCommand.App.YOUTUBE,"O sol já nasceu",true);
        check("Abra louvor",VoiceCommand.App.INTERNET,VoiceCommand.App.YOUTUBE,"louvor",false);
        check("Abra louvor no YouTube",VoiceCommand.App.INTERNET,VoiceCommand.App.YOUTUBE,"louvor",false);
        check("Abra Multicanais na internet",VoiceCommand.App.TV,VoiceCommand.App.INTERNET,"Multicanais",false);
        check("Abra multinacionais",VoiceCommand.App.TV,VoiceCommand.App.INTERNET,"Multicanais",false);
        check("Alexa abra a TV",VoiceCommand.App.INTERNET,VoiceCommand.App.TV,"",false);
        check("Sintonize a Portal FM Corinto",VoiceCommand.App.TV,VoiceCommand.App.RADIO,"Portal FM Corinto",true);
        check("Procure Portal FM de Corinto",VoiceCommand.App.INTERNET,VoiceCommand.App.RADIO,"Portal FM Corinto",false);
        if(VoiceCommand.stationScore("Portal FM Corinto","Portal FM","Corinto • MG • 100,5 FM")<80||VoiceCommand.stationScore("Portal FM Corinto","Portal FM","São Paulo")==85)throw new AssertionError("station match");
        System.out.println("VoiceCommand: "+count+" commands and station matching passed");
    }
}
