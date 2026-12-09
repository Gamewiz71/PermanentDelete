package com.permanentdelete.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.text.DateFormat;
import java.util.Date;

final class OperationHistory {
    private static final String KEY="history_v2";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(KEY,Context.MODE_PRIVATE);}
    static synchronized void begin(Context c,String type,int battery) {
        recover(c);
        // Synchronous persistence before starting any writes.
        if(!prefs(c).edit().putLong("started",System.currentTimeMillis()).putString("type",type).putInt("battery",battery).commit())
            throw new IllegalStateException("Could not save operation journal");
    }
    static synchronized void recover(Context c) {
        if(prefs(c).contains("started")) finish(c,"Interrupted / result unknown",0,0,false,-1);
    }
    static synchronized void finish(Context c,String state,long written,long target,boolean clean,int endBattery) {
        SharedPreferences p=prefs(c);
        if(!p.contains("started"))return;
        try{
            JSONObject item=new JSONObject();
            item.put("started",p.getLong("started",0));
            item.put("ended",System.currentTimeMillis());
            item.put("type",p.getString("type","operation"));
            item.put("status",state);item.put("written",written);item.put("target",target);
            item.put("cleanup_verified",clean);
            item.put("battery_start",p.getInt("battery",-1));item.put("battery_end",endBattery);
            JSONArray old=read(c), result=new JSONArray();result.put(item);
            for(int i=0;i<Math.min(49,old.length());i++)result.put(old.getJSONObject(i));
            if(!p.edit().putString("entries",result.toString()).remove("started").remove("type").remove("battery").commit())
                throw new IllegalStateException("Could not save operation result");
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    static synchronized JSONArray read(Context c) {
        try{return new JSONArray(prefs(c).getString("entries","[]"));}catch(JSONException e){return new JSONArray();}
    }
    static synchronized void clear(Context c){prefs(c).edit().remove("entries").apply();}
    static String report(Context c){
        JSONArray a=read(c);StringBuilder b=new StringBuilder("TraceLess 2.0 — local operation report\nLogical bytes only. Physical erasure is not verified. Battery percentage change is not attributable solely to TraceLess.\n");
        if(a.length()==0)b.append("\nNo recorded operations.\n");
        for(int i=0;i<a.length();i++){
            JSONObject x=a.optJSONObject(i);if(x==null)continue;
            int before=x.optInt("battery_start",-1),after=x.optInt("battery_end",-1);
            b.append("\n").append(DateFormat.getDateTimeInstance().format(new Date(x.optLong("started"))))
             .append(" — ").append(x.optString("type")).append("\n").append(x.optString("status"))
             .append("\nLogical bytes: ").append(x.optLong("written")).append(" / ").append(x.optLong("target"))
             .append("\nCleanup verified: ").append(x.optBoolean("cleanup_verified")?"yes":"no / unknown")
             .append("\nElapsed: ").append(Math.max(0,x.optLong("ended")-x.optLong("started"))/1000).append(" s");
            if(before>=0&&after>=0)b.append("\nBattery: ").append(before).append("% → ").append(after).append("% (net change)");
            b.append("\n");
        }
        return b.toString();
    }
}
