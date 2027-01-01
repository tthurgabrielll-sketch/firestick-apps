package com.firetv.internet;
import java.util.Arrays;
import java.util.Locale;

/** IPv4 UDP DNS framing; bounded parser, no arbitrary input is forwarded as an IP packet. */
final class DnsPacket {
    static final int MAX_DNS=8192;
    final byte[] q, src, dst;
    final int port, end;
    final String name;
    private DnsPacket(byte[] q,byte[] src,byte[] dst,int port,int end,String name){this.q=q;this.src=src;this.dst=dst;this.port=port;this.end=end;this.name=name;}
    static int u16(byte[] b,int i){return ((b[i]&255)<<8)|(b[i+1]&255);}
    static void put(byte[] b,int i,int n){b[i]=(byte)(n>>8);b[i+1]=(byte)n;}
    static DnsPacket parse(byte[] p,int n){
        if(n<40||(p[0]&0xf0)!=0x40)return null;int ihl=(p[0]&15)*4,len=u16(p,2);
        if(ihl<20||len>n||len<ihl+20||(p[9]&255)!=17||(u16(p,6)&0x3fff)!=0)return null;
        if((p[16]&255)!=10||(p[17]&255)!=111||p[18]!=0||p[19]!=1||u16(p,ihl+2)!=53)return null;
        int udp=u16(p,ihl+4);if(udp<20||udp>len-ihl||udp-8>MAX_DNS)return null;
        byte[] q=Arrays.copyOfRange(p,ihl+8,ihl+udp);
        if((q[2]&0xf8)!=0||u16(q,4)!=1||u16(q,6)!=0||u16(q,8)!=0)return null;
        StringBuilder host=new StringBuilder();int pos=12;
        while(pos<q.length){int l=q[pos++]&255;if(l==0)break;if(l>63||pos+l>q.length||host.length()+l+1>253)return null;
            if(host.length()>0)host.append('.');for(int i=0;i<l;i++){int c=q[pos++]&255;if(c<33||c>126||c=='.')return null;host.append((char)c);}
        }
        if(pos+4>q.length||pos<13||q[pos-1]!=0||host.length()==0)return null;
        return new DnsPacket(q,Arrays.copyOfRange(p,12,16),Arrays.copyOfRange(p,16,20),u16(p,ihl),pos+4,host.toString().toLowerCase(Locale.ROOT));
    }
    byte[] error(int rcode){
        byte[] b=Arrays.copyOf(q,end);b[2]=(byte)(0x80|(q[2]&1));b[3]=(byte)(0x80|(rcode&15));put(b,6,0);put(b,8,0);put(b,10,0);return b;
    }
    boolean validResponse(byte[] r){return r!=null&&r.length>=12&&r.length<=MAX_DNS&&r[0]==q[0]&&r[1]==q[1]&&(r[2]&0x80)!=0;}
    byte[] reply(byte[] answer){
        int n=20+8+answer.length;byte[] p=new byte[n];p[0]=0x45;put(p,2,n);p[8]=64;p[9]=17;
        System.arraycopy(dst,0,p,12,4);System.arraycopy(src,0,p,16,4);put(p,10,checksum(p,0,20));
        put(p,20,53);put(p,22,port);put(p,24,8+answer.length);
        // IPv4 UDP permits checksum zero; IP header checksum is still calculated.
        System.arraycopy(answer,0,p,28,answer.length);return p;
    }
    static int checksum(byte[] p,int start,int length){long sum=0;for(int i=0;i<length;i+=2){int a=p[start+i]&255,b=i+1<length?p[start+i+1]&255:0;sum+=(a<<8)|b;}while((sum>>>16)!=0)sum=(sum&65535)+(sum>>>16);return (int)(~sum)&65535;}
}
