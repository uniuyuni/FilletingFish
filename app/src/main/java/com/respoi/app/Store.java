package com.respoi.app;
import android.content.*;import org.json.*;
class Store {
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("inbox",0);}
 static SharedPreferences rules(Context c){return c.getSharedPreferences("rules",0);}
 static String mode(Context c,String pkg,String channel){return rules(c).getString(pkg+"|"+channel,rules(c).getString(pkg,"original"));}
 static synchronized boolean add(Context c,String id,String title,String body,String pkg,String channel){
 if(prefs(c).contains(id))return false;
 try{JSONObject j=new JSONObject();j.put("title",title);j.put("body",body);j.put("pkg",pkg);j.put("channel",channel);j.put("state","new");j.put("time",System.currentTimeMillis());return prefs(c).edit().putString(id,j.toString()).commit();}catch(JSONException e){return false;}
 }
 static JSONObject get(Context c,String id){try{return new JSONObject(prefs(c).getString(id,"{}"));}catch(Exception e){return new JSONObject();}}
 static synchronized boolean decide(Context c,String id,String state){JSONObject j=get(c,id);if(!j.has("state"))return false;try{j.put("state",state);j.put("changed",System.currentTimeMillis());if("later".equals(state))j.put("due",System.currentTimeMillis()+rules(c).getInt("snooze",60)*60000L);else j.remove("due");return prefs(c).edit().putString(id,j.toString()).commit();}catch(JSONException e){return false;}}
 static synchronized void prune(Context c){long days=rules(c).getInt("retention",7);for(String id:prefs(c).getAll().keySet()){JSONObject j=get(c,id);if("hidden".equals(j.optString("state"))&&System.currentTimeMillis()-j.optLong("changed",System.currentTimeMillis())>=days*86400000L)prefs(c).edit().remove(id).apply();}}
}