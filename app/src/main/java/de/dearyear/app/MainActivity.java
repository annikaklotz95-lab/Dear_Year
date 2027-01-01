package de.dearyear.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private static final int BG=0xff202120, PANEL=0xff2a2b29, PANEL2=0xff343632, GOLD=0xffdbc08b, TEXT=0xfff0e9dc, MUTED=0xffb5b2a9, LINE=0xff464840, BLACK=0xff141514;
    private static final String[] MONTHS={"Alle Monate","Januar","Februar","März","April","Mai","Juni","Juli","August","September","Oktober","November","Dezember"};
    private final ExecutorService work=Executors.newSingleThreadExecutor(), images=Executors.newFixedThreadPool(3);
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(24*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    private final ArrayList<Photo> photos=new ArrayList<>();
    private final ArrayDeque<Undo> history=new ArrayDeque<>();
    private Store store; private SharedPreferences prefs;
    private LinearLayout root,body,nav; private int screen=0,year=Calendar.getInstance().get(Calendar.YEAR),month=0;
    private int reviewFilter=0; // 0 pending, 1 all, 2 rejected
    private List<Photo> queue=new ArrayList<>();private Photo current;
    private List<PhotoTools.Group> smartGroups=null;
    private Set<String> smartHandled=new HashSet<>();
    private boolean smart=false, loading=false, initial=true, busy=false; private int sessionCount=0,sessionLimit=25;
    private Photo resumePhoto; private boolean resumedOnce=false;
    private static final class Undo {final Photo p; final int before;final boolean wasSmart;Undo(Photo p,int s,boolean smart){this.p=p;before=s;wasSmart=smart;}}

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        store=new Store(this);prefs=getSharedPreferences("settings",MODE_PRIVATE);
        year=prefs.getInt("lastYear",year);sessionLimit=prefs.getInt("sessionLimit",25);
        if(b!=null){screen=b.getInt("screen");year=b.getInt("year",year);month=b.getInt("month");reviewFilter=b.getInt("reviewFilter");}
        handleIntent(getIntent());ReminderReceiver.channel(this);ReminderReceiver.schedule(this);render();
        if(hasMedia())scan();
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleIntent(i);if(hasMedia())scan();else render();}
    private void handleIntent(Intent i){
        if(i!=null&&i.hasExtra("reviewYear")){year=i.getIntExtra("reviewYear",year);month=i.getIntExtra("reviewMonth",0);screen=1;reviewFilter=0;resetSmart();i.removeExtra("reviewYear");}
    }
    @Override protected void onResume(){super.onResume();if(resumedOnce&&hasMedia()&&!loading&&!busy)scan();else if(!hasMedia()&&!photos.isEmpty()){photos.clear();cache.evictAll();render();}resumedOnce=true;}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("screen",screen);b.putInt("year",year);b.putInt("month",month);b.putInt("reviewFilter",reviewFilter);}
    @Override protected void onDestroy(){super.onDestroy();images.shutdownNow();work.shutdown();}
    @Override public void onBackPressed(){if(screen!=0){screen=0;resetSmart();render();}else super.onBackPressed();}
    private boolean hasMedia(){
        if(Build.VERSION.SDK_INT>=33)return checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES)==PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT>=34&&checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)==PackageManager.PERMISSION_GRANTED);
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED;
    }
    private void askMedia(){
        if(Build.VERSION.SDK_INT>=34)requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED},101);
        else if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES},101);
        else requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},101);
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){super.onRequestPermissionsResult(code,p,result);
        if(code==101){if(hasMedia())scan();else render();}
        if(code==102){boolean allowed=Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;
            prefs.edit().putBoolean("reminder",allowed).apply();ReminderReceiver.schedule(this);render();}
    }
    private void scan(){
        if(loading||busy)return;loading=true;render();
        work.execute(()->{
            try{
                List<Photo> result=PhotoTools.scan(this);
                Map<String,Store.Entry> records=store.entries();
                Map<String,List<Store.Entry>> byFingerprint=new HashMap<>();
                Map<String,Integer> counts=new HashMap<>();
                for(Store.Entry e:records.values())byFingerprint.computeIfAbsent(e.fingerprint,x->new ArrayList<>()).add(e);
                for(Photo p:result)counts.merge(p.fingerprint,1,Integer::sum);
                for(Photo p:result){
                    Store.Entry e=records.get(p.key);
                    if(e==null&&counts.get(p.fingerprint)==1){List<Store.Entry> list=byFingerprint.get(p.fingerprint);if(list!=null&&list.size()==1)e=list.get(0);}
                    if(e!=null){p.decision=e.state;p.override=e.override;}
                }
                result.sort(Comparator.comparingLong(Photo::date).reversed());
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;loading=false;photos.clear();photos.addAll(result);
                    history.clear();resetSmart();
                    if(!prefs.getBoolean("foldersConfigured",false)&&!result.isEmpty()){initial=false;render();folderDialog(true);return;}
                    if(initial&&screen==0&&!years().isEmpty()&&!years().contains(year))year=years().first();
                    initial=false;render();
                });
            }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;loading=false;render();message("Fotos konnten nicht gelesen werden.","Prüfe die Fotoberechtigung und versuche es erneut.");});}
        });
    }
    private boolean defaultFolder(String f){
        String n=f.toLowerCase(Locale.ROOT);
        return n.equals("camera")||n.equals("kamera")||n.equals("dcim")||n.equals("dcim/camera/")||n.equals("dcim/kamera/");
    }
    private boolean included(Photo p){return prefs.getStringSet("folders",Collections.emptySet()).contains(p.folder);}
    private ArrayList<Photo> yearPhotos(int y,int m){
        ArrayList<Photo> out=new ArrayList<>();for(Photo p:photos)if(included(p)&&p.year()==y&&(m==0||p.month()==m))out.add(p);return out;
    }
    private TreeSet<Integer> years(){TreeSet<Integer> y=new TreeSet<>(Comparator.reverseOrder());for(Photo p:photos)if(included(p))y.add(p.year());return y;}
    private String date(Photo p){return new SimpleDateFormat("d. MMMM yyyy",Locale.GERMANY).format(new Date(p.date()));}
    private void resetSmart(){smart=false;smartGroups=null;smartHandled.clear();current=null;resumePhoto=null;sessionCount=0;}
    private void moveTo(int next){if(loading||busy)return;if(next!=screen){screen=next;resetSmart();render();}}
    private void chooseYear(int y, int m,int dest){year=y;month=m;screen=dest;prefs.edit().putInt("lastYear",year).apply();resetSmart();render();}
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable outlined(int color,float radius,int stroke){GradientDrawable d=shape(color,radius);d.setStroke(dp(1),stroke);return d;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String s,float size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);return v;}
    private TextView title(String s,float size){TextView t=text(s,size,TEXT);t.setTypeface(Typeface.create("serif",Typeface.ITALIC));return t;}
    private void add(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private void gap(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(-1,dp(h)));}
    private void rule(LinearLayout p){View v=new View(this);v.setBackgroundColor(LINE);p.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void pad(View v,int n){v.setPadding(dp(n),dp(n),dp(n),dp(n));}
    private TextView button(String s,boolean primary,Runnable action){
        TextView t=text(s,14,primary?BLACK:TEXT);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setGravity(Gravity.CENTER);t.setPadding(dp(13),dp(10),dp(13),dp(10));
        t.setMinHeight(dp(48));t.setBackground(primary?shape(GOLD,12):outlined(PANEL,12,LINE));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;
    }
    private void weighted(LinearLayout p,View v,float weight){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,weight);lp.setMargins(dp(3),0,dp(3),0);p.addView(v,lp);}
    private LinearLayout scrollBody(){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setClipToPadding(false);sc.setVerticalScrollBarEnabled(false);
        body.addView(sc,new LinearLayout.LayoutParams(-1,0,1));LinearLayout l=col();l.setPadding(dp(18),dp(8),dp(18),dp(20));sc.addView(l);return l;
    }
    private void render(){
        if(isFinishing()||isDestroyed())return;
        root=col();root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(in.left,in.top,in.right,in.bottom);return i;});
        setContentView(root);root.requestApplyInsets();
        LinearLayout header=row();header.setPadding(dp(18),dp(10),dp(14),dp(8));TextView logo=title("Dear Year",31);logo.setTextColor(GOLD);
        header.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
        TextView set=button("⚙",false,this::settings);set.setTextSize(20);set.setContentDescription("Einstellungen");header.addView(set,new LinearLayout.LayoutParams(dp(48),dp(46)));add(root,header);
        body=col();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));nav=row();nav.setPadding(dp(10),dp(7),dp(10),dp(6));rule(root);add(root,nav);
        if(!hasMedia()){permissionView();}
        else if(loading&&photos.isEmpty()){LinearLayout p=scrollBody();gap(p,30);add(p,title("Deine Erinnerungen",26));gap(p,10);ProgressBar progress=new ProgressBar(this);p.addView(progress,new LinearLayout.LayoutParams(dp(34),dp(34)));gap(p,10);add(p,text("Die lokale Galerie wird gelesen …",15,MUTED));}
        else if(screen==0)library();
        else if(screen==1)review();
        else book();
        navItem("▣","Jahre",0);navItem("▧","Auswahl",1);navItem("▤","Fotobuch",2);
    }
    private void navItem(String icon,String label,int value){
        LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(0,dp(5),0,dp(5));TextView glyph=text(icon,22,screen==value?GOLD:MUTED);glyph.setGravity(Gravity.CENTER);add(l,glyph);TextView t=text(label,12,screen==value?GOLD:MUTED);t.setGravity(Gravity.CENTER);add(l,t);l.setContentDescription(label);l.setOnClickListener(v->moveTo(value));l.setFocusable(true);nav.addView(l,new LinearLayout.LayoutParams(0,dp(59),1));
    }
    private void permissionView(){
        LinearLayout p=scrollBody();gap(p,40);add(p,title("Deine Jahre. Deine Bilder.",29));gap(p,15);
        add(p,text("Dear Year liest ausschließlich die Fotos, die du freigibst. Wähle anschließend die gewünschten Ordner. Es werden keine Bilder hochgeladen, verändert oder gelöscht.",17,MUTED));gap(p,24);
        add(p,button("Fotogalerie freigeben",true,this::askMedia));gap(p,10);add(p,button("Android-Einstellungen öffnen",false,()->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))));
        gap(p,22);add(p,text("Lokal · ohne Konto · ohne Internet",14,GOLD));
    }
    private void folderDialog(boolean first){
        if(photos.isEmpty()){message("Keine Fotos gefunden","Erlaube den Zugriff auf lokale Fotos oder importiere sie zunächst in deine Handygalerie.");return;}
        TreeSet<String> set=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);for(Photo p:photos)set.add(p.folder);
        String[] f=set.toArray(new String[0]);boolean[] checked=new boolean[f.length];Set<String> current=prefs.getStringSet("folders",Collections.emptySet());
        for(int i=0;i<f.length;i++)checked[i]=first?defaultFolder(f[i]):current.contains(f[i]);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Ordner für Dear Year").setMultiChoiceItems(f,checked,(dialog,which,on)->checked[which]=on)
            .setPositiveButton("Übernehmen",(dialog,which)->{
                Set<String> chosen=new HashSet<>();for(int i=0;i<f.length;i++)if(checked[i])chosen.add(f[i]);
                prefs.edit().putStringSet("folders",chosen).putBoolean("foldersConfigured",true).apply();
                if(!years().isEmpty()&&!years().contains(year))year=years().first();
                resetSmart();render();
            }).setNegativeButton("Später",null).create();d.show();
    }
    private void library(){
        LinearLayout p=scrollBody();add(p,title("Deine Jahresbücher",27));gap(p,8);
        if(loading)add(p,text("Galerie wird aktualisiert …",12,MUTED));
        if(years().isEmpty()){gap(p,20);add(p,text("Noch keine Fotos in ausgewählten Ordnern.",16,MUTED));gap(p,14);add(p,button("Ordner auswählen",true,()->folderDialog(!prefs.getBoolean("foldersConfigured",false))));return;}
        ArrayList<Integer> ys=new ArrayList<>(years());for(int i=0;i<ys.size();i+=2){
            LinearLayout r=row();r.setGravity(Gravity.TOP);
            for(int j=i;j<Math.min(ys.size(),i+2);j++){int y=ys.get(j);ArrayList<Photo> list=yearPhotos(y,0);
                LinearLayout tile=yearTile(y,list);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(6),dp(4),dp(12));r.addView(tile,lp);}
            if(i+1==ys.size())r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));add(p,r);
        }
        gap(p,7);add(p,button("Galerie aktualisieren",false,this::scan));
    }
    private LinearLayout yearTile(int y,List<Photo> list){
        LinearLayout tile=col();tile.setBackground(outlined(PANEL,12,LINE));tile.setClipToOutline(true);
        FrameLayout cover=new FrameLayout(this);cover.setBackgroundColor(0xff333630);
        Photo image=null;for(Photo p:list)if(p.decision==2){image=p;break;}if(image==null)for(Photo p:list)if(p.selected()){image=p;break;}if(image==null&&!list.isEmpty())image=list.get(0);
        if(image!=null){ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.addView(iv,new FrameLayout.LayoutParams(-1,-1));load(iv,image,450);}
        View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00000000,0x99000000}));cover.addView(shade,new FrameLayout.LayoutParams(-1,-1));
        TextView label=title(String.valueOf(y),34);label.setTextColor(0xffffffff);label.setPadding(dp(12),0,0,dp(10));FrameLayout.LayoutParams ylp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);cover.addView(label,ylp);
        tile.addView(cover,new LinearLayout.LayoutParams(-1,dp(190)));LinearLayout info=col();pad(info,10);
        int selected=0,done=0;for(Photo p:list){if(p.selected())selected++;if(p.decision!=0)done++;}
        add(info,text(selected+" ausgewählt",14,TEXT));gap(info,5);progress(info,done,list.size());gap(info,5);add(info,text(done+" / "+list.size()+" gesichtet",11,MUTED));add(tile,info);
        tile.setOnClickListener(v->chooseYear(y,0,1));tile.setFocusable(true);return tile;
    }
    private void progress(LinearLayout l,int n,int total){
        ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);pb.setMax(Math.max(1,total));pb.setProgress(n);pb.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(LINE));l.addView(pb,new LinearLayout.LayoutParams(-1,dp(5)));
    }
    private void load(ImageView iv,Photo photo,int pixels){
        String k=photo.key+":"+pixels;iv.setTag(k);Bitmap hit=cache.get(k);
        if(hit!=null){iv.setImageBitmap(hit);return;}iv.setBackgroundColor(PANEL2);
        if(images.isShutdown())return;
        images.execute(()->{try{Bitmap b=PhotoTools.thumbnail(this,photo,pixels);cache.put(k,b);runOnUiThread(()->{if(!isDestroyed()&&k.equals(iv.getTag()))iv.setImageBitmap(b);});}
        catch(Exception ex){runOnUiThread(()->{if(!isDestroyed()&&k.equals(iv.getTag()))iv.setContentDescription("Foto nicht verfügbar");});}});
    }
    private void yearMonthControls(LinearLayout p,boolean withMonth){
        LinearLayout bar=row();weighted(bar,button(String.valueOf(year)+" ▾",false,this::yearDialog),1);
        if(withMonth)weighted(bar,button(MONTHS[Math.max(0,Math.min(month,12))]+" ▾",false,this::monthDialog),1.6f);add(p,bar);
    }
    private void yearDialog(){
        ArrayList<Integer> list=new ArrayList<>(years());if(list.isEmpty()){message("Keine Jahresbücher","Wähle zuerst Fotoordner.");return;}
        String[] labels=new String[list.size()];for(int i=0;i<list.size();i++)labels[i]=String.valueOf(list.get(i));
        new AlertDialog.Builder(this).setTitle("Jahr auswählen").setItems(labels,(d,i)->chooseYear(list.get(i),0,screen)).show();
    }
    private void monthDialog(){
        String[] labels=new String[13];for(int i=0;i<=12;i++){List<Photo> l=yearPhotos(year,i);int open=0;for(Photo p:l)if(p.decision==0)open++;labels[i]=MONTHS[i]+" · "+open+" offen";}
        new AlertDialog.Builder(this).setTitle("Monat auswählen").setItems(labels,(d,i)->chooseYear(year,i,screen)).show();
    }
    private List<Photo> filtered(){
        List<Photo> out=new ArrayList<>();for(Photo p:yearPhotos(year,month)){
            if(reviewFilter==0&&p.decision!=0)continue;if(reviewFilter==2&&p.decision!=3)continue;
            out.add(p);
        }out.sort(Comparator.comparingLong(Photo::date));return out;
    }
    private void updateQueue(){
        queue=new ArrayList<>();
        if(smart&&smartGroups!=null){
            for(PhotoTools.Group g:smartGroups){Photo p=g.best;if(p.decision==0&&!smartHandled.contains(p.key))queue.add(p);}
        }else{
            for(Photo p:filtered())if(!smartHandled.contains(p.key))queue.add(p);
        }
        if(resumePhoto!=null&&queue.contains(resumePhoto)){current=resumePhoto;resumePhoto=null;}
        else if(current==null||!queue.contains(current))current=queue.isEmpty()?null:queue.get(0);
    }
    private void review(){
        LinearLayout p=col();p.setPadding(dp(15),0,dp(15),dp(8));body.addView(p,new LinearLayout.LayoutParams(-1,0,1));
        yearMonthControls(p,true);gap(p,8);
        List<Photo> all=yearPhotos(year,month);int done=0,selected=0;for(Photo ph:all){if(ph.decision!=0)done++;if(ph.selected())selected++;}
        LinearLayout stats=row();TextView count=text(done+" / "+all.size()+" gesichtet",13,MUTED);stats.addView(count,new LinearLayout.LayoutParams(0,-2,1));addRight(stats,text(selected+" im Buch",13,GOLD));add(p,stats);gap(p,5);progress(p,done,all.size());gap(p,5);
        LinearLayout controls=row();weighted(controls,button(smart?"Schnellrunde  ✓":reviewFilter==0?"Offene Fotos":reviewFilter==1?"Alle Fotos":"Abgelehnte",false,this::filterDialog),1);
        if(!smart)weighted(controls,button("✨ Schnellrunde",false,this::startSmart),1);else weighted(controls,button("Normale Auswahl",false,()->{resetSmart();render();}),1);add(p,controls);gap(p,6);
        updateQueue();
        if(loading||busy){TextView t=title(loading?"Galerie wird gelesen …":"Fotos werden verglichen …",22);t.setGravity(Gravity.CENTER);p.addView(t,new LinearLayout.LayoutParams(-1,0,1));return;}
        if(current==null||sessionCount>=sessionLimit){
            LinearLayout empty=col();empty.setGravity(Gravity.CENTER);p.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
            String headline=sessionCount>=sessionLimit?"Zeit für eine Pause.":queue.isEmpty()&&done<all.size()?"Runde beendet.":queue.isEmpty()?"Alles gesichtet.":"Bereit?";
            if(smart&&queue.isEmpty())headline="Schnellrunde beendet.";
            add(empty,title(headline,28));gap(empty,10);
            add(empty,text(smart&&queue.isEmpty()?"Ähnliche und ausgelassene Fotos bleiben in der normalen Auswahl verfügbar.":sessionCount>=sessionLimit?"Deine Entscheidungen sind gespeichert. Mache weiter, wann du möchtest.":"Wähle einen anderen Monat oder prüfe deine Auswahl.",15,MUTED));gap(empty,16);
            add(empty,button(sessionCount>=sessionLimit?"Runde fortsetzen":smart||(!smartHandled.isEmpty()&&reviewFilter==0&&queue.isEmpty())?"Offene erneut ansehen":"Zum Fotobuch",true,()->{if(sessionCount>=sessionLimit){sessionCount=0;render();}else if(smart||(!smartHandled.isEmpty()&&reviewFilter==0&&queue.isEmpty())){resetSmart();reviewFilter=0;render();}else moveTo(2);}));
            if(!history.isEmpty()){gap(empty,8);add(empty,button("Letzte Entscheidung rückgängig",false,this::undo));}return;
        }
        final Photo shown=current;LinearLayout meta=row();TextView d=text(date(shown),14,GOLD);meta.addView(d,new LinearLayout.LayoutParams(0,-2,1));TextView dateEdit=text("Datum ändern",12,MUTED);dateEdit.setPadding(dp(10),dp(9),dp(0),dp(9));dateEdit.setOnClickListener(v->editDate(shown));meta.addView(dateEdit);add(p,meta);
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(BLACK);frame.setClipToOutline(true);ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setContentDescription("Foto vom "+date(shown));frame.addView(image,new FrameLayout.LayoutParams(-1,-1));load(image,shown,1100);
        p.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
        TextView status=text(shown.decision==1?"✓ Ausgewählt":shown.decision==2?"★ Lieblingsfoto":shown.decision==3?"× Nicht im Buch":"",12,GOLD);
        if(shown.decision!=0){status.setBackground(shape(0xdd202120,8));pad(status,8);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);lp.setMargins(dp(7),dp(7),0,0);frame.addView(status,lp);}
        attachSwipe(image,shown);
        if(smart&&smartGroups!=null){PhotoTools.Group group=groupFor(shown);if(group!=null&&group.photos.size()>1){TextView similar=button(group.photos.size()+" ähnliche Bilder vergleichen",false,()->showGroup(group));add(p,similar);}}
        LinearLayout aux=row();weighted(aux,button("↶ Zurück",false,this::undo),1);weighted(aux,button("Später",false,()->{smartHandled.add(shown.key);current=null;render();}),1);weighted(aux,button("Vergrößern",false,()->preview(shown)),1);add(p,aux);gap(p,7);
        LinearLayout decisions=row();weighted(decisions,button("×  Nein",false,()->decide(shown,3)),1);weighted(decisions,button("☆  Liebling",false,()->decide(shown,2)),1);weighted(decisions,button("✓  Ja",true,()->decide(shown,1)),1);add(p,decisions);
        gap(p,5);TextView hint=text("← Nein     ↑ Liebling     Ja →",11,MUTED);hint.setGravity(Gravity.CENTER);add(p,hint);
    }
    private void addRight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-2,-2));}
    private void attachSwipe(ImageView image,Photo shown){
        final float[] start=new float[2];
        image.setOnTouchListener((v,e)->{switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:start[0]=e.getX();start[1]=e.getY();return true;
            case MotionEvent.ACTION_MOVE:
                float dx=e.getX()-start[0],dy=e.getY()-start[1];image.setTranslationX(dx*.38f);image.setTranslationY(Math.min(0,dy*.28f));image.setRotation(dx/45);image.setAlpha(Math.max(.65f,1-Math.abs(dx)/1700));return true;
            case MotionEvent.ACTION_UP:
                float x=e.getX()-start[0],y=e.getY()-start[1];image.setTranslationX(0);image.setTranslationY(0);image.setRotation(0);image.setAlpha(1);
                if(Math.abs(x)>dp(70)&&Math.abs(x)>Math.abs(y))decide(shown,x>0?1:3);
                else if(y<-dp(70)&&Math.abs(y)>Math.abs(x))decide(shown,2);
                else if(Math.abs(x)<dp(10)&&Math.abs(y)<dp(10))v.performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:image.setTranslationX(0);image.setTranslationY(0);image.setRotation(0);image.setAlpha(1);return true;
            default:return true;
        }});image.setOnClickListener(v->preview(shown));
    }
    private void decide(Photo p,int value){
        history.push(new Undo(p,p.decision,smart));p.decision=value;store.save(p);smartHandled.add(p.key);sessionCount++;current=null;render();
    }
    private void undo(){
        if(history.isEmpty()){Toast.makeText(this,"Noch keine Entscheidung zum Rückgängigmachen.",Toast.LENGTH_SHORT).show();return;}
        Undo u=history.pop();u.p.decision=u.before;store.save(u.p);smartHandled.remove(u.p.key);sessionCount=Math.max(0,sessionCount-1);
        if(smart!=u.wasSmart){resetSmart();smartHandled.remove(u.p.key);}resumePhoto=u.p;current=null;render();
    }
    private void editDate(Photo p){
        Calendar cal=Calendar.getInstance();cal.setTimeInMillis(p.date());
        DatePickerDialog dialog=new DatePickerDialog(this,(v,y,m,d)->{
            Calendar t=Calendar.getInstance();t.clear();t.set(y,m,d,12,0,0);p.override=t.getTimeInMillis();store.save(p);resetSmart();render();
        },cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH));
        dialog.setButton(DialogInterface.BUTTON_NEUTRAL,"Originaldatum", (d,w)->{p.override=0;store.save(p);resetSmart();render();});dialog.show();
    }
    private void filterDialog(){
        String[] filters={"Offene Fotos","Alle Fotos","Abgelehnte Fotos"};
        new AlertDialog.Builder(this).setTitle("Auswahlmodus").setSingleChoiceItems(filters,reviewFilter,(d,i)->{reviewFilter=i;resetSmart();d.dismiss();render();}).setNegativeButton("Abbrechen",null).show();
    }
    private void startSmart(){
        List<Photo> open=new ArrayList<>();for(Photo p:yearPhotos(year,month))if(p.decision==0)open.add(p);
        open.sort(Comparator.comparingLong(Photo::date));
        if(open.isEmpty()){Toast.makeText(this,"Keine offenen Fotos.",Toast.LENGTH_SHORT).show();return;}
        int limit=Math.min(open.size(),250);List<Photo> batch=new ArrayList<>(open.subList(0,limit));
        new AlertDialog.Builder(this).setTitle("Schnellrunde").setMessage("Dear Year vergleicht bis zu "+limit+" offene Fotos lokal und empfiehlt aus ähnlichen Aufnahmen jeweils eine. Andere Fotos bleiben offen. Es wird nichts gelöscht.")
            .setPositiveButton("Vergleichen",(d,w)->{
                busy=true;render();work.execute(()->{List<PhotoTools.Group> groups=PhotoTools.groups(this,batch);runOnUiThread(()->{if(isDestroyed())return;busy=false;resetSmart();smart=true;smartGroups=groups;render();});});
            }).setNegativeButton("Abbrechen",null).show();
    }
    private PhotoTools.Group groupFor(Photo p){if(smartGroups!=null)for(PhotoTools.Group g:smartGroups)if(g.best==p)return g;return null;}
    private void showGroup(PhotoTools.Group group){
        ScrollView scroll=new ScrollView(this);LinearLayout l=col();pad(l,12);scroll.addView(l);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Ähnliche Fotos").setView(scroll).setPositiveButton("Fertig",(d,w)->render()).create();
        for(Photo p:group.photos){ImageView v=new ImageView(this);v.setScaleType(ImageView.ScaleType.FIT_CENTER);l.addView(v,new LinearLayout.LayoutParams(-1,dp(170)));load(v,p,480);add(l,text(p==group.best?"Empfohlen":"Ähnliches Foto",13,GOLD));CheckBox selected=new CheckBox(this);selected.setText("Ins Fotobuch");selected.setTextColor(TEXT);selected.setChecked(p.selected());selected.setOnCheckedChangeListener((btn,on)->{history.push(new Undo(p,p.decision,smart));p.decision=on?1:0;store.save(p);});add(l,selected);gap(l,8);}
        dialog.setOnDismissListener(d->render());dialog.show();
    }
    private void preview(Photo p){
        final Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);LinearLayout l=col();l.setBackgroundColor(BLACK);TextView close=button("Schließen",false,dialog::dismiss);add(l,close);
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);l.addView(image,new LinearLayout.LayoutParams(-1,0,1));load(image,p,1600);TextView meta=text(date(p)+" · "+p.width+" × "+p.height,13,MUTED);pad(meta,12);add(l,meta);dialog.setContentView(l);dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);
        ScaleGestureDetector scale=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){float zoom=1f;@Override public boolean onScale(ScaleGestureDetector d){zoom=Math.max(1,Math.min(4,zoom*d.getScaleFactor()));image.setScaleX(zoom);image.setScaleY(zoom);return true;}});
        image.setOnTouchListener((v,e)->{scale.onTouchEvent(e);return true;});
    }
    private List<Photo> selected(){ArrayList<Photo> out=new ArrayList<>();for(Photo p:yearPhotos(year,0))if(p.selected())out.add(p);out.sort(Comparator.comparingLong(Photo::date));return out;}
    private void book(){
        LinearLayout p=scrollBody();yearMonthControls(p,false);gap(p,16);add(p,title("Dein Buch "+year,30));List<Photo> selected=selected();
        int favorites=0;for(Photo f:selected)if(f.decision==2)favorites++;
        add(p,text(selected.size()+" Erinnerungen · "+favorites+" Lieblingsbilder",14,GOLD));gap(p,14);
        if(selected.isEmpty()){add(p,text("Wähle Fotos aus, um dein Jahr zusammenzustellen.",16,MUTED));gap(p,10);add(p,button("Fotos auswählen",true,()->moveTo(1)));return;}
        add(p,button("Jahresalbum für Pixum exportieren",true,()->exportAlbum(selected)));gap(p,8);
        add(p,text("Lokale Originalkopien · keine Übertragung durch Dear Year",12,MUTED));gap(p,18);
        for(int m=1;m<=12;m++){List<Photo> list=new ArrayList<>();for(Photo ph:selected)if(ph.month()==m)list.add(ph);if(list.isEmpty())continue;
            add(p,title(MONTHS[m],24));gap(p,8);
            for(int i=0;i<list.size();){
                Photo a=list.get(i);
                if(a.decision==2){add(p,bookPhoto(a,220));gap(p,8);i++;continue;}
                LinearLayout r=row();r.setGravity(Gravity.TOP);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(155),1);lp.setMargins(0,0,dp(4),0);r.addView(bookPhoto(a,155),lp);i++;
                if(i<list.size()&&list.get(i).decision!=2){LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(0,dp(155),1);rlp.setMargins(dp(4),0,0,0);r.addView(bookPhoto(list.get(i),155),rlp);i++;}else r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
                add(p,r);gap(p,8);
            }gap(p,12);
        }
    }
    private FrameLayout bookPhoto(Photo ph,int height){
        FrameLayout f=new FrameLayout(this);f.setBackgroundColor(PANEL2);ImageView im=new ImageView(this);im.setScaleType(ImageView.ScaleType.CENTER_CROP);f.addView(im,new FrameLayout.LayoutParams(-1,dp(height)));load(im,ph,600);
        if(ph.decision==2){TextView t=text("★",18,GOLD);t.setBackground(shape(0xcc202120,20));pad(t,7);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);lp.setMargins(0,dp(5),dp(5),0);f.addView(t,lp);}
        f.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(date(ph)).setItems(new String[]{"Foto ansehen",ph.decision==2?"Normal auswählen":"Als Lieblingsbild markieren","Aus dem Buch entfernen","Datum korrigieren"},(d,i)->{
            if(i==0)preview(ph);else if(i==3)editDate(ph);else{history.push(new Undo(ph,ph.decision,false));ph.decision=i==1?(ph.decision==2?1:2):3;store.save(ph);render();}
        }).show());return f;
    }
    private void exportAlbum(List<Photo> list){
        if(busy||loading)return;long total=0;for(Photo p:list)total+=p.size;long mb=total/(1024*1024);
        new AlertDialog.Builder(this).setTitle("Jahresalbum exportieren").setMessage(list.size()+" Originalfotos (ca. "+mb+" MB) werden in einen neuen lokalen Galerieordner kopiert. Öffne anschließend Pixum und wähle diesen Ordner. Dear Year lädt nichts hoch. Ein anderer Galerie- oder Cloud-Dienst kann den Ordner nach seinen eigenen Einstellungen synchronisieren.")
            .setPositiveButton("Lokal exportieren",(d,w)->{
                busy=true;String folder="Dear Year "+year+" – "+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date());ProgressDialog progress=new ProgressDialog(this);progress.setTitle("Album wird erstellt");progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(list.size());progress.setCancelable(false);progress.show();
                work.execute(()->{int ok=0,fail=0;for(int i=0;i<list.size();i++){try{PhotoTools.exportPhoto(this,list.get(i),folder,i+1);ok++;}catch(Exception e){fail++;}final int done=i+1;runOnUiThread(()->{if(!isDestroyed())progress.setProgress(done);});}
                    final int good=ok,bad=fail;runOnUiThread(()->{if(isDestroyed())return;busy=false;progress.dismiss();message("Export beendet",good+" Fotos kopiert"+(bad>0?", "+bad+" nicht verfügbar":"")+".\n\nGalerieordner:\n"+folder+"\n\nWähle ihn in deinem Fotobuchanbieter aus.");});});
            }).setNegativeButton("Abbrechen",null).show();
    }
    private void settings(){
        if(busy)return;LinearLayout l=col();pad(l,16);ScrollView sc=new ScrollView(this);sc.addView(l);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Einstellungen").setView(sc).setPositiveButton("Schließen",null).create();
        add(l,button("Fotoordner auswählen",false,()->{dialog.dismiss();folderDialog(false);}));gap(l,8);add(l,button("Fotoberechtigung ändern",false,()->{dialog.dismiss();askMedia();}));gap(l,8);
        Switch sw=new Switch(this);sw.setText("Monatsrückblick");sw.setTextColor(TEXT);sw.setChecked(prefs.getBoolean("reminder",false));pad(sw,8);add(l,sw);
        sw.setOnCheckedChangeListener((v,on)->{
            if(on&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){dialog.dismiss();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},102);}
            else{prefs.edit().putBoolean("reminder",on).apply();ReminderReceiver.schedule(this);}
        });
        add(l,button(String.format(Locale.GERMANY,"Erinnerung ca. %02d:%02d Uhr",prefs.getInt("hour",19),prefs.getInt("minute",0)),false,()->{dialog.dismiss();new TimePickerDialog(this,(v,h,m)->{prefs.edit().putInt("hour",h).putInt("minute",m).apply();ReminderReceiver.schedule(this);settings();},prefs.getInt("hour",19),prefs.getInt("minute",0),true).show();}));gap(l,8);
        add(l,button("Rundengröße: "+sessionLimit+" Fotos",false,()->{dialog.dismiss();String[] opts={"10","25","50","100"};new AlertDialog.Builder(this).setTitle("Fotos pro Runde").setItems(opts,(d,i)->{sessionLimit=Integer.parseInt(opts[i]);prefs.edit().putInt("sessionLimit",sessionLimit).apply();render();}).show();}));
        gap(l,13);rule(l);gap(l,13);add(l,title("Lokale Sicherung",21));gap(l,8);add(l,text("Speichert Auswahlentscheidungen und Datumskorrekturen. Deine Originalbilder bleiben in der Galerie und müssen separat gesichert werden.",13,MUTED));gap(l,10);
        add(l,button("Auswahl sichern (JSON)",false,()->{dialog.dismiss();backup();}));gap(l,8);
        add(l,button("Auswahl wiederherstellen",false,()->{dialog.dismiss();restorePicker();}));gap(l,12);rule(l);gap(l,12);
        add(l,text("Dear Year · 0.1.0\nKeine Internetberechtigung, keine Werbung, keine Analyse-Uploads.",13,GOLD));dialog.show();
    }
    private void backup(){
        if(busy)return;busy=true;work.execute(()->{try{
            JSONObject data=store.backup();String name="DearYear-Auswahl-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+".json";
            PhotoTools.saveDownload(this,name,"application/json",data.toString(2).getBytes(StandardCharsets.UTF_8));
            runOnUiThread(()->{if(isDestroyed())return;busy=false;message("Sicherung gespeichert","Downloads / Dear Year / "+name+"\n\nDie Datei enthält Entscheidungen, keine Originalbilder.");});
        }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;busy=false;message("Sicherung fehlgeschlagen","Prüfe den freien Speicher.");});}});
    }
    private void restorePicker(){
        if(!hasMedia()){message("Zuerst Fotos freigeben","Die Sicherung wird anhand der vorhandenen Fotos zugeordnet.");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain","application/octet-stream"});
        startActivityForResult(i,103);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==103&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            Uri uri=data.getData();new AlertDialog.Builder(this).setTitle("Auswahl wiederherstellen").setMessage("Passende Entscheidungen werden durch die Sicherung ersetzt; Fotos selbst werden nicht verändert. Wähle ausschließlich eine lokal gespeicherte Dear-Year-Sicherung.")
                .setPositiveButton("Wiederherstellen",(d,w)->restore(uri)).setNegativeButton("Abbrechen",null).show();
        }
    }
    private void restore(Uri uri){
        busy=true;List<Photo> snapshot=new ArrayList<>(photos);work.execute(()->{try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(bytes.size()+n>32*1024*1024)throw new IOException("Datei zu groß");bytes.write(b,0,n);}}
            JSONObject json=new JSONObject(bytes.toString("UTF-8"));int count=store.restore(json,snapshot);
            runOnUiThread(()->{if(isDestroyed())return;busy=false;scan();message("Auswahl wiederhergestellt",count+" Entscheidungen wurden vorhandenen Fotos zugeordnet. Nicht zuordenbare Einträge bleiben gespeichert; Originalfotos wurden nicht verändert.");});
        }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;busy=false;message("Wiederherstellung fehlgeschlagen","Bitte wähle eine gültige Dear-Year-JSON-Sicherung.");});}});
    }
    private void message(String title,String message){if(!isDestroyed()&&!isFinishing())new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
}
