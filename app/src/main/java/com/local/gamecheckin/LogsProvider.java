package com.local.gamecheckin;
import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Only explicitly shared read-only ZIPs are exposed, never the private runs. */
public class LogsProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    private File file(Uri uri)throws FileNotFoundException{
        try{if(!uri.getAuthority().equals(getContext().getPackageName()+".logs")||uri.getPathSegments().size()!=2||!uri.getPathSegments().get(0).equals("exports"))throw new IOException("Invalid URI");String name=uri.getLastPathSegment();if(name==null||!name.matches("checkin-diagnostics-\\d{8}-\\d{6}-[a-f0-9]{6}\\.zip"))throw new IOException("Invalid name");File base=new File(getContext().getCacheDir(),"exports").getCanonicalFile();File value=new File(base,name).getCanonicalFile();if(!base.equals(value.getParentFile())||!value.isFile())throw new IOException("Not found");return value;}catch(Exception e){throw new FileNotFoundException("Diagnostic archive unavailable");}
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException("Read only");return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY);}
    @Override public String getType(Uri uri){return "application/zip";}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){try{File f=file(uri);MatrixCursor c=new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE});c.addRow(new Object[]{f.getName(),f.length()});return c;}catch(FileNotFoundException e){return null;}}
    @Override public Uri insert(Uri uri,ContentValues value){throw new UnsupportedOperationException("Read only");}
    @Override public int update(Uri uri,ContentValues value,String selection,String[] args){throw new UnsupportedOperationException("Read only");}
    @Override public int delete(Uri uri,String selection,String[] args){throw new UnsupportedOperationException("Read only");}
}
