package com.respoi.app;
import android.app.*;import android.content.*;import android.os.*;import android.service.notification.*;import android.net.Uri;
public class InboxListener extends NotificationListenerService {
 private static final java.util.LinkedHashMap<String, PendingIntent> sourceIntents =
     new java.util.LinkedHashMap<>(16, 0.75f, true);
 private static final java.util.Map<String, String> activeRecords = new java.util.HashMap<>();
 private static final java.util.Map<String, Long> activePostTimes = new java.util.HashMap<>();
 private final java.util.Map<String, PendingTakeover> pendingTakeovers = new java.util.HashMap<>();
 private static final long TAKEOVER_CONFIRMATION_MS = 5000;

 private static final class PendingTakeover {
  final String recordId;
  final long postTime;

  PendingTakeover(String recordId, long postTime) {
   this.recordId = recordId;
   this.postTime = postTime;
  }
 }
 private static volatile InboxListener connectedListener;
 static final java.util.concurrent.atomic.AtomicLong sourceEpoch=new java.util.concurrent.atomic.AtomicLong();

 static java.util.Set<String> activeKeys(){
  InboxListener listener=connectedListener;
  if(listener==null)return null;
  try{
   ComponentName component=new ComponentName(listener,InboxListener.class);
   if(Build.VERSION.SDK_INT>=27){
    if(!listener.getSystemService(NotificationManager.class)
        .isNotificationListenerAccessGranted(component))return null;
   }else{
    String enabled=android.provider.Settings.Secure.getString(
        listener.getContentResolver(),"enabled_notification_listeners");
    if(enabled==null||java.util.Arrays.stream(enabled.split(":"))
        .noneMatch(item->component.equals(ComponentName.unflattenFromString(item))))return null;
   }
   StatusBarNotification[] active=listener.getActiveNotifications();
   StatusBarNotification[] snoozed=listener.getSnoozedNotifications();
   if(active==null||snoozed==null||connectedListener!=listener)return null;
   java.util.Set<String> keys=new java.util.HashSet<>();
   for(StatusBarNotification source:active)keys.add(source.getKey());
   for(StatusBarNotification source:snoozed)keys.add(source.getKey());
   return keys;
  }catch(RuntimeException unavailable){
   android.util.Log.w("History","Notification snapshot unavailable");
   return null;
  }
 }
 // Service and Activity lifecycle callbacks access these observers on the main thread.
 static final java.util.Set<Runnable> connectionObservers = new java.util.HashSet<>();

 private static void reportConnectionChange() {
  for (Runnable observer : connectionObservers) observer.run();
 }
 private static final java.util.concurrent.ExecutorService lookupExecutor =
     java.util.concurrent.Executors.newSingleThreadExecutor();
 private static final Handler mainHandler = new Handler(Looper.getMainLooper());
 private static long lastRebindAt = Long.MIN_VALUE;
 private static final long REBIND_INTERVAL_MS = 5000;
 private static final long RECONNECT_WAIT_MS = 2000;

 enum OpenResult { OPENED, NOT_CONNECTED, NO_MATCH, NO_INTENT, EXPIRED, FAILED }
 interface OpenCallback { void onResult(OpenResult result); }

 private static void markSourceUnavailable(Context context, String id) {
  if (Store.TAKEOVER_TEMPORARY.equals(Store.get(context,id).optString("takeover"))) {
   Store.markTakeover(context,id,Store.TAKEOVER_UNAVAILABLE);
  }
 }

 private static void markOpenFailed(Context context,String id){
  String state=Store.get(context,id).optString("takeover");
  if(Store.TAKEOVER_PENDING.equals(state)||Store.TAKEOVER_TEMPORARY.equals(state))
   Store.markTakeover(context,id,Store.TAKEOVER_UNAVAILABLE);
 }

 private static void trimInactiveSources(Context context) {
  java.util.Set<String> activeIds = new java.util.HashSet<>(activeRecords.values());
  int inactive = 0;
  for (String id : sourceIntents.keySet()) if (!activeIds.contains(id)) inactive++;
  java.util.Iterator<String> entries = sourceIntents.keySet().iterator();
  while (inactive > 1000 && entries.hasNext()) {
   String id=entries.next();
   if (!activeIds.contains(id)) {
    entries.remove();
    markSourceUnavailable(context,id);
    inactive--;
   }
  }
 }

 private void rememberSource(String sourceKey, long postTime, String recordId, PendingIntent intent) {
  synchronized (InboxListener.class) {
   activeRecords.put(sourceKey, recordId);
   activePostTimes.put(sourceKey, postTime);
   if (intent == null) {
    sourceIntents.remove(recordId);
    markSourceUnavailable(this,recordId);
   }else sourceIntents.put(recordId, intent);
   trimInactiveSources(this);
  }
 }

 private void invalidateReusedSource(PendingIntent intent,String recordId){
  if(intent==null)return;
  synchronized(InboxListener.class){
   // FLAG_UPDATE_CURRENT can replace the destination of an existing token.
   sourceIntents.entrySet().removeIf(entry->{
    String previous=entry.getKey();
    if(previous.equals(recordId)||!entry.getValue().equals(intent))return false;
    markSourceUnavailable(this,previous);
    return true;
   });
  }
 }

 public void onListenerConnected(){
  super.onListenerConnected();
  connectedListener=this;
  sourceEpoch.incrementAndGet();
  reportConnectionChange();
  Store.prune(this);
  StatusBarNotification[] active=getActiveNotifications();
  if(active!=null){
   java.util.Map<String, Long> currentTimes = new java.util.HashMap<>();
   for (StatusBarNotification source : active) {
    currentTimes.put(source.getKey(), source.getPostTime());
   }
   synchronized (InboxListener.class) {
    activePostTimes.entrySet().removeIf(entry ->
        !entry.getValue().equals(currentTimes.get(entry.getKey())));
    activeRecords.keySet().retainAll(activePostTimes.keySet());
   }
   for(StatusBarNotification s:active)recordNotification(s,false);
   SummaryNotification.update(this,false);
   synchronized(InboxListener.class){trimInactiveSources(this);}
   reconcileTakeovers(active);
  }
 }

 @Override public void onListenerDisconnected() {
  super.onListenerDisconnected();
  if (connectedListener != this) return;
  connectedListener = null;
  sourceEpoch.incrementAndGet();
  reportConnectionChange();
  Context application = getApplicationContext();
  // Allow any preceding rebind request to finish before retrying.
  mainHandler.postDelayed(() -> reconnectIfNeeded(application), REBIND_INTERVAL_MS);
 }

 static boolean isConnected() {
  return connectedListener != null;
 }

 static void reconnectIfNeeded(Context context) {
  reconnectIfNeeded(context, null);
 }

 private static void reconnectIfNeeded(Context context, java.util.concurrent.atomic.AtomicBoolean rejected) {
  if (connectedListener != null) return;
  Context application = context.getApplicationContext();
  ComponentName component = new ComponentName(application, InboxListener.class);
  lookupExecutor.execute(() -> {
   try {
    boolean granted;
    if (Build.VERSION.SDK_INT >= 27) {
     granted = application.getSystemService(NotificationManager.class)
         .isNotificationListenerAccessGranted(component);
    } else {
     String enabled = android.provider.Settings.Secure.getString(
         application.getContentResolver(), "enabled_notification_listeners");
     granted = false;
     if (enabled != null) for (String item : enabled.split(":")) {
      if (component.equals(ComponentName.unflattenFromString(item))) {
       granted = true;
       break;
      }
     }
    }
    if (!granted) {
     if (rejected != null) rejected.set(true);
     return;
    }
    synchronized (InboxListener.class) {
     long now = SystemClock.elapsedRealtime();
     if (connectedListener != null ||
         (lastRebindAt != Long.MIN_VALUE && now - lastRebindAt < REBIND_INTERVAL_MS)) return;
     lastRebindAt = now;
    }
    NotificationListenerService.requestRebind(component);
   } catch (RuntimeException e) {
    if (rejected != null) rejected.set(true);
   }
  });
 }

 @Override public void onDestroy() {
  if (connectedListener == this) {
   connectedListener = null;
  sourceEpoch.incrementAndGet();
   reportConnectionChange();
  }
  super.onDestroy();
 }

 @Override public void onNotificationRemoved(StatusBarNotification notification,
                       RankingMap rankingMap, int reason) {
  String key=notification.getKey();
  PendingTakeover pending=pendingTakeovers.get(key);
  synchronized (InboxListener.class) {
   Long currentPostTime = activePostTimes.get(key);
   String currentId=activeRecords.get(key);
   if (currentPostTime != null && currentPostTime == notification.getPostTime()) {
    activeRecords.remove(key);
    activePostTimes.remove(key);
   }
   if(pending!=null&&pending.postTime==notification.getPostTime()){
    pendingTakeovers.remove(key);
    String state=reason==REASON_LISTENER_CANCEL&&(currentId==null||pending.recordId.equals(currentId))
        ? (sourceIntents.containsKey(pending.recordId)?Store.TAKEOVER_TEMPORARY:Store.TAKEOVER_UNAVAILABLE)
        : "";
    if(Store.TAKEOVER_PENDING.equals(Store.get(this,pending.recordId).optString("takeover")))
     Store.markTakeover(this,pending.recordId,state);
   }
   trimInactiveSources(this);
  }
 }

 private void reconcileTakeovers(StatusBarNotification[] active) {
  java.util.Set<String> standardRecords=new java.util.HashSet<>();
  for(StatusBarNotification source:active){
   standardRecords.add(recordId(source,notificationTitle(source),notificationBody(source.getNotification())));
  }
  synchronized(InboxListener.class) {
   for(java.util.Map.Entry<String,?> entry:Store.prefs(this).getAll().entrySet()){
    if(!(entry.getValue() instanceof String raw)||!raw.contains("\"takeover\""))continue;
    String id=entry.getKey();
    String state=Store.get(this,id).optString("takeover");
    if(Store.TAKEOVER_PENDING.equals(state)){
     boolean pendingInProcess=pendingTakeovers.values().stream()
         .anyMatch(pending->pending.recordId.equals(id));
     if(!pendingInProcess){
      if(standardRecords.contains(id)){
       Store.markTakeover(this,id,"");
      }else if(!sourceIntents.containsKey(id)){
       Store.markTakeover(this,id,Store.TAKEOVER_UNAVAILABLE);
      }
     }
    }else if(Store.TAKEOVER_TEMPORARY.equals(state)
        &&!sourceIntents.containsKey(id)&&!activeRecords.containsValue(id)&&!standardRecords.contains(id)){
     markSourceUnavailable(this,id);
    }
   }
  }
 }

 private String unchangedActiveRecord(StatusBarNotification source,String title,String body,String fullBody){
  synchronized(InboxListener.class){
   String id=activeRecords.get(source.getKey());
   if(id==null||!java.util.Objects.equals(sourceIntents.get(id),
       source.getNotification().contentIntent))return null;
   org.json.JSONObject previous=Store.get(this,id);
   return source.getPackageName().equals(previous.optString("pkg"))
       && java.util.Objects.equals(source.getNotification().getChannelId(),previous.optString("channel",null))
       && title.equals(previous.optString("title"))
       && body.equals(previous.optString("body"))
       && (fullBody==null||fullBody.equals(previous.optString("fullBody",body)))?id:null;
  }
 }

 private static synchronized boolean matchesActiveRecord(StatusBarNotification source, String id) {
  return id.equals(activeRecords.get(source.getKey())) && java.util.Objects.equals(
      source.getPostTime(), activePostTimes.get(source.getKey()));
 }

 @Override public void onNotificationPosted(StatusBarNotification s){
  sourceEpoch.incrementAndGet();
  recordNotification(s,true);
 }

 private void recordNotification(StatusBarNotification s,boolean fresh){
 if(s.getPackageName().equals(getPackageName()))return;
 Notification n=s.getNotification();
 String pkg=s.getPackageName(),ch=n.getChannelId();
 String mode=Store.mode(this,pkg,ch);
 boolean takeover=Store.MODE_TEMPORARY.equals(mode)||Store.MODE_DURABLE.equals(mode);
 boolean eligible=takeover&&canTakeOver(s);
 String title=notificationTitle(s),body=notificationBody(n);
 String fullBody=NotificationBody.fullText(n,body);
 String unchangedId=unchangedActiveRecord(s,title,body,fullBody);
 invalidateReusedSource(n.contentIntent,unchangedId);
 if((n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
 Store.rules(this).edit().putBoolean("seen:"+pkg+"|"+ch,true).apply();
 if("original".equals(mode))return;
 NotificationDiagnostics.record(pkg,n);
 if(takeover&&!eligible)return;
 if(unchangedId!=null){
  rememberSource(s.getKey(),s.getPostTime(),unchangedId,n.contentIntent);
  return;
 }
 String id=recordId(s,title,body);
 boolean added=Store.add(this,id,title,body,pkg,ch,fullBody);
 if(!added&&!Store.prefs(this).contains(id))return;
 if(!added&&!Store.updateFullBody(this,id,fullBody)){
  android.util.Log.e("InboxListener","Failed to persist full notification body");
  rememberSource(s.getKey(),s.getPostTime(),id,n.contentIntent);
  return;
 }
 rememberSource(s.getKey(),s.getPostTime(),id,n.contentIntent);
 if(fresh&&added)SummaryNotification.update(this,true);
 if(fresh&&added&&takeover)takeOverStandardNotification(s,id,title,body,fullBody,mode);
 }

 private static String recordId(StatusBarNotification source,String title,String body){
  return source.getKey()+"|"+source.getPostTime()+"|"+title.hashCode()+"|"+body.hashCode();
 }

 private static String notificationTitle(StatusBarNotification source){
  Bundle extras=source.getNotification().extras;
  String pkg=source.getPackageName();
  return extras==null?pkg:String.valueOf(extras.getCharSequence(Notification.EXTRA_TITLE,pkg));
 }

 private static String notificationBody(Notification notification){
  Bundle extras=notification.extras;
  return extras==null?"":String.valueOf(extras.getCharSequence(Notification.EXTRA_BIG_TEXT,
      extras.getCharSequence(Notification.EXTRA_TEXT,"")));
 }

 private static boolean canTakeOver(StatusBarNotification source){
  Notification n=source.getNotification();
  PendingIntent target=n.contentIntent;
  if(Build.VERSION.SDK_INT<31||target==null||!target.isActivity()||!source.isClearable()
      ||!source.getPackageName().equals(target.getCreatorPackage())||source.getUid()!=target.getCreatorUid()
      ||n.fullScreenIntent!=null||n.getBubbleMetadata()!=null
      ||(n.flags&(Notification.FLAG_FOREGROUND_SERVICE|Notification.FLAG_GROUP_SUMMARY
          |Notification.FLAG_INSISTENT))!=0)return false;
  if(n.extras!=null&&(n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
      ||n.extras.getInt(Notification.EXTRA_PROGRESS_MAX)>0
      ||n.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)))return false;
  String category=n.category;
  if(category==null)return true;
  switch(category){
   case Notification.CATEGORY_ALARM: case Notification.CATEGORY_CALL:
   case Notification.CATEGORY_MISSED_CALL: case Notification.CATEGORY_NAVIGATION:
   case Notification.CATEGORY_TRANSPORT: case Notification.CATEGORY_PROGRESS:
   case Notification.CATEGORY_SERVICE: case Notification.CATEGORY_SYSTEM:
   case Notification.CATEGORY_ERROR: case Notification.CATEGORY_LOCATION_SHARING:
   case Notification.CATEGORY_STOPWATCH: case Notification.CATEGORY_WORKOUT:
    return false;
   default:
    return true;
  }
 }

 private void takeOverStandardNotification(StatusBarNotification source,String id,String title,String body,String fullBody,String mode){
  String key=source.getKey();
  if(connectedListener!=this||pendingTakeovers.containsKey(key))return;
  if(!Store.markTakeover(this,id,Store.TAKEOVER_PENDING)){
   Store.markTakeover(this,id,"");
   return;
  }
  PendingTakeover pending=new PendingTakeover(id,source.getPostTime());
  boolean requested=false;
  try {
   StatusBarNotification[] notifications=getActiveNotifications();
   if(notifications==null)return;
   PendingIntent target=source.getNotification().contentIntent;
   StatusBarNotification match=null;
   for(StatusBarNotification current:notifications){
    if(key.equals(current.getKey()))match=current;
    else if(target.equals(current.getNotification().contentIntent))return;
   }
   if(connectedListener!=this||match==null||match.getPostTime()!=source.getPostTime()
       ||!canTakeOver(match)||!target.equals(match.getNotification().contentIntent)
       ||!title.equals(notificationTitle(match))||!body.equals(notificationBody(match.getNotification()))
       ||!fullBody.equals(NotificationBody.fullText(match.getNotification(),body))
       ||!mode.equals(Store.mode(this,match.getPackageName(),match.getNotification().getChannelId())))return;
   pendingTakeovers.put(key,pending);
   cancelNotification(key);
   requested=true;
   mainHandler.postDelayed(()->{
    if(!pendingTakeovers.remove(key,pending)||connectedListener!=this)return;
    try{
     StatusBarNotification[] latest=getActiveNotifications();
     if(latest!=null)reconcileTakeovers(latest);
    }catch(RuntimeException e){
     android.util.Log.w("FilletingFish","Could not confirm standard notification dismissal",e);
    }
   },TAKEOVER_CONFIRMATION_MS);
  }catch(RuntimeException e){
   android.util.Log.w("FilletingFish","Standard notification could not be dismissed",e);
  }finally{
   if(!requested){
    pendingTakeovers.remove(key,pending);
    Store.markTakeover(this,id,"");
   }
  }
 }
 static void openSource(Activity activity, String id, java.util.function.BooleanSupplier requestValid,
                        OpenCallback callback) {
  InboxListener listener = connectedListener;
  if (listener != null) {
   openSourceConnected(activity, id, requestValid, callback, listener);
   return;
  }
  java.util.concurrent.atomic.AtomicBoolean rejected = new java.util.concurrent.atomic.AtomicBoolean();
  long now = SystemClock.elapsedRealtime();
  reconnectIfNeeded(activity, rejected);
  long deadline = now + RECONNECT_WAIT_MS;
  Runnable waitForConnection = new Runnable() {
   @Override public void run() {
    if (activity.isFinishing() || activity.isDestroyed() || !requestValid.getAsBoolean()) return;
    InboxListener connected = connectedListener;
    if (connected != null) {
     openSourceConnected(activity, id, requestValid, callback, connected);
    } else if (rejected.get() || SystemClock.elapsedRealtime() >= deadline) {
     callback.onResult(OpenResult.NOT_CONNECTED);
    } else {
     mainHandler.postDelayed(this, 100);
    }
   }
  };
  mainHandler.post(waitForConnection);
 }

 private static void openSourceConnected(Activity activity, String id,
                        java.util.function.BooleanSupplier requestValid,
                        OpenCallback callback, InboxListener listener) {
  org.json.JSONObject record = Store.get(activity, id);
  String pkg = record.optString("pkg");
  String title = record.optString("title");
  String body = record.optString("body");
  lookupExecutor.execute(() -> {
   PendingIntent found = null;
   PendingIntent cached;
   synchronized (InboxListener.class) {
    cached = sourceIntents.get(id);
   }
   boolean cachedInUse = false;
   boolean useCached = false;
   OpenResult result = OpenResult.NO_MATCH;
   try {
    StatusBarNotification[] active = listener.getActiveNotifications();
    if (active == null || listener != connectedListener) {
     result = OpenResult.NOT_CONNECTED;
    } else {
     for (StatusBarNotification source : active) {
      Notification notification = source.getNotification();
      if (cached != null && cached.equals(notification.contentIntent)) cachedInUse = true;
      if (!pkg.equals(source.getPackageName())) continue;
      String currentTitle = notificationTitle(source);
      String currentBody = notificationBody(notification);
      String currentId = recordId(source,currentTitle,currentBody);
      if ((id.equals(currentId) || matchesActiveRecord(source, id))
          && title.equals(currentTitle) && body.equals(currentBody)) {
       found = notification.contentIntent;
       result = found == null ? OpenResult.NO_INTENT : OpenResult.OPENED;
       break;
      }
     }
     if (result == OpenResult.NO_MATCH && cached != null && !cachedInUse) {
      found = cached;
      useCached = true;
      result = OpenResult.OPENED;
     }
    }
   } catch (RuntimeException e) {
    result = OpenResult.FAILED;
   }
   PendingIntent target = found;
   boolean isCached = useCached;
   OpenResult lookupResult = result;
   mainHandler.post(() -> {
    if (activity.isFinishing() || activity.isDestroyed() || !requestValid.getAsBoolean()) return;
    if (lookupResult != OpenResult.OPENED) {
     if(lookupResult==OpenResult.NO_MATCH||lookupResult==OpenResult.NO_INTENT)
      markOpenFailed(activity,id);
     callback.onResult(lookupResult);
     return;
    }
    if (listener != connectedListener) {
     callback.onResult(OpenResult.NOT_CONNECTED);
     return;
    }
    if (isCached) {
     boolean stillCached;
     synchronized (InboxListener.class) {
      stillCached = target.equals(sourceIntents.get(id));
     }
     if (!stillCached) {
      markOpenFailed(activity,id);
      callback.onResult(OpenResult.NO_MATCH);
      return;
     }
    }
    Store.protect(id);
    try {
     if (!Store.get(activity,id).has("state")) {
      callback.onResult(OpenResult.NO_MATCH);
      return;
     }
     if (Build.VERSION.SDK_INT >= 34) {
      ActivityOptions options = ActivityOptions.makeBasic();
      options.setPendingIntentBackgroundActivityStartMode(
          ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
      target.send(activity, 0, null, null, null, null, options.toBundle());
     } else {
      target.send();
     }
    } catch (PendingIntent.CanceledException e) {
     markOpenFailed(activity,id);
     callback.onResult(OpenResult.EXPIRED);
     return;
    } catch (RuntimeException e) {
     android.util.Log.e("InboxListener","Failed to send notification opening intent",e);
     callback.onResult(OpenResult.FAILED);
     return;
    } finally {
     Store.release(id);
    }
    callback.onResult(OpenResult.OPENED);
   });
  });
 }
 static boolean openSourceApp(Context context, String id) {
  String pkg = Store.get(context, id).optString("pkg");
  if (pkg.isEmpty()) return false;
  try {
   Intent launch = context.getPackageManager().getLaunchIntentForPackage(pkg);
   if (launch == null) return false;
   launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   context.startActivity(launch);
   return true;
  } catch (RuntimeException e) {
   return false;
  }
 }
 static PendingIntent action(Context c,String id,String state){Intent i=new Intent(c,Decision.class).setData(Uri.parse("respoi://decision/"+state+"/"+Uri.encode(id))).putExtra("id",id).putExtra("state",state);return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 static PendingIntent open(Context c,String id){Intent i=new Intent(c,MainActivity.class).setData(Uri.parse("respoi://open/"+Uri.encode(id))).putExtra("id",id);return PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 static boolean show(Context c,String id){NotificationManager m=c.getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel("mail","Respoi 新着",NotificationManager.IMPORTANCE_DEFAULT));if(!m.areNotificationsEnabled()||m.getNotificationChannel("mail").getImportance()==0)return false;org.json.JSONObject j=Store.get(c,id);try{m.notify(id,1,new Notification.Builder(c,"mail").setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle(j.optString("title")).setContentText(j.optString("body")).setStyle(new Notification.BigTextStyle().bigText(j.optString("body"))).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open(c,id)).setDeleteIntent(action(c,id,"hidden")).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"保存",action(c,id,"saved")).build()).addAction(new Notification.Action.Builder(null,"あとで",action(c,id,"later")).build()).build());return true;}catch(RuntimeException ex){return false;}}
 static boolean compact(Context c){NotificationManager m=c.getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel("compact","Respoi 圧縮",NotificationManager.IMPORTANCE_MIN));if(!m.areNotificationsEnabled()||m.getNotificationChannel("compact").getImportance()==0)return false;int count=0;for(String id:Store.prefs(c).getAll().keySet()){org.json.JSONObject j=Store.get(c,id);if("new".equals(j.optString("state"))&&"compact".equals(Store.mode(c,j.optString("pkg"),j.optString("channel"))))count++;}if(count==0){m.cancel("compact",2);return true;}try{m.notify("compact",2,new Notification.Builder(c,"compact").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Respoi · "+count+"件").setContentText("未処理の通知を確認").setContentIntent(open(c,"")).setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true).build());return true;}catch(RuntimeException ex){return false;}}
}
