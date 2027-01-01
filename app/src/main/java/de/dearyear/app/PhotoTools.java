package de.dearyear.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Size;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class PhotoTools {
    private PhotoTools(){}
    static List<Photo> scan(Context context) {
        ContentResolver r=context.getContentResolver();
        Uri collection=MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL);
        String[] cols={"_id","_display_name","bucket_display_name","relative_path","mime_type","datetaken","date_added","_size","width","height","volume_name"};
        ArrayList<Photo> out=new ArrayList<>();
        String selection=android.os.Build.VERSION.SDK_INT>=30?"is_pending=0 AND is_trashed=0":"is_pending=0";
        try(Cursor c=r.query(collection,cols,selection,null,"datetaken DESC")){
            if(c==null)return out;
            while(c.moveToNext()){
                String name=c.getString(1), bucket=c.getString(2), path=c.getString(3), mime=c.getString(4), volume=c.getString(10);
                if(name==null)name="Foto";
                if(path!=null&&path.toLowerCase(Locale.ROOT).startsWith("pictures/dear year"))continue;
                // Relative path distinguishes equally named albums and excludes the app's export folders.
                String folder=path!=null&&!path.isEmpty()?path:(bucket==null?"Sonstige":bucket);
                long date=c.getLong(5);if(date<=0)date=c.getLong(6)*1000L;
                if(date<=0)date=1;
                Uri base=volume==null?collection:MediaStore.Images.Media.getContentUri(volume);
                Uri uri=android.content.ContentUris.withAppendedId(base,c.getLong(0));
                out.add(new Photo(uri,name,folder,mime==null?"image/jpeg":mime,date,c.getLong(7),c.getInt(8),c.getInt(9)));
            }
        }
        out.sort(Comparator.comparingLong(Photo::date).reversed());return out;
    }
    static Bitmap thumbnail(Context c,Photo p,int pixels)throws IOException{
        return c.getContentResolver().loadThumbnail(p.uri,new Size(pixels,pixels),null);
    }
    static final class Analysis {
        long hash; double quality; boolean valid;
    }
    static Analysis analyze(Context c,Photo p){
        Analysis a=new Analysis();Bitmap src=null, tiny=null, small=null;
        try{
            src=thumbnail(c,p,96);tiny=Bitmap.createScaledBitmap(src,9,8,true);
            long h=0;int bit=0;
            for(int y=0;y<8;y++)for(int x=0;x<8;x++,bit++)if(luma(tiny.getPixel(x,y))>luma(tiny.getPixel(x+1,y)))h|=(1L<<bit);
            small=Bitmap.createScaledBitmap(src,48,48,true);double sum=0,squares=0,light=0;int count=0;
            for(int y=1;y<47;y++)for(int x=1;x<47;x++){
                double v=luma(small.getPixel(x,y)),lap=4*v-luma(small.getPixel(x-1,y))-luma(small.getPixel(x+1,y))-luma(small.getPixel(x,y-1))-luma(small.getPixel(x,y+1));
                sum+=lap;squares+=lap*lap;light+=v;count++;
            }
            double sharp=Math.max(0,squares/count-Math.pow(sum/count,2));
            double exposure=1-Math.min(1,Math.abs(light/count-127)/127);
            a.hash=h;a.valid=true;a.quality=Math.log1p(sharp)*2+exposure*3+Math.log1p(Math.max(0,(long)p.width*p.height)/1000000.0);
        }catch(Exception ignored){}finally{
            if(tiny!=null&&tiny!=src)tiny.recycle();if(small!=null&&small!=src)small.recycle();if(src!=null)src.recycle();
        }return a;
    }
    private static double luma(int p){return ((p>>16)&255)*.299+((p>>8)&255)*.587+(p&255)*.114;}
    static final class Group {
        final ArrayList<Photo> photos=new ArrayList<>();
        Photo best; Analysis analysis; Group(Photo p,Analysis a){best=p;analysis=a;photos.add(p);}
    }
    // Groups only close-in-time images with similar 64-bit perceptual hashes. Uncertain matches remain separate.
    static List<Group> groups(Context c,List<Photo> photos){
        ArrayList<Photo> sorted=new ArrayList<>(photos);sorted.sort(Comparator.comparingLong(Photo::date));
        ArrayList<Group> groups=new ArrayList<>();
        for(Photo p:sorted){
            Analysis a=analyze(c,p);Group matched=null;
            for(int i=groups.size()-1;i>=Math.max(0,groups.size()-16);i--){
                Group g=groups.get(i);
                if(p.date()-g.photos.get(0).date()>120000L)break;
                if(a.valid&&g.analysis.valid&&Long.bitCount(a.hash^g.analysis.hash)<=7){matched=g;break;}
            }
            if(matched==null)groups.add(new Group(p,a));
            else {matched.photos.add(p);if(a.quality>matched.analysis.quality){matched.best=p;matched.analysis=a;}}
        }
        return groups;
    }
    static Uri exportPhoto(Context c,Photo p,String directory,int index)throws Exception{
        ContentResolver r=c.getContentResolver();
        String safe=p.name.replaceAll("[/\\\\:*?\"<>|]","_");
        String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date(p.date()));
        ContentValues v=new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME,String.format(Locale.ROOT,"%05d_%s_%s",index,stamp,safe));
        v.put(MediaStore.MediaColumns.MIME_TYPE,p.mime);v.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/"+directory);
        v.put(MediaStore.MediaColumns.IS_PENDING,1);v.put(MediaStore.Images.ImageColumns.DATE_TAKEN,p.date());
        Uri out=r.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);
        if(out==null)throw new IOException("Kein Album erstellt.");
        try{
            try(InputStream in=r.openInputStream(p.uri);OutputStream os=r.openOutputStream(out)){
                if(in==null||os==null)throw new IOException("Datei nicht lesbar.");copy(in,os);
            }
            v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);r.update(out,v,null,null);return out;
        }catch(Exception e){r.delete(out,null,null);throw e;}
    }
    static Uri saveDownload(Context c,String name,String mime,byte[] content)throws Exception{
        ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.MIME_TYPE,mime);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Dear Year");
        v.put(MediaStore.MediaColumns.IS_PENDING,1);
        ContentResolver r=c.getContentResolver();Uri uri=r.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);
        if(uri==null)throw new IOException("Datei konnte nicht angelegt werden.");
        try{
            try(OutputStream os=r.openOutputStream(uri)){if(os==null)throw new IOException("Datei nicht beschreibbar");os.write(content);}
            v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);r.update(uri,v,null,null);return uri;
        }catch(Exception e){r.delete(uri,null,null);throw e;}
    }
    static void copy(InputStream in,OutputStream out)throws IOException{
        byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
    }
}
