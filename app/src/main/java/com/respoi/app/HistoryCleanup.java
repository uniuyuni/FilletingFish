package com.respoi.app;

import android.app.job.*;
import android.content.*;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.json.*;

public final class HistoryCleanup extends JobService {
    private static final int JOB = 739;
    private static final long DAY = TimeUnit.DAYS.toMillis(1);
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean queued = new AtomicBoolean();
    private static volatile long lastRequest = -1;

    static SharedPreferences settings(Context c) { return c.getSharedPreferences("history",0); }

    static boolean validDays(int days) {
        return days==0 || days==1 || days==3 || days==7 || days==30;
    }

    static int boot(Context c) {
        try {
            return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);
        } catch (RuntimeException unavailable) { return -1; }
    }

    // Credit only measured intervals within the same boot. The unobserved gap
    // across boots delays expiration even if the wall clock jumps forward.
    static long checkpoint(Context c,int boot,long elapsed) {
        return checkpoint(c,boot,elapsed,true);
    }

    static long checkpoint(Context c,int boot,long elapsed,boolean persist) {
        long now=readClock(c,boot,elapsed,persist);
        if (now<0) Log.w("History","Retention clock unavailable or invalid");
        return now;
    }

    private static long readClock(Context c,int boot,long elapsed,boolean persist) {
        if (boot<0 || elapsed<0) return -1;
        SharedPreferences p=settings(c);
        try {
            String before=p.getString("clock",null);
            long now=0;
            if (before!=null) {
                String[] fields=before.split(":");
                if (fields.length!=4 || !before.equals(clock(Integer.parseInt(fields[0]),
                        Long.parseLong(fields[1]),Long.parseLong(fields[2])))) return -1;
                int previousBoot=Integer.parseInt(fields[0]);
                long previousElapsed=Long.parseLong(fields[1]);
                now=Long.parseLong(fields[2]);
                if (previousBoot<0 || previousBoot>boot || previousElapsed<0 || now<0) return -1;
                if (previousBoot==boot) {
                    if (elapsed<previousElapsed) return -1;
                    now=Math.addExact(now,elapsed-previousElapsed);
                    // A recent same-boot anchor gives the exact logical time
                    // without a second synchronous write on every swipe.
                    if (!persist && elapsed-previousElapsed<TimeUnit.HOURS.toMillis(1)) return now;
                }
            }
            String next=clock(boot,elapsed,now);
            if (next.equals(before)||p.edit().putString("clock",next).commit()) return now;
            Log.e("History","Clock commit failed");
            if (!p.edit().putString("clock",before).commit()) Log.e("History","Clock rollback failed");
        } catch (NumberFormatException|ArithmeticException|ClassCastException invalid) {
            return -1;
        }
        return -1;
    }

    private static String clock(int boot,long elapsed,long now) {
        String value=boot+":"+elapsed+":"+now;
        return value+":"+value.hashCode();
    }

    static void clear(JSONObject record) {
        record.remove("historyPendingDays");
        record.remove("historyStart");
        record.remove("historyDays");
        record.remove("historyExpiry");
    }

    static void stamp(JSONObject record,long start,int days) throws JSONException {
        record.put("historyStart",start);
        record.put("historyDays",days);
        record.put("historyExpiry",days==0?0:Math.addExact(start,days*DAY));
    }

    static boolean isMarker(String id) { return id.startsWith("expired:"); }

    static String marker(String id) {
        try {
            byte[] digest=java.security.MessageDigest.getInstance("SHA-256")
                    .digest(id.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return "expired:"+android.util.Base64.encodeToString(digest,android.util.Base64.NO_WRAP);
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static long number(JSONObject record,String name) {
        Object value=record.opt(name);
        return value instanceof Integer || value instanceof Long ? ((Number)value).longValue() : -1;
    }

    private static boolean expired(JSONObject record,long now) {
        long days=number(record,"historyDays");
        long start=number(record,"historyStart");
        long expiry=number(record,"historyExpiry");
        return days>0 && days<=30 && validDays((int)days) && start>=0 &&
                expiry>start && expiry-start==days*DAY && now>=expiry;
    }

    private static String sourceKey(String id) {
        int end=id.length();
        for (int i=0;i<3;i++) {
            int split=id.lastIndexOf('|',end-1);
            if (split<=0) return null;
            Long.parseLong(id.substring(split+1,end));
            end=split;
        }
        return id.substring(0,end);
    }

    static boolean run(Context c,Set<String> activeKeys,int boot,long elapsed) {
        return run(c,activeKeys,boot,()->elapsed,()->true,()->true);
    }

    private static boolean run(Context c,Set<String> activeKeys,int boot,java.util.function.LongSupplier elapsed,
                               BooleanSupplier connected,BooleanSupplier running) {
        if (!running.getAsBoolean()) return false;
        SharedPreferences inbox=Store.prefs(c);
        // A pending transition must already exist when its grace period begins.
        // Later writes are excluded by the snapshot and raw equality check.
        Map<String,?> snapshot=inbox.getAll();
        long now;
        synchronized (Store.class) {
            if (!running.getAsBoolean()) return false;
            now=checkpoint(c,boot,elapsed.getAsLong());
        }
        if (now<0) return false;
        Map<String,String> originals=new HashMap<>();
        Map<String,String> migrated=new HashMap<>();
        Map<String,String> markers=new HashMap<>();
        for (Map.Entry<String,?> entry:snapshot.entrySet()) {
            if (!running.getAsBoolean()) return false;
            String id=entry.getKey();
            if (!(entry.getValue() instanceof String raw) || !raw.contains("\"hidden\"")) continue;
            try {
                JSONObject record=new JSONObject(raw);
                if (!"hidden".equals(record.opt("state")) || !raw.equals(record.toString())
                        || !(record.opt("title") instanceof String) || !(record.opt("body") instanceof String)
                        || !(record.opt("pkg") instanceof String pkg) || pkg.isEmpty()
                        || number(record,"time")<0 || record.has("due")) continue;
                if (!record.has("historyStart") && !record.has("historyDays") && !record.has("historyExpiry")) {
                    long days=record.has("historyPendingDays")?number(record,"historyPendingDays"):3;
                    if (days<=0 || days>30 || !validDays((int)days)) continue;
                    record.remove("historyPendingDays");
                    stamp(record,now,(int)days);
                    migrated.put(id,record.toString());
                } else {
                    if (record.has("historyPendingDays") || activeKeys==null || !expired(record,now)) continue;
                    String key=sourceKey(id);
                    if (key==null || activeKeys.contains(key)) continue;
                    markers.put(id,marker(id));
                }
                originals.put(id,raw);
            } catch (JSONException|NumberFormatException|ArithmeticException invalid) {
                // Leave ambiguous records untouched.
            }
        }
        if (originals.isEmpty()) return true;
        synchronized (Store.class) {
            boolean allow=Store.retentionDays(c)>0 && connected.getAsBoolean();
            SharedPreferences.Editor edit=inbox.edit();
            SharedPreferences.Editor rollback=inbox.edit();
            int changes=0;
            for (Map.Entry<String,String> item:originals.entrySet()) {
                if (!running.getAsBoolean()) return false;
                String id=item.getKey();
                // Raw equality checks state, revision and deadline together.
                if (Store.protectedId(id) || !item.getValue().equals(inbox.getString(id,null))) continue;
                if (migrated.containsKey(id)) edit.putString(id,migrated.get(id));
                else {
                    if (!allow) continue;
                    String tombstone=markers.get(id);
                    if (inbox.contains(tombstone)) continue;
                    edit.remove(id).putString(tombstone,"{}");
                    rollback.remove(tombstone);
                }
                rollback.putString(id,item.getValue());
                changes++;
            }
            if (allow && !markers.isEmpty() && !connected.getAsBoolean()) return false;
            if (!running.getAsBoolean()) return false;
            // Once commit begins, finish any necessary rollback even if the job stops.
            if (changes==0 || edit.commit()) return true;
            Log.e("History","Inbox commit failed");
            if (!rollback.commit()) Log.e("History","Inbox rollback failed");
            return false;
        }
    }

    static void request(Context c) {
        long now=SystemClock.elapsedRealtime();
        if (lastRequest>=0 && now-lastRequest<60000 || !queued.compareAndSet(false,true)) return;
        Context app=c.getApplicationContext();
        worker.execute(()->{
            try {
                JobScheduler jobs=app.getSystemService(JobScheduler.class);
                if (jobs.getPendingJob(JOB)==null && jobs.schedule(new JobInfo.Builder(JOB,
                        new ComponentName(app,HistoryCleanup.class)).setPeriodic(TimeUnit.HOURS.toMillis(6))
                        .setPersisted(true).build())!=JobScheduler.RESULT_SUCCESS)
                    Log.w("History","Scheduling failed");
            } catch (RuntimeException e) { Log.w("History","Scheduler unavailable",e); }
            try {
                if (clean(app,()->true)) lastRequest=SystemClock.elapsedRealtime();
            } finally { queued.set(false); }
        });
    }

    private static boolean clean(Context c,BooleanSupplier running) {
        if (!running.getAsBoolean()) return false;
        try {
            long epoch=InboxListener.sourceEpoch.get();
            Set<String> keys=InboxListener.activeKeys();
            return run(c,keys,boot(c),SystemClock::elapsedRealtime,
                    ()->InboxListener.isConnected() && epoch==InboxListener.sourceEpoch.get(),running);
        } catch (RuntimeException e) {
            Log.w("History","Cleanup deferred",e);
            return false;
        }
    }

    // A single periodic job ID. Start, stop and completion are serialized on main.
    private volatile JobParameters current;

    @Override public boolean onStartJob(JobParameters params) {
        current=params;
        worker.execute(()->{
            boolean success=clean(this,()->current==params);
            new android.os.Handler(getMainLooper()).post(()->{
                if (current!=params) return;
                current=null;
                jobFinished(params,!success);
            });
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        current=null;
        return true;
    }
}
