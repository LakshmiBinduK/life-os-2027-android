package com.lifeos.tracker;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.JSONObject;
import java.time.*;

public final class ReminderReceiver extends BroadcastReceiver{
    private static final String ALARM="com.lifeos.tracker.ALARM", CHANNEL="task_reminders";
    private static long time(JSONObject t){
        if(!"Yes".equals(t.optString("reminder"))||"Completed".equals(t.optString("status"))||"Skipped".equals(t.optString("status")))return -1;
        try{return LocalDateTime.parse(t.optString("date")+"T"+t.optString("time")).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();}catch(Exception e){return -1;}
    }
    static void schedule(Context c){
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        long now=System.currentTimeMillis(), next=LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        for(JSONObject t:Store.tasks(c)){long ms=time(t);if(ms>now&&ms<next)next=ms;}
        PendingIntent p=PendingIntent.getBroadcast(c,95,new Intent(c,ReminderReceiver.class).setAction(ALARM),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        a.cancel(p);
        try{if(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,p);else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,p);}
        catch(SecurityException e){a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,p);}
    }
    @Override public void onReceive(Context c,Intent i){
        if(ALARM.equals(i.getAction())){
            long now=System.currentTimeMillis();NotificationManager nm=c.getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Task reminders",NotificationManager.IMPORTANCE_HIGH));
            android.content.SharedPreferences seen=c.getSharedPreferences("reminders",Context.MODE_PRIVATE);
            for(JSONObject t:Store.tasks(c)){long ms=time(t);String key=t.optString("id")+"|"+ms;if(ms>0&&ms<=now&&ms>=now-3600000&&!seen.getBoolean(key,false)){
                PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                if(nm.areNotificationsEnabled()){try{nm.notify(key.hashCode(),new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_life).setContentTitle("Life OS reminder").setContentText(t.optString("title")).setContentIntent(open).setAutoCancel(true).build());seen.edit().putBoolean(key,true).apply();}catch(SecurityException e){}}
            }}
        }
        AgendaWidget.refresh(c);schedule(c);
    }
}

