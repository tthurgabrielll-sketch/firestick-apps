package com.firetv.internet;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import java.io.*;

public final class UpdateProvider extends ContentProvider{
    public boolean onCreate(){return true;}
    private File target(Uri u){if(!"/Internet.apk".equals(u.getPath()))throw new SecurityException("Arquivo não autorizado");return new File(getContext().getFilesDir(),"updates/Internet.apk");}
    public String getType(Uri u){target(u);return "application/vnd.android.package-archive";}
    public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new SecurityException("Somente leitura");return ParcelFileDescriptor.open(target(u),ParcelFileDescriptor.MODE_READ_ONLY);}
    public Cursor query(Uri u,String[] p,String s,String[] a,String sort){
        File f=target(u);String[] cols=p==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:p;
        MatrixCursor c=new MatrixCursor(cols);Object[] values=new Object[cols.length];for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))values[i]="Internet.apk";if(OpenableColumns.SIZE.equals(cols[i]))values[i]=f.length();}c.addRow(values);return c;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
