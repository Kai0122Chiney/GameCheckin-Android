package com.local.gamecheckin;
import android.graphics.Bitmap;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Exact-pixel reuse only; never skips a screenshot or stores lossy evidence. */
final class EvidencePng {
    static boolean save(Bitmap image,Frame previous,File target)throws IOException{
        boolean complete=false;
        try{
            if(previous!=null&&previous.image!=null&&!previous.image.isRecycled()&&previous.evidence!=null&&image.sameAs(previous.image)){
                File source=new File(previous.evidence);
                if(source.isFile()&&source.getCanonicalFile().getParentFile().equals(target.getCanonicalFile().getParentFile())){
                    try{Files.copy(source.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING);complete=true;return true;}catch(IOException unavailable){/* Save the current pixels below. */}
                }
            }
            try(FileOutputStream out=new FileOutputStream(target)){if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("无法保存页面截图");}
            complete=true;return false;
        }finally{if(!complete)target.delete();}
    }
}
