package br.com.internet.novo;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
public class MediaRequestPolicyTest{
    private static int n;
    static void check(boolean v,String label){if(!v)throw new AssertionError(label);n++;}
    static Map<String,String> header(String a,String b){return Collections.singletonMap(a,b);}
    static RemoteRuleSet rules(String hosts)throws Exception{
        RemoteRuleSet.Builder b=new RemoteRuleSet.Builder();b.append(new ByteArrayInputStream(hosts.getBytes(StandardCharsets.UTF_8)));return b.finish(42L);
    }
    public static void main(String[] args)throws Exception{
        check(MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/index.m3u8","GET",header("Accept","*/*")),"HLS manifest");
        check(MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/chunk.m4s","GET",header("sec-fetch-dest","empty")),"MSE segment");
        check(MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/part.ts","GET",header("Range","bytes=0-")),"HLS segment");
        check(MediaRequestPolicy.identifiedMedia("https://cdn.example.test/media/opaque","GET",header("Sec-Fetch-Dest","video")),"opaque media destination");
        check(MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/manifest","GET",header("Accept","application/dash+xml")),"DASH explicit accept");
        check(MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/manifest","GET",header("Accept","application/x-mpegURL")),"legacy HLS MIME");
        check(!MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/chunk.mp4","GET",header("Sec-Fetch-Dest","script")),"script masquerading as media");
        check(!MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/chunk.mp4","GET",header("Accept","text/html,application/xhtml+xml")),"frame masquerading as media");
        check(!MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/chunk.mp4","POST",header("Accept","video/mp4")),"no POST exception");
        check(!MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/chunk.mp4","GET",Collections.emptyMap()),"no metadata no exception");
        check(!MediaRequestPolicy.identifiedMedia("https://cdn.example.test/ads/preroll.mp4","GET",header("Accept","video/mp4")),"ad creative path protected");
        check(!MediaRequestPolicy.identifiedMedia("https://cdn.example.test/live/sponsor.mp4?adformat=video","GET",header("Accept","video/mp4")),"ad query protected");
        check(!MediaRequestPolicy.identifiedMedia("https://chillbet.example.test/content.mp4","GET",header("Accept","video/mp4")),"local strong domain never exempted");
        check(!MediaRequestPolicy.identifiedMedia("http://cdn.example.test/chunk.mp4","GET",header("Accept","video/mp4")),"no cleartext exception");
        check(MediaRequestPolicy.safeEmbeddedInternal("about:blank"),"embedded blank");
        check(MediaRequestPolicy.safeEmbeddedInternal("about:srcdoc"),"embedded srcdoc");
        check(MediaRequestPolicy.safeEmbeddedInternal("blob:https://cdn.example.test/abc"),"embedded HTTPS object URL");
        check(!MediaRequestPolicy.safeEmbeddedInternal("blob:https://chillbet.example.test/abc"),"known ad blob denied");
        check(!MediaRequestPolicy.safeEmbeddedInternal("intent://external"),"external intent denied");
        check(!MediaRequestPolicy.safeEmbeddedInternal("file:///etc/passwd"),"file access denied");
        CommunityIndex index=new CommunityIndex(rules("media.example.test\nshared.example.test\n"),rules("popups.example.test\nshared.example.test\n"),true);
        check(index.match("x.media.example.test")==CommunityIndex.Match.GENERAL,"general tier");
        check(index.match("shared.example.test")==CommunityIndex.Match.STRICT,"strict wins overlap");
        check(index.match("popups.example.test")==CommunityIndex.Match.STRICT,"popup tier");
        check(index.match("ordinary.example.test")==CommunityIndex.Match.NONE,"unlisted");
        ByteArrayOutputStream data=new ByteArrayOutputStream();index.write(data);
        CommunityIndex copy=CommunityIndex.read(new ByteArrayInputStream(data.toByteArray()));
        check(copy.split&&copy.updatedAt==42&&copy.match("shared.example.test")==CommunityIndex.Match.STRICT,"offline split preserved");
        CommunityIndex legacy=new CommunityIndex(RemoteRuleSet.EMPTY,rules("media.example.test\n"),false);
        check(legacy.match("media.example.test")==CommunityIndex.Match.STRICT,"old merged lists stay strict");
        PlaybackDiagnostics d=new PlaybackDiagnostics();d.block("media.example.test","general");d.mediaAllowed();d.error("cdn.example.test",503,"HTTP");
        check(d.report().contains("Mídia compatível permitida: 1")&&d.report().contains("HTTP 503"),"diagnostic counters");
        d.reset();check(!d.report().contains("cdn.example.test"),"no previous page data");
        System.out.println(n+" media policy and diagnostic checks passed");
    }
}
