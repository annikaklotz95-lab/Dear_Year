package de.dearyear.app;

import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

final class Store extends SQLiteOpenHelper {
    Store(Context c){super(c,"dearyear.db",null,2);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE decisions (k TEXT PRIMARY KEY, fingerprint TEXT NOT NULL, state INTEGER NOT NULL, date_override INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX fingerprints ON decisions(fingerprint)");
        createV2(db);
    }
    @Override public void onUpgrade(SQLiteDatabase d,int old,int now){if(old<2)createV2(d);}
    private void createV2(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS trips (id TEXT PRIMARY KEY, name TEXT NOT NULL, start INTEGER NOT NULL, end INTEGER NOT NULL, album TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_decisions (trip TEXT NOT NULL, k TEXT NOT NULL, fingerprint TEXT NOT NULL, state INTEGER NOT NULL, PRIMARY KEY(trip,k))");
        db.execSQL("CREATE INDEX IF NOT EXISTS trip_fingerprints ON trip_decisions(trip,fingerprint)");
        db.execSQL("CREATE TABLE IF NOT EXISTS exports (album TEXT NOT NULL, k TEXT NOT NULL, uri TEXT NOT NULL, name TEXT NOT NULL, size INTEGER NOT NULL, PRIMARY KEY(album,k))");
    }
    List<Trip> trips(){
        List<Trip> out=new ArrayList<>();
        try(Cursor c=getReadableDatabase().query("trips",null,null,null,null,null,"start DESC")){
            while(c.moveToNext())out.add(new Trip(c.getString(0),c.getString(1),c.getLong(2),c.getLong(3),c.getString(4)));
        }return out;
    }
    void saveTrip(Trip t){
        ContentValues v=new ContentValues();v.put("id",t.id);v.put("name",t.name);v.put("start",t.start);v.put("end",t.end);v.put("album",t.album);
        getWritableDatabase().insertWithOnConflict("trips",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    void deleteTrip(String id){
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();
        try{d.delete("trip_decisions","trip=?",new String[]{id});d.delete("trips","id=?",new String[]{id});d.setTransactionSuccessful();}finally{d.endTransaction();}
    }
    Map<String,Entry> tripEntries(String id){
        Map<String,Entry> out=new HashMap<>();
        try(Cursor c=getReadableDatabase().query("trip_decisions",new String[]{"k","fingerprint","state"},"trip=?",new String[]{id},null,null,null)){
            while(c.moveToNext()){Entry e=new Entry(c.getString(0),c.getString(1),c.getInt(2),0);out.put(e.key,e);}
        }return out;
    }
    void saveTripDecision(String id,Photo p,int state){writeTrip(id,p.key,p.fingerprint,state);}
    private void writeTrip(String id,String k,String f,int state){
        ContentValues v=new ContentValues();v.put("trip",id);v.put("k",k);v.put("fingerprint",f);v.put("state",state);
        getWritableDatabase().insertWithOnConflict("trip_decisions",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    static final class ExportEntry {
        final String key,uri,name; final long size;
        ExportEntry(String k,String u,String n,long s){key=k;uri=u;name=n;size=s;}
    }
    Map<String,ExportEntry> exports(String album){
        Map<String,ExportEntry> out=new HashMap<>();
        try(Cursor c=getReadableDatabase().query("exports",new String[]{"k","uri","name","size"},"album=?",new String[]{album},null,null,null)){
            while(c.moveToNext()){ExportEntry e=new ExportEntry(c.getString(0),c.getString(1),c.getString(2),c.getLong(3));out.put(e.key,e);}
        }return out;
    }
    void saveExport(String album,String key,String uri,String name,long size){
        ContentValues v=new ContentValues();v.put("album",album);v.put("k",key);v.put("uri",uri);v.put("name",name);v.put("size",size);
        getWritableDatabase().insertWithOnConflict("exports",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    void forgetExport(String album,String key){getWritableDatabase().delete("exports","album=? AND k=?",new String[]{album,key});}

    static final class Entry {
        final String key, fingerprint; final int state; final long override;
        Entry(String k,String f,int s,long o){key=k;fingerprint=f;state=s;override=o;}
    }
    Map<String,Entry> entries(){
        Map<String,Entry> out=new HashMap<>();
        try(Cursor c=getReadableDatabase().query("decisions",null,null,null,null,null,null)){
            while(c.moveToNext()){
                Entry e=new Entry(c.getString(0),c.getString(1),c.getInt(2),c.getLong(3));out.put(e.key,e);
            }
        } return out;
    }
    void save(Photo p){write(p.key,p.fingerprint,p.decision,p.override);}
    void write(String key,String f,int s,long date){
        ContentValues v=new ContentValues();v.put("k",key);v.put("fingerprint",f);v.put("state",s);v.put("date_override",date);
        getWritableDatabase().insertWithOnConflict("decisions",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    JSONObject backup()throws Exception{
        JSONObject root=new JSONObject();root.put("format","DearYear");root.put("version",2);JSONArray a=new JSONArray();
        for(Entry e:entries().values()){
            JSONObject j=new JSONObject();j.put("key",e.key);j.put("fingerprint",e.fingerprint);j.put("decision",e.state);j.put("dateOverride",e.override);a.put(j);
        }
        root.put("decisions",a);
        JSONArray ts=new JSONArray();
        for(Trip t:trips()){
            JSONObject j=new JSONObject();j.put("id",t.id);j.put("name",t.name);j.put("start",t.start);j.put("end",t.end);j.put("album",t.album);
            JSONArray ds=new JSONArray();for(Entry e:tripEntries(t.id).values()){
                JSONObject d=new JSONObject();d.put("key",e.key);d.put("fingerprint",e.fingerprint);d.put("decision",e.state);ds.put(d);
            }j.put("decisions",ds);ts.put(j);
        }
        root.put("trips",ts);return root;
    }
    // Restores exact keys first, then unique content-metadata matches. Does not overwrite unrelated records.
    int restore(JSONObject json,List<Photo> photos)throws Exception{
        if(!"DearYear".equals(json.optString("format"))||(json.optInt("version")!=1&&json.optInt("version")!=2))throw new IllegalArgumentException("Unbekanntes Sicherungsformat.");
        JSONArray a=json.getJSONArray("decisions"); if(a.length()>200000)throw new IllegalArgumentException("Sicherung zu groß.");
        Map<String,Photo> byKey=new HashMap<>();Map<String,List<Photo>> byFinger=new HashMap<>();
        for(Photo p:photos){byKey.put(p.key,p);byFinger.computeIfAbsent(p.fingerprint,x->new ArrayList<>()).add(p);}
        Map<String,Integer> counts=new HashMap<>();
        for(int i=0;i<a.length();i++)counts.merge(a.getJSONObject(i).getString("fingerprint"),1,Integer::sum);
        Map<String,Entry> prior=entries();
        SQLiteDatabase db=getWritableDatabase();int matched=0;db.beginTransaction();
        try{
            for(int i=0;i<a.length();i++){
                JSONObject j=a.getJSONObject(i);String k=j.getString("key"), f=j.getString("fingerprint");int s=j.getInt("decision");long d=j.optLong("dateOverride",0);
                if(!k.matches("[0-9a-f]{64}")||!f.matches("[0-9a-f]{64}")||s<0||s>3||d<0)throw new IllegalArgumentException("Ungültige Sicherung.");
                Photo p=byKey.get(k);
                if(p!=null&&!p.fingerprint.equals(f))p=null;
                if(p==null&&counts.get(f)==1){List<Photo> candidates=byFinger.get(f);if(candidates!=null&&candidates.size()==1)p=candidates.get(0);}
                if(p!=null){write(p.key,p.fingerprint,s,d);matched++;}
                else if(!prior.containsKey(k)){write(k,f,s,d);}
            }
            JSONArray ts=json.optJSONArray("trips");
            if(ts!=null){
                if(ts.length()>2000)throw new IllegalArgumentException("Zu viele Reisen.");
                for(int i=0;i<ts.length();i++){
                    JSONObject t=ts.getJSONObject(i);String id=t.getString("id"),name=t.getString("name"),album=t.getString("album");long start=t.getLong("start"),end=t.getLong("end");
                    if(!id.matches("[0-9a-f-]{36}")||name.isEmpty()||name.length()>100||!album.startsWith("Dear Year - ")||album.length()>125||album.contains("/")||album.contains("\\")||start<0||end<=start)throw new IllegalArgumentException("Ungültiges Reisebuch.");
                    saveTrip(new Trip(id,name,start,end,album));
                    JSONArray ds=t.getJSONArray("decisions"); if(ds.length()>200000)throw new IllegalArgumentException("Zu viele Entscheidungen.");
                    Map<String,Integer> tc=new HashMap<>();for(int k=0;k<ds.length();k++)tc.merge(ds.getJSONObject(k).getString("fingerprint"),1,Integer::sum);
                    for(int k=0;k<ds.length();k++){
                        JSONObject j=ds.getJSONObject(k);String key=j.getString("key"),f=j.getString("fingerprint");int state=j.getInt("decision");
                        if(!key.matches("[0-9a-f]{64}")||!f.matches("[0-9a-f]{64}")||state<0||state>3)throw new IllegalArgumentException("Ungültige Reiseauswahl.");
                        Photo p=byKey.get(key);
                        if(p!=null&&!p.fingerprint.equals(f))p=null;
                        if(p==null&&tc.get(f)==1){List<Photo> candidates=byFinger.get(f);if(candidates!=null&&candidates.size()==1)p=candidates.get(0);}
                        writeTrip(id,p==null?key:p.key,f,state);if(p!=null)matched++;
                    }
                }
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return matched;
    }
}
