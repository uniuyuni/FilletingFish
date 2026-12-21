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
  if(prefs(c).contains(id)||prefs(c).contains(HistoryCleanup.marker(id)))return false;
  try{
   JSONObject record=new JSONObject();
   record.put("title",title);
   record.put("body",body);
   if(fullBody!=null&&!fullBody.equals(body))record.put("fullBody",fullBody);
   record.put("pkg",pkg);
   record.put("channel",channel);
   record.put("state","new");
   record.put("revision",1L);
   record.put("time",System.currentTimeMillis());
   if(prefs(c).edit().putString(id,record.toString()).commit())return true;
   android.util.Log.e("Store","Failed to persist record insertion");
   if(!prefs(c).edit().remove(id).commit())android.util.Log.e("Store","Failed to persist rollback of record insertion");
   return false;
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
  String before=prefs(c).getString(id,null);
  JSONObject record=get(c,id);
  if(!record.has("state"))return false;
  String body=record.optString("body");
  if(fullBody.equals(record.optString("fullBody",body)))return true;
  try{
   if(fullBody.equals(body))record.remove("fullBody");
   else record.put("fullBody",fullBody);
   if(prefs(c).edit().putString(id,record.toString()).commit())return true;
   if(before!=null&&!prefs(c).edit().putString(id,before).commit())android.util.Log.e("Store","Failed to persist rollback of notification body");
   return false;
  }catch(JSONException e){return false;}
 }
 static JSONObject get(Context c,String id){try{return new JSONObject(prefs(c).getString(id,"{}"));}catch(Exception e){return new JSONObject();}}
 static synchronized boolean decide(Context c,String id,String state){
  return decide(c,id,state,HistoryCleanup.boot(c),android.os.SystemClock.elapsedRealtime());
 }

 static synchronized boolean decide(Context c,String id,String state,int boot,long elapsed){
  JSONObject j=get(c,id);
  if(!j.has("state"))return false;
  String before=prefs(c).getString(id,null);
  try{
   if(!"hidden".equals(state))HistoryCleanup.clear(j);
   else if(!"hidden".equals(j.optString("state"))){
    int days=retentionDays(c);
    long now=days>0?HistoryCleanup.checkpoint(c,boot,elapsed,false):0;
    HistoryCleanup.clear(j);
    if(now<0)j.put("historyPendingDays",days);
    else HistoryCleanup.stamp(j,now,Math.max(0,days));
   }
   j.put("revision",j.optLong("revision",0)+1);
   j.put("state",state);
   j.put("changed",System.currentTimeMillis());
   if("later".equals(state))j.put("due",System.currentTimeMillis()+rules(c).getInt("snooze",60)*60000L);
   else j.remove("due");
   if(!prefs(c).edit().putString(id,j.toString()).commit()){
    android.util.Log.e("Store","Decision commit failed");
    if(!prefs(c).edit().putString(id,before).commit())android.util.Log.e("Store","Decision rollback failed");
    return false;
   }
   SummaryNotification.update(c,false);
   return true;
  }catch(JSONException|ArithmeticException e){return false;}
 }
 static boolean setAppModes(Context c,java.util.Collection<String> packages,String mode){
  if(packages.isEmpty())return true;
  SharedPreferences prefs=rules(c);
  java.util.Map<String,?> before=prefs.getAll();
  SharedPreferences.Editor editor=prefs.edit();
  for(String pkg:packages)editor.putString(pkg,mode);
  if(editor.commit())return true;
  SharedPreferences.Editor rollback=prefs.edit();
  for(String pkg:packages){
   if(!mode.equals(prefs.getString(pkg,null)))continue;
   Object previous=before.get(pkg);
   if(previous instanceof String)rollback.putString(pkg,(String)previous);
   else if(previous==null)rollback.remove(pkg);
  }
  if(!rollback.commit())android.util.Log.e("Store","Failed to persist rollback of app modes");
  return false;
 }
 enum OpenTransition { CHANGED, UNCHANGED, SAVE_FAILED }
 static synchronized long openRevision(Context c,String id){JSONObject j=get(c,id);return "new".equals(j.optString("state"))?j.optLong("revision",0):-1;}
 static synchronized OpenTransition completeOpen(Context c,String id,long revision){
  JSONObject j=get(c,id);
  if(revision<0||!"new".equals(j.optString("state"))||j.optLong("revision",0)!=revision)return OpenTransition.UNCHANGED;
  return decide(c,id,"hidden")?OpenTransition.CHANGED:OpenTransition.SAVE_FAILED;
 }

 static synchronized OpenTransition restore(Context c,String id,String expectedState,long revision,String state){
  JSONObject record=get(c,id);
  if(revision<0||!expectedState.equals(record.opt("state"))||record.optLong("revision",-1)!=revision)
   return OpenTransition.UNCHANGED;
  if(!decide(c,id,state))return OpenTransition.SAVE_FAILED;
  Decision.afterDecision(c,id,state);
  return OpenTransition.CHANGED;
 }

 private static final java.util.Map<String,Integer> protectedIds=new java.util.HashMap<>();
 static synchronized void protect(String id){protectedIds.merge(id,1,Integer::sum);}
 static synchronized void release(String id){protectedIds.computeIfPresent(id,(k,n)->n==1?null:n-1);}
 static synchronized boolean protectedId(String id){return protectedIds.containsKey(id);}

 static synchronized int retentionDays(Context c){
  try{
   int days=HistoryCleanup.settings(c).getInt("days",3);
   return HistoryCleanup.validDays(days)?days:-1;
  }catch(ClassCastException e){return -1;}
 }

 static synchronized boolean setRetentionDays(Context c,int days){
  if(!HistoryCleanup.validDays(days))return false;
  SharedPreferences settings=HistoryCleanup.settings(c);
  int before=retentionDays(c);
  if(settings.edit().putInt("days",days).commit())return true;
  android.util.Log.e("Store","Retention setting commit failed");
  if(!settings.edit().putInt("days",before).commit())android.util.Log.e("Store","Retention rollback failed");
  return false;
 }
 static void prune(Context c){HistoryCleanup.request(c);}
}
