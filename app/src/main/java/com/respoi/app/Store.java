package com.respoi.app;
import android.content.*;import org.json.*;
class Store {
 static final String MODE_DURABLE = "takeover_durable";
 static final String MODE_TEMPORARY = "takeover_temporary";
 static final String TAKEOVER_PENDING = "pending";
 static final String TAKEOVER_TEMPORARY = "temporary";
 static final String TAKEOVER_UNAVAILABLE = "unavailable";

 static SharedPreferences prefs(Context c){return c.getSharedPreferences("inbox",0);}
 static SharedPreferences rules(Context c){return c.getSharedPreferences("rules",0);}
 static String mode(Context c,String pkg,String channel){return rules(c).getString(pkg+"|"+channel,rules(c).getString(pkg,"original"));}
 static boolean add(Context c,String id,String title,String body,String pkg,String channel){
  return add(c,id,title,body,pkg,channel,body);
 }
 static synchronized boolean add(Context c,String id,String title,String body,String pkg,String channel,String fullBody){
  if(prefs(c).contains(id))return false;
  try{
   JSONObject record=new JSONObject();
   record.put("title",title);
   record.put("body",body);
   if(fullBody!=null&&!fullBody.equals(body))record.put("fullBody",fullBody);
   record.put("pkg",pkg);
   record.put("channel",channel);
   record.put("state","new");
   record.put("time",System.currentTimeMillis());
   return prefs(c).edit().putString(id,record.toString()).commit();
  }catch(JSONException e){return false;}
 }
 static synchronized boolean markTakeover(Context c,String id,String state){
  JSONObject record=get(c,id);
  if(!record.has("state"))return false;
  if(state.equals(record.optString("takeover")))return true;
  try{
   if(state.isEmpty())record.remove("takeover");
   else record.put("takeover",state);
   return prefs(c).edit().putString(id,record.toString()).commit();
  }catch(JSONException e){return false;}
 }
 static synchronized boolean updateFullBody(Context c,String id,String fullBody){
  JSONObject record=get(c,id);
  if(!record.has("state"))return false;
  String body=record.optString("body");
  if(fullBody.equals(record.optString("fullBody",body)))return true;
  try{
   if(fullBody.equals(body))record.remove("fullBody");
   else record.put("fullBody",fullBody);
   return prefs(c).edit().putString(id,record.toString()).commit();
  }catch(JSONException e){return false;}
 }
 static JSONObject get(Context c,String id){try{return new JSONObject(prefs(c).getString(id,"{}"));}catch(Exception e){return new JSONObject();}}
 static synchronized boolean decide(Context c,String id,String state){JSONObject j=get(c,id);if(!j.has("state"))return false;try{j.put("state",state);j.put("changed",System.currentTimeMillis());if("later".equals(state))j.put("due",System.currentTimeMillis()+rules(c).getInt("snooze",60)*60000L);else j.remove("due");boolean saved=prefs(c).edit().putString(id,j.toString()).commit();if(saved)SummaryNotification.update(c,false);return saved;}catch(JSONException e){return false;}}
 // Deletion is paused until each discarded record has its own persisted expiry.
 static synchronized void prune(Context c){}
}
