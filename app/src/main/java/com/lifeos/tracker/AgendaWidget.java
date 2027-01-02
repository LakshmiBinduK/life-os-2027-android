package com.lifeos.tracker;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.widget.RemoteViews;
import org.json.JSONObject;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class AgendaWidget extends AppWidgetProvider {
    static final String TOGGLE="com.lifeos.tracker.TOGGLE";
    public static void refresh(Context c){
        AppWidgetManager m=AppWidgetManager.getInstance(c);int[] ids=m.getAppWidgetIds(new ComponentName(c,AgendaWidget.class));
        for(int id:ids)update(c,m,id);
        m.notifyAppWidgetViewDataChanged(ids,R.id.widget_list);
    }
    static void update(Context c,AppWidgetManager m,int id){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
        ArrayList<JSONObject> tasks=Store.today(c);long completed=tasks.stream().filter(t->"Completed".equals(t.optString("status"))).count();
        v.setTextViewText(R.id.widget_header,"Scheduler · "+LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, d MMM")));
        v.setTextViewText(R.id.widget_summary,completed+" / "+tasks.size()+" completed");
        v.setOnClickPendingIntent(R.id.widget_header,PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        Intent service=new Intent(c,AgendaService.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
        service.setData(Uri.parse("lifeos://widget/"+id));
        v.setRemoteAdapter(R.id.widget_list,service);v.setEmptyView(R.id.widget_list,R.id.widget_empty);
        Intent toggle=new Intent(c,AgendaWidget.class).setAction(TOGGLE);
        v.setPendingIntentTemplate(R.id.widget_list,PendingIntent.getBroadcast(c,id,toggle,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE));
        m.updateAppWidget(id,v);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,m,id);ReminderReceiver.schedule(c);}
    @Override public void onReceive(Context c,Intent i){super.onReceive(c,i);if(TOGGLE.equals(i.getAction())){String id=i.getStringExtra("task");if(id!=null&&Store.toggle(c,id)){refresh(c);ReminderReceiver.schedule(c);}}}
}

