package br.com.internet.novo;

import java.io.*;

/** Keep popup/ad-specific list independent from the broad multi-purpose list. */
final class CommunityIndex {
    static final int MAGIC=0x494E4332;
    static final CommunityIndex EMPTY=new CommunityIndex(RemoteRuleSet.EMPTY,RemoteRuleSet.EMPTY,false);
    final RemoteRuleSet general,strict;
    final boolean split;
    final long updatedAt;
    CommunityIndex(RemoteRuleSet general,RemoteRuleSet strict,boolean split){
        this.general=general;this.strict=strict;this.split=split;
        updatedAt=split?Math.min(general.updatedAt,strict.updatedAt):strict.updatedAt;
    }
    enum Match{NONE,GENERAL,STRICT}
    Match match(String host){
        if(strict.blocks(host))return Match.STRICT;
        return general.blocks(host)?Match.GENERAL:Match.NONE;
    }
    int count(){return general.count()+strict.count();}
    void write(OutputStream stream)throws IOException{
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(stream));
        out.writeInt(MAGIC);general.writeRecord(out);strict.writeRecord(out);out.flush();
    }
    static CommunityIndex read(InputStream stream)throws IOException{
        DataInputStream in=new DataInputStream(new BufferedInputStream(stream));
        if(in.readInt()!=MAGIC)throw new IOException("community format");
        RemoteRuleSet general=RemoteRuleSet.readRecord(in),strict=RemoteRuleSet.readRecord(in);
        if(general.count()+strict.count()>RemoteRuleSet.MAX_ENTRIES||in.read()!=-1)throw new IOException("community bounds");
        return new CommunityIndex(general,strict,true);
    }
}
