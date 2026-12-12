package com.respoi.app;
import android.app.*;import android.content.*;import android.os.*;
public class Decision extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){String id=i.getStringExtra("id"),s=i.getStringExtra("state");if(id==null||s==null)return;
 if("wake".equals(s)){org.json.JSONObject j=Store.get(c,id);if("later".equals(j.optString("state"))&&j.optLong("due",Long.MAX_VALUE)<=System.currentTimeMillis()&&Store.decide(c,id,"new"))InboxListener.show(c,id);return;}
 if(!("saved".equals(s)||"hidden".equals(s)||"later".equals(s)||"new".equals(s)))return;
 if(!Store.decide(c,id,s))return;
 c.getSystemService(NotificationManager.class).cancel(id,1);
 if("later".equals(s)){long delay=c.getSharedPreferences("rules",0).getInt("snooze",60)*60000L;c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,SystemClock.elapsedRealtime()+delay,InboxListener.action(c,id,"wake"));}
 InboxListener.compact(c);Store.prune(c);
 }
}