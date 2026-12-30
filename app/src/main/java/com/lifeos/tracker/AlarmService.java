package com.lifeos.tracker;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.net.Uri;
import android.os.*;
import org.json.*;
import java.util.*;

public final class AlarmService extends Service {
    static final String CHANNEL="audible_alarms";private static final int NOTIFICATION=2027;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final LinkedHashMap<String,JSONObject> active=new LinkedHashMap<>();
    private MediaPlayer player;private Vibrator vibrator;
    private final Runnable timeout=()->finish(false);
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i==null){stopSelf();return START_NOT_STICKY;}
        if(ReminderReceiver.SNOOZE.equals(i.getAction())){finish(true);return START_NOT_STICKY;}
        if(ReminderReceiver.DISMISS.equals(i.getAction())){finish(false);return START_NOT_STICKY;}
        try{JSONArray a=new JSONArray(i.getStringExtra("entries"));for(int n=0;n<a.length();n++){JSONObject j=a.optJSONObject(n);if(j!=null)active.put(j.optString("key"),j);}}catch(Exception e){}
        if(active.isEmpty()){stopSelf();return START_NOT_STICKY;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Ringing alarms",NotificationManager.IMPORTANCE_HIGH);
        channel.setSound(null,null);channel.enableVibration(false);channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);nm.createNotificationChannel(channel);
        Notification note=notification();
        if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);else startForeground(NOTIFICATION,note);
        if(player==null)ring();
        handler.removeCallbacks(timeout);handler.postDelayed(timeout,120000);
        return START_NOT_STICKY;
    }
    private PendingIntent action(String action,int code){
        return PendingIntent.getService(this,code,new Intent(this,AlarmService.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification notification(){
        ArrayList<String> titles=new ArrayList<>();for(JSONObject j:active.values())titles.add(j.optString("title","Task"));
        String text=android.text.TextUtils.join(" · ",titles);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_life).setContentTitle("Life OS alarm").setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setContentIntent(ReminderReceiver.open(this)).addAction(new Notification.Action.Builder(null,"Snooze 5 min",action(ReminderReceiver.SNOOZE,201)).build()).addAction(new Notification.Action.Builder(null,"Dismiss",action(ReminderReceiver.DISMISS,202)).build()).build();
    }
    private void ring(){
        try{
            Uri sound=RingtoneManager.getActualDefaultRingtoneUri(this,RingtoneManager.TYPE_ALARM);if(sound==null)sound=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if(sound==null)sound=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            player.setDataSource(this,sound);player.setLooping(true);player.setOnPreparedListener(p->{try{p.start();}catch(Exception ignored){}});player.setOnErrorListener((p,w,x)->{stopAudio();return true;});player.prepareAsync();
        }catch(Exception e){stopAudio();}
        try{vibrator=(Vibrator)getSystemService(VIBRATOR_SERVICE);if(vibrator!=null&&vibrator.hasVibrator())vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0,500,800,500,1500},0),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());}catch(Exception ignored){}
    }
    private void stopAudio(){if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}}
    private void finish(boolean snooze){
        if(snooze&&!active.isEmpty()){JSONArray a=new JSONArray();for(JSONObject j:active.values())a.put(j);ReminderReceiver.snooze(this,a);}
        active.clear();handler.removeCallbacks(timeout);stopAudio();if(vibrator!=null){vibrator.cancel();vibrator=null;}
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){handler.removeCallbacks(timeout);stopAudio();if(vibrator!=null)vibrator.cancel();super.onDestroy();}
}

