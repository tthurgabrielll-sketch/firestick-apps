package br.com.internet.novo;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class RemoteRuleSetTest{
    private static int n;
    static void check(boolean v,String label){if(!v)throw new AssertionError(label);n++;}
    static InputStream input(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
    public static void main(String[] args)throws Exception{
        RemoteRuleSet.Builder b=new RemoteRuleSet.Builder();
        check(b.append(input("# comment\nads.example.test\n*.popup.example.test\nADS.EXAMPLE.TEST.\nhttps://bad.invalid/path\n||abp.example^\n127.0.0.1\ncom.br\n*\n"))==3,"only domains, normalized");
        check(b.append(input("tracking.example.org\npopup.example.test\n"))==2,"merge sources");
        RemoteRuleSet r=b.finish(123L);
        check(r.count()==3,"deduplication");
        check(r.blocks("ads.example.test"),"exact match");
        check(r.blocks("SUB. ads.example.test".replace(" ","")),"suffix match");
        check(r.blocks("popup.example.test."),"trailing dot");
        check(!r.blocks("notads.example.test"),"boundary");
        check(!r.blocks("ads.example.test.other"),"right boundary");
        check(!r.blocks("site.com.br"),"public suffix rejected");
        check(!r.blocks("127.0.0.1"),"IP rejected");
        check(!r.blocks("ordinary.example.test"),"normal domain");
        check(!r.blocks("example.test"),"parent not blocked");
        ByteArrayOutputStream out=new ByteArrayOutputStream();r.write(out);
        RemoteRuleSet recovered=RemoteRuleSet.read(new ByteArrayInputStream(out.toByteArray()));
        check(recovered.count()==3&&recovered.updatedAt==123L&&recovered.blocks("x.tracking.example.org"),"persistent offline index");
        check(out.size()==16+8*3,"compact index");
        try{RemoteRuleSet.read(input("broken"));throw new AssertionError("corruption accepted");}catch(IOException expected){n++;}
        try{RemoteRuleSet.read(new ByteArrayInputStream(java.util.Arrays.copyOf(out.toByteArray(),out.size()-1)));throw new AssertionError("truncation accepted");}catch(IOException expected){n++;}
        check(!RemoteRuleSet.validHost("ad-.example.test"),"invalid label");
        check(!RemoteRuleSet.validHost("com"),"bare TLD");
        check(!RemoteRuleSet.validHost("foo..test"),"empty label");
        check(RemoteRuleSet.validHost("xn--bcher-kva.example"),"punycode");
        if(args.length==2){
            RemoteRuleSet.Builder live=new RemoteRuleSet.Builder();
            for(String file:args)try(InputStream in=new FileInputStream(file)){int added=live.append(in);check(added>1000,"live source plausible");System.out.println("Source entries parsed: "+added);}
            RemoteRuleSet complete=live.finish(System.currentTimeMillis());
            check(complete.count()>10000&&complete.count()<=RemoteRuleSet.MAX_ENTRIES,"live index bounded");
            System.out.println("Live community index: "+complete.count()+" unique domains ("+(16L+8L*complete.count())+" bytes)");
        }
        System.out.println(n+" community filter checks passed");
    }
}
