package br.com.internet.novo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/** Compact, bounded, data-only domain suffix index. No downloaded JS or regex execution. */
final class RemoteRuleSet {
    static final int MAX_ENTRIES=400000;
    static final int MAX_BYTES=16*1024*1024;
    static final int MAGIC=0x494E5231; // INR1
    static final RemoteRuleSet EMPTY=new RemoteRuleSet(new long[0],0);
    final long updatedAt;
    private final long[] keys;
    private RemoteRuleSet(long[] keys,long updatedAt){this.keys=keys;this.updatedAt=updatedAt;}
    int count(){return keys.length;}
    boolean blocks(String host){
        if(host==null || host.length()>253 || host.length()==0)return false;
        String h=host.toLowerCase(Locale.ROOT);
        if(h.endsWith("."))h=h.substring(0,h.length()-1);
        // Do not match a bare top-level label.
        for(int offset=0;h.indexOf('.',offset)>=0;){
            if(Arrays.binarySearch(keys,hash(h,offset))>=0)return true;
            int dot=h.indexOf('.',offset);offset=dot+1;
        }
        return false;
    }
    private static long hash(String s,int start){
        long v=0xcbf29ce484222325L;
        for(int i=start;i<s.length();i++){v^=s.charAt(i);v*=0x100000001b3L;}
        return v;
    }
    static boolean validHost(String s){
        if(s==null||s.length()>253||s.length()<4)return false;
        int labels=0,start=0;
        for(int i=0;i<=s.length();i++){
            if(i==s.length()||s.charAt(i)=='.'){
                int n=i-start;if(n<1||n>63||s.charAt(start)=='-'||s.charAt(i-1)=='-')return false;
                labels++;if(i==s.length()){
                    char c=s.charAt(start);if(c<'a'||c>'z')return false;
                    if(labels<2)return false;
                    // Reject common two-label public suffix forms if malformed upstream.
                    if(labels==2&&n==2){
                        String first=s.substring(0,s.indexOf('.'));
                        if(first.matches("co|com|net|org|gov|edu|ac|ne|or|go"))return false;
                    }
                    return true;
                }
                start=i+1;
            }else{
                char c=s.charAt(i);if(!((c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='-'))return false;
            }
        }
        return false;
    }
    static final class Builder{
        private final long[] values=new long[MAX_ENTRIES];
        private int used;
        int append(InputStream in)throws IOException{
            // Input is limited even if the server omits Content-Length.
            InputStream bounded=new FilterInputStream(in){
                int bytes;
                @Override public int read()throws IOException{
                    int n=super.read();if(n>=0&&++bytes>MAX_BYTES)throw new IOException("list too large");return n;
                }
                @Override public int read(byte[] b,int off,int len)throws IOException{
                    int n=super.read(b,off,len);if(n>0&&(bytes+=n)>MAX_BYTES)throw new IOException("list too large");return n;
                }
            };
            int before=used;
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(bounded,StandardCharsets.UTF_8),8192)){
                String row;
                while((row=reader.readLine())!=null){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(row.length()>512)throw new IOException("unexpected oversized line");
                    String h=row.trim().toLowerCase(Locale.ROOT);
                    if(h.startsWith("#")||h.startsWith("!"))continue;
                    if(h.startsWith("*."))h=h.substring(2);
                    if(h.endsWith("."))h=h.substring(0,h.length()-1);
                    if(!validHost(h))continue;
                    if(used>=MAX_ENTRIES)throw new IOException("too many entries");
                    values[used++]=hash(h,0);
                }
            }
            return used-before;
        }
        RemoteRuleSet finish(long timestamp){
            Arrays.sort(values,0,used);
            int unique=0;
            for(int i=0;i<used;i++)if(unique==0||values[i]!=values[unique-1])values[unique++]=values[i];
            return new RemoteRuleSet(Arrays.copyOf(values,unique),timestamp);
        }
    }
    void write(OutputStream stream)throws IOException{
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(stream));
        writeRecord(out);out.flush();
    }
    void writeRecord(DataOutputStream out)throws IOException{
        out.writeInt(MAGIC);out.writeLong(updatedAt);out.writeInt(keys.length);
        for(long key:keys)out.writeLong(key);
    }
    static RemoteRuleSet read(InputStream stream)throws IOException{
        DataInputStream in=new DataInputStream(new BufferedInputStream(stream));
        RemoteRuleSet result=readRecord(in);
        if(in.read()!=-1)throw new IOException("trailing data");
        return result;
    }
    static RemoteRuleSet readRecord(DataInputStream in)throws IOException{
        if(in.readInt()!=MAGIC)throw new IOException("format");
        long when=in.readLong();int count=in.readInt();
        if(count<1||count>MAX_ENTRIES||when<=0)throw new IOException("invalid index");
        long[] keys=new long[count];
        for(int i=0;i<count;i++){keys[i]=in.readLong();if(i>0&&keys[i]<=keys[i-1])throw new IOException("invalid order");}
        return new RemoteRuleSet(keys,when);
    }
}
