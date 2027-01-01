package de.dearyear.app;

import android.net.Uri;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Calendar;
import java.util.Locale;

final class Photo {
    final Uri uri;
    final String name, folder, mime, fingerprint, key;
    final long taken, size;
    final int width, height;
    long override;
    int decision; // 0 open, 1 keep, 2 favorite, 3 reject
    Photo(Uri uri, String name, String folder, String mime, long taken, long size, int width, int height) {
        this.uri=uri; this.name=name; this.folder=folder; this.mime=mime;
        this.taken=taken; this.size=size; this.width=width; this.height=height;
        fingerprint=digest(name+"\n"+size+"\n"+taken+"\n"+width+"x"+height);
        key=digest(uri.toString()+"\n"+fingerprint);
    }
    long date(){return override>0?override:taken;}
    int year(){Calendar c=Calendar.getInstance();c.setTimeInMillis(date());return c.get(Calendar.YEAR);}
    int month(){Calendar c=Calendar.getInstance();c.setTimeInMillis(date());return c.get(Calendar.MONTH)+1;}
    boolean selected(){return decision==1||decision==2;}
    static String digest(String s){
        try {
            byte[] d=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder b=new StringBuilder();for(byte v:d)b.append(String.format(Locale.ROOT,"%02x",v & 255));return b.toString();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
