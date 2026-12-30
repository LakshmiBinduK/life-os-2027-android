package com.lifeos.tracker;
import android.app.*;
import android.content.*;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import org.json.*;
import java.time.*;
import java.util.*;

public final class ReminderReceiver extends BroadcastReceiver {
    private static final String ACTION="com.lifeos.tracker.ALARM", CHANNEL="task_reminders", FALLBACK="alarm_fallback";
    private static final String TEST="testAt";
    static final String DISMISS="com.lifeos.tracker.DISMISS", SNOOZE="com.lifeos.tracker.SNOOZE";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("alarm_state_v2",Context.MODE_PRIVATE);}
    static boolean exact(Context c){AlarmManager a=c.getSystemService(AlarmManager.class);return a!=null&&(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms());}
    static boolean notifications(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);return n!=null&&n.areNotificationsEnabled();}
    static void startTest(Context c){prefs(c).edit().putLong(TEST,System.currentTimeMillis()+60000).apply();schedule(c);}
    static void cancelTest(Context c){prefs(c).edit().remove(TEST).apply();schedule(c);}
    static class Event {
        final String key,title;final long due;final boolean ring;
        Event(String key,String title,long due,boolean ring){this.key=key;this.title=title;this.due=due;this.ring=ring;}
        JSONObject json(){JSONObject j=new JSONObject();try{j.put("key",key);j.put("title",title);j.put("due",due);j.put("ring",ring);}catch(JSONException e){}return j;}
    }
    private static Event event(SharedPreferences p,String key,String title,long base,boolean ring){
        long snooze=p.getLong("snooze:"+key,0);
        if(snooze>0)return new Event(key,title,snooze,ring);
        return p.getBoolean("fired:"+key,false)?null:new Event(key,title,base,ring);
    }
    private static List<Event> events(Context c){
        SharedPreferences p=prefs(c);List<Event> list=new ArrayList<>();
        for(JSONObject t:Store.tasks(c)){
            String mode=t.optString("reminder");
            if(!Arrays.asList("Yes","Notification","Alarm").contains(mode)||Arrays.asList("Completed","Skipped").contains(t.optString("status")))continue;
            String clock=t.optString("alarmTime");if(clock.isEmpty())clock=t.optString("time");
            try {long ms=LocalDateTime.parse(t.optString("date")+"T"+clock).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                Event ev=event(p,t.optString("id")+"|"+ms+"|"+mode,t.optString("title"),ms,"Alarm".equals(mode));
                if(ev!=null)list.add(ev);
            }catch(Exception e){}
        }
        long test=p.getLong(TEST,0);if(test>0){Event ev=event(p,"test|"+test,"Life OS test alarm",test,true);if(ev!=null)list.add(ev);}
        return list;
    }
    private static PendingIntent alarmIntent(Context c){return PendingIntent.getBroadcast(c,95,new Intent(c,ReminderReceiver.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static PendingIntent open(Context c){return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void schedule(Context c){
        AlarmManager a=c.getSystemService(AlarmManager.class);if(a==null)return;
        long now=System.currentTimeMillis(),next=LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        boolean ring=false;
        for(Event e:events(c)){if(e.due<now-20000)continue;long when=Math.max(now+500,e.due);if(when<next){next=when;ring=e.ring;}else if(when==next&&e.ring)ring=true;}
        PendingIntent pi=alarmIntent(c);a.cancel(pi);
        try{if(exact(c)){if(ring)a.setAlarmClock(new AlarmManager.AlarmClockInfo(next,open(c)),pi);else a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);}
            else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);}
        catch(SecurityException e){a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);}
    }
    static void snooze(Context c,JSONArray entries){
        SharedPreferences.Editor edit=prefs(c).edit();long due=System.currentTimeMillis()+5*60000;
        for(int i=0;i<entries.length();i++){JSONObject j=entries.optJSONObject(i);if(j!=null)edit.putLong("snooze:"+j.optString("key"),due);}
        edit.apply();schedule(c);
    }
    @Override public void onReceive(Context c,Intent i){
        if(ACTION.equals(i.getAction())){
            long now=System.currentTimeMillis();NotificationManager nm=c.getSystemService(NotificationManager.class);JSONArray audible=new JSONArray();
            if(nm!=null){
                NotificationChannel channel=new NotificationChannel(CHANNEL,"Task reminders",NotificationManager.IMPORTANCE_HIGH);nm.createNotificationChannel(channel);
                NotificationChannel fallback=new NotificationChannel(FALLBACK,"Alarm alerts (fallback)",NotificationManager.IMPORTANCE_HIGH);
                fallback.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());fallback.enableVibration(true);nm.createNotificationChannel(fallback);
                SharedPreferences.Editor edit=prefs(c).edit();
                for(Event e:events(c)){if(e.due<=now&&e.due>=now-30*60000){
                    edit.putBoolean("fired:"+e.key,true).remove("snooze:"+e.key);
                    if(e.ring&&notifications(c))audible.put(e.json());else if(!e.ring&&notifications(c))notify(c,nm,e,CHANNEL);
                }}
                edit.apply();
                if(audible.length()>0){
                    try{
                        if(!exact(c))throw new IllegalStateException("Exact alarms not allowed");
                        c.startForegroundService(new Intent(c,AlarmService.class).putExtra("entries",audible.toString()));
                    }catch(Exception ex){for(int n=0;n<audible.length();n++){JSONObject j=audible.optJSONObject(n);if(j!=null)notify(c,nm,new Event(j.optString("key"),j.optString("title"),now,true),FALLBACK);}}
                }
            }
        }
        AgendaWidget.refresh(c);schedule(c);
    }
    private static void notify(Context c,NotificationManager nm,Event e,String channel){
        try{nm.notify(e.key.hashCode(),new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_life).setContentTitle(e.ring?"Life OS alarm":"Life OS reminder").setContentText(e.title).setContentIntent(open(c)).setAutoCancel(true).setCategory(e.ring?Notification.CATEGORY_ALARM:Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).build());}catch(SecurityException ignored){}
    }
}

