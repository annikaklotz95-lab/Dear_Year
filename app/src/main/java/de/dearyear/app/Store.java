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
    Store(Context c){super(c,"dearyear.db",null,1);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE decisions (k TEXT PRIMARY KEY, fingerprint TEXT NOT NULL, state INTEGER NOT NULL, date_override INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX fingerprints ON decisions(fingerprint)");
    }
    @Override public void onUpgrade(SQLiteDatabase d,int old,int now){}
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
        JSONObject root=new JSONObject();root.put("format","DearYear");root.put("version",1);JSONArray a=new JSONArray();
        for(Entry e:entries().values()){
            JSONObject j=new JSONObject();j.put("key",e.key);j.put("fingerprint",e.fingerprint);j.put("decision",e.state);j.put("dateOverride",e.override);a.put(j);
        }
        root.put("decisions",a);return root;
    }
    // Restores exact keys first, then unique content-metadata matches. Does not overwrite unrelated records.
    int restore(JSONObject json,List<Photo> photos)throws Exception{
        if(!"DearYear".equals(json.optString("format"))||json.optInt("version")!=1)throw new IllegalArgumentException("Unbekanntes Sicherungsformat.");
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
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return matched;
    }
}
