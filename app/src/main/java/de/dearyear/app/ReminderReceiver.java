package de.dearyear.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.Calendar;

public final class ReminderReceiver extends BroadcastReceiver {
    static final String ACTION="de.dearyear.app.MONTH_END", CHANNEL="monthly_review";
    static PendingIntent alarm(Context c){
        return PendingIntent.getBroadcast(c,19,new Intent(c,ReminderReceiver.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c){
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        a.cancel(alarm(c));
        if(!c.getSharedPreferences("settings",0).getBoolean("reminder",false))return;
        Calendar n=Calendar.getInstance();
        Calendar t=(Calendar)n.clone();t.set(Calendar.DAY_OF_MONTH,t.getActualMaximum(Calendar.DAY_OF_MONTH));
        t.set(Calendar.HOUR_OF_DAY,c.getSharedPreferences("settings",0).getInt("hour",19));
        t.set(Calendar.MINUTE,c.getSharedPreferences("settings",0).getInt("minute",0));t.set(Calendar.SECOND,0);t.set(Calendar.MILLISECOND,0);
        if(t.getTimeInMillis()<=n.getTimeInMillis()){
            t.set(Calendar.DAY_OF_MONTH,1);t.add(Calendar.MONTH,1);t.set(Calendar.DAY_OF_MONTH,t.getActualMaximum(Calendar.DAY_OF_MONTH));
        }
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t.getTimeInMillis(),alarm(c));
    }
    static void channel(Context c){
        NotificationManager m=c.getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Monatsrückblick",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Eine Erinnerung zum Monatsende. Keine Fotos auf dem Sperrbildschirm.");m.createNotificationChannel(ch);
    }
    @Override public void onReceive(Context c,Intent i){
        if(ACTION.equals(i.getAction())&&c.getSharedPreferences("settings",0).getBoolean("reminder",false)){
            channel(c);
            if(Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED){
                Calendar n=Calendar.getInstance();if(n.get(Calendar.DAY_OF_MONTH)<=3)n.add(Calendar.MONTH,-1);
                Intent open=new Intent(c,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra("reviewYear",n.get(Calendar.YEAR)).putExtra("reviewMonth",n.get(Calendar.MONTH)+1);
                PendingIntent pi=PendingIntent.getActivity(c,20,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                Notification notification=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Zeit für deinen Monatsrückblick").setContentText("Welche Erinnerungen möchtest du behalten?")
                    .setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
                c.getSystemService(NotificationManager.class).notify(19,notification);
            }
        }
        schedule(c);
    }
}
