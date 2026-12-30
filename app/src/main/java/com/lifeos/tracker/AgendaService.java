package com.lifeos.tracker;
import android.content.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.*;
import android.graphics.Paint;

public final class AgendaService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i){return new Factory(getApplicationContext());}
    static final class Factory implements RemoteViewsFactory{
        final Context c; ArrayList<JSONObject> tasks=new ArrayList<>();
        Factory(Context c){this.c=c;}
        public void onCreate(){}
        public void onDataSetChanged(){tasks=Store.today(c);}
        public void onDestroy(){tasks.clear();}
        public int getCount(){return tasks.size();}
        public RemoteViews getViewAt(int position){
            if(position<0||position>=tasks.size())return null;JSONObject t=tasks.get(position);
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_row);boolean done="Completed".equals(t.optString("status"));
            v.setTextViewText(R.id.widget_check,done?"✓":"○");
            v.setTextViewText(R.id.widget_title,t.optString("title"));
            v.setTextViewText(R.id.widget_time,(t.optString("time").isEmpty()?"Any time":t.optString("time"))+" · "+t.optString("category")+" · "+t.optString("priority","Normal")+("Alarm".equals(t.optString("reminder"))?" · ⏰":""));
            v.setInt(R.id.widget_title,"setPaintFlags",done?Paint.ANTI_ALIAS_FLAG|Paint.STRIKE_THRU_TEXT_FLAG:Paint.ANTI_ALIAS_FLAG);
            v.setOnClickFillInIntent(R.id.widget_row,new Intent().putExtra("task",t.optString("id")));return v;
        }
        public RemoteViews getLoadingView(){return null;}public int getViewTypeCount(){return 1;}
        public long getItemId(int p){return p;}public boolean hasStableIds(){return false;}
    }
}

