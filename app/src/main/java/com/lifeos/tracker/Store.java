package com.lifeos.tracker;
import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

final class Store {
    private static AtomicFile file(Context c){return new AtomicFile(new File(c.getFilesDir(),"life-os.json"));}
    static synchronized String read(Context c) {
        try { return new String(file(c).readFully(), StandardCharsets.UTF_8); } catch(Exception e){return "";}
    }
    static synchronized boolean write(Context c,String data){
        AtomicFile f=file(c); FileOutputStream o=null;
        try{ JSONObject j=new JSONObject(data); if(j.optInt("schemaVersion")!=1||j.optJSONArray("tasks")==null)return false;
            o=f.startWrite(); o.write(data.getBytes(StandardCharsets.UTF_8)); f.finishWrite(o);return true;
        } catch(Exception e){ if(o!=null)f.failWrite(o);return false;}
    }
    static synchronized JSONObject state(Context c){try{return new JSONObject(read(c));}catch(Exception e){return new JSONObject();}}
    static ArrayList<JSONObject> tasks(Context c){
        JSONArray a=state(c).optJSONArray("tasks");ArrayList<JSONObject> result=new ArrayList<>();
        if(a!=null)for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)result.add(o);}
        return result;
    }
    private static int priority(JSONObject t){return "High".equals(t.optString("priority"))?0:"Low".equals(t.optString("priority"))?2:1;}
    static ArrayList<JSONObject> today(Context c){
        ArrayList<JSONObject> a=tasks(c);String d=LocalDate.now().toString();
        a.removeIf(t->!t.optString("date").equals(d));
        a.sort(Comparator.comparingInt((JSONObject t)->priority(t)).thenComparingDouble(t->t.optDouble("rank",1e9)).thenComparing(t->t.optString("time").isEmpty()?"99:99":t.optString("time")).thenComparing(t->t.optString("id")));
        return a;
    }
    static synchronized boolean toggle(Context c,String id){
        JSONObject s=state(c);JSONArray a=s.optJSONArray("tasks"); if(a==null)return false;
        try{for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i); if(t!=null&&id.equals(t.optString("id"))){
          t.put("status","Completed".equals(t.optString("status"))?"Pending":"Completed");s.put("modifiedAt",System.currentTimeMillis());return write(c,s.toString());}}
        }catch(JSONException e){}return false;
    }
}

