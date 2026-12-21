package com.respoi.app;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class StoreInstrumentation extends Instrumentation {
    private static final int TEST_COUNT = 16;
    private boolean failed;
    private boolean swipeFixture;
    private boolean swipeOnly;
    private boolean retentionOnly;
    private boolean retentionUiOnly;
    private boolean renderOnly;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        swipeOnly = "true".equals(arguments.getString("swipeOnly"));
        retentionOnly = "true".equals(arguments.getString("retentionOnly"));
        retentionUiOnly = "true".equals(arguments.getString("retentionUiOnly"));
        renderOnly = "true".equals(arguments.getString("renderOnly"));
        swipeFixture = swipeOnly || "true".equals(arguments.getString("swipeFixture"));
        start();
    }

    @Override
    public void onStart() {
        if (!swipeOnly && !renderOnly && !retentionUiOnly) {
        runCase("retentionPendingClock", 14, this::retentionPendingClock);
        runCase("retentionOptions", 15, this::retentionOptions);
        runCase("retentionTombstoneAndUndo", 16, this::retentionTombstoneAndUndo);
        runCase("retentionClockReboot", 11, this::retentionClockReboot);
        runCase("retentionCorruptRecords", 12, this::retentionCorruptRecords);
        runCase("retentionFailedCommit", 13, this::retentionFailedCommit);
        runCase("retentionMigrationGrace", 8, this::retentionMigrationGrace);
        runCase("retentionSettingsAndRestore", 9, this::retentionSettingsAndRestore);
        runCase("retentionProtectedRecords", 10, this::retentionProtectedRecords);
        if (!retentionOnly) {
        runCase("openMovesUnchangedItemToHistory", 1, this::openMovesUnchangedItemToHistory);
        runCase("openPreservesInterveningDecision", 2, this::openPreservesInterveningDecision);
        runCase("bulkChangePreservesChannelOverrides", 3, this::bulkChangePreservesChannelOverrides);
        runCase("failedAddLeavesNoRecord", 4, this::failedAddLeavesNoRecord);
        runCase("failedOpenCompletionRestoresOriginalRecord", 5, this::failedOpenCompletionRestoresOriginalRecord);
        runCase("failedBulkChangeRestoresPreviousRules", 6, this::failedBulkChangeRestoresPreviousRules);
        runCase("failedFullBodyUpdateRestoresOriginalRecord", 7, this::failedFullBodyUpdateRestoresOriginalRecord);
        }
        }
        if (retentionUiOnly) runRetentionUi();
        if (swipeFixture && !renderOnly && !retentionUiOnly) runSwipeChecks();
        if (renderOnly) runRenderChecks();
        Bundle result = new Bundle();
        result.putString("stream", failed ? "\nStore checks failed.\n" : "\nOK (" + ((retentionUiOnly ? 1 : swipeOnly || renderOnly ? 0 : retentionOnly ? TEST_COUNT - 7 : TEST_COUNT) + (swipeFixture && !renderOnly ? 1 : 0) + (renderOnly ? 1 : 0)) + " tests)\n");
        finish(Activity.RESULT_OK, result);
    }

    private void runCase(String name, int current, TestCase test) {
        Bundle status = new Bundle();
        status.putString("id", "StoreInstrumentation");
        status.putString("class", getClass().getName());
        status.putString("test", name);
        status.putInt("numtests", TEST_COUNT);
        status.putInt("current", current);
        sendStatus(1, status);

        Context target = getTargetContext();
        String prefix = UUID.randomUUID() + "-";
        Context isolated = new ContextWrapper(target) {
            @Override
            public SharedPreferences getSharedPreferences(String name, int mode) {
                return super.getSharedPreferences(prefix + name, mode);
            }
        };
        try {
            test.run(isolated);
            sendStatus(0, status);
        } catch (AssertionError | Exception error) {
            failed = true;
            status.putString("stack", android.util.Log.getStackTraceString(error));
            sendStatus(-2, status);
        } finally {
            target.deleteSharedPreferences(prefix + "inbox");
            target.deleteSharedPreferences(prefix + "rules");
            target.deleteSharedPreferences(prefix + "history");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @FunctionalInterface
    private interface TestCase {
        void run(Context context) throws Exception;
    }

    private static final long DAY = 86400000L;

    private void runRetentionUi() {
        Context c=getTargetContext();
        String id="undo-ui-"+UUID.randomUUID()+"|123|0|0";
        String other="undo-ui-"+UUID.randomUUID()+"|123|0|0";
        MainActivity activity=null;
        try {
            check(android.os.Build.FINGERPRINT.contains("generic") || android.os.Build.FINGERPRINT.contains("emulator")
                    || ("ranchu".equals(android.os.Build.HARDWARE) && android.os.Build.PRODUCT.startsWith("sdk_")),"disposable emulator required");
            check(Store.prefs(c).getAll().isEmpty(),"empty inbox required");
            check(Store.add(c,id,"synthetic","body","fixture.pkg","channel"),"add fixture");
            check(Store.add(c,other,"synthetic other","body","fixture.pkg","channel"),"add other fixture");
            activity=launchMain();
            MainActivity a=activity;
            runOnMainSync(()->{
                a.decide(id,"saved"); a.decide(id,"hidden"); a.decide(id,"later");
                a.restore(); check("hidden".equals(Store.get(c,id).optString("state")),"first undo");
                a.restore(); check("saved".equals(Store.get(c,id).optString("state")),"second undo");
                a.restore(); check("new".equals(Store.get(c,id).optString("state")),"third undo");
                a.decide(id,"saved"); a.decide(id,"hidden"); a.restore();
                a.decide(id,"later"); a.restore(); a.restore();
                check("new".equals(Store.get(c,id).optString("state")),"branch undo");
                a.decide(other,"saved");
                a.decide(id,"saved");
                Store.decide(c,id,"new"); Store.decide(c,id,"saved");
                a.restore(); check("saved".equals(Store.get(c,id).optString("state")),"ABA changed item");
                check("saved".equals(Store.get(c,other).optString("state")),"invalid undo changed unrelated item");
            });
        } catch (AssertionError | Exception error) {
            failed=true; android.util.Log.e("StoreInstrumentation","Undo UI test failed",error);
        } finally {
            if (activity!=null) finishActivity(activity);
            Store.prefs(c).edit().remove(id).remove(other).commit();
        }
    }

    private void retentionPendingClock(Context c) {
        String id="pending|123|0|0";
        check(Store.add(c,id,"title","body","pkg","channel"),"add pending");
        check(Store.setRetentionDays(c,7),"set seven days");
        check(Store.decide(c,id,"hidden",-1,100),"decision with unavailable clock");
        check(Store.get(c,id).optInt("historyPendingDays",-1)==7,"pending selection");
        check(Store.setRetentionDays(c,1),"change setting");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100),"anchor pending");
        check(Store.get(c,id).optInt("historyDays",-1)==7,"pending selection changed");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100+DAY),"early cleanup");
        check(Store.prefs(c).contains(id),"pending item expired early");
    }

    private void retentionOptions(Context c) {
        for (int days : new int[]{0,1,3,7,30}) {
            check(Store.setRetentionDays(c,days),"set option " + days);
            String id="option"+days+"|123|0|0";
            check(Store.add(c,id,"title","body","pkg","channel"),"add option");
            check(Store.decide(c,id,"hidden",1,100),"trash option");
            check(Store.get(c,id).optInt("historyDays",-1)==days,"stored option");
        }
    }

    private void retentionTombstoneAndUndo(Context c) {
        String id="undo|123|0|0";
        check(Store.add(c,id,"title","body","pkg","channel"),"add undo");
        check(Store.decide(c,id,"hidden",1,100),"trash undo");
        long revision=Store.get(c,id).optLong("revision",-1);
        check(Store.restore(c,id,"hidden",revision,"new")==Store.OpenTransition.CHANGED,"restore");
        check(Store.restore(c,id,"hidden",revision,"new")==Store.OpenTransition.UNCHANGED,"repeated undo changed record");
        check(Store.setRetentionDays(c,1),"set retention");
        check(Store.decide(c,id,"hidden",1,100),"retrash");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100+2*DAY),"cleanup");
        check(!Store.prefs(c).contains(id),"not deleted");
        check(!Store.add(c,id,"title","body","pkg","channel"),"same identity reappeared");
        check(Store.add(c,"undo|124|0|0","title","body","pkg","channel"),"new identity suppressed");
    }

    private void retentionClockReboot(Context c) {
        check(HistoryCleanup.checkpoint(c,1,100)==0,"initial clock");
        check(HistoryCleanup.checkpoint(c,1,100+DAY)==DAY,"same boot interval");
        check(HistoryCleanup.checkpoint(c,2,50)==DAY,"reboot must not credit unobserved time");
        check(HistoryCleanup.checkpoint(c,2,49)<0,"backward monotonic clock must fail closed");
        check(HistoryCleanup.checkpoint(c,2,50+DAY)==2*DAY,"new boot interval");
        check(HistoryCleanup.checkpoint(c,1,100+3*DAY)<0,"older boot must fail closed");
    }

    private void retentionCorruptRecords(Context c) throws Exception {
        String malformed="malformed|123|0|0", missing="missing|123|0|0", invalid="invalid|123|0|0";
        check(Store.add(c,missing,"title","body","pkg","channel"),"add missing");
        check(Store.add(c,invalid,"title","body","pkg","channel"),"add invalid");
        var a=Store.get(c,missing); a.put("state","hidden"); a.put("historyDays",1);
        var b=Store.get(c,invalid); b.put("state","hidden");
        b.put("historyDays",1); b.put("historyStart",0); b.put("historyExpiry","invalid");
        check(Store.prefs(c).edit().putString(malformed,"{\"state\":\"hidden\"")
                .putString(missing,a.toString()).putString(invalid,b.toString()).commit(),"write corrupt records");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100),"initialize");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100+40*DAY),"cleanup corrupt records");
        check(Store.prefs(c).contains(malformed) && Store.prefs(c).contains(missing)
                && Store.prefs(c).contains(invalid),"corrupt record deleted");
    }

    private void retentionFailedCommit(Context c) {
        String id="failure|123|0|0";
        check(Store.add(c,id,"title","body","pkg","channel"),"add");
        check(Store.setRetentionDays(c,1),"set one day");
        check(Store.decide(c,id,"hidden",1,100),"trash");
        check(!HistoryCleanup.run(failNextCommit(c,"inbox"),java.util.Collections.emptySet(),1,100+2*DAY),"failed write reported success");
        check(Store.prefs(c).contains(id),"failed deletion did not restore item");
        check(!Store.prefs(c).contains(HistoryCleanup.marker(id)),"failed deletion left tombstone");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100+2*DAY),"retry failed");
        check(!Store.prefs(c).contains(id),"retry did not delete item");
    }

    private void retentionMigrationGrace(Context c) throws Exception {
        String id = "legacy|123|0|0";
        check(Store.add(c,id,"title","body","pkg","channel"),"add legacy");
        var record = Store.get(c,id);
        record.put("state","hidden");
        check(Store.prefs(c).edit().putString(id,record.toString()).commit(),"write legacy");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100),"migrate");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100+3*DAY-1),"before boundary");
        check(Store.prefs(c).contains(id),"legacy deleted before three days");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100+3*DAY),"at boundary");
        check(!Store.prefs(c).contains(id),"legacy not deleted after grace");
    }

    private void retentionSettingsAndRestore(Context c) throws Exception {
        check(Store.retentionDays(c)==3,"default retention");
        String id="settings|123|0|0";
        check(Store.add(c,id,"title","body","pkg","channel"),"add");
        check(Store.setRetentionDays(c,1),"set one day");
        check(Store.decide(c,id,"hidden",1,100),"trash");
        check(Store.setRetentionDays(c,7),"set seven days");
        check(Store.get(c,id).optInt("historyDays")==1,"existing deadline changed");
        check(Store.decide(c,id,"new",1,200),"restore");
        check(Store.decide(c,id,"hidden",1,300),"retrash");
        check(Store.get(c,id).optInt("historyDays")==7,"retrash uses current setting");
        check(Store.setRetentionDays(c,0),"disable");
        check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,300+8*DAY),"disabled cleanup");
        check(Store.prefs(c).contains(id),"off deleted history");
    }

    private void retentionProtectedRecords(Context c) throws Exception {
        String id="protected|123|0|0";
        check(Store.add(c,id,"title","body","pkg","channel"),"add");
        check(Store.setRetentionDays(c,1),"set retention");
        check(Store.decide(c,id,"hidden",1,100),"trash");
        Store.protect(id);
        try {
            check(HistoryCleanup.run(c,java.util.Collections.emptySet(),1,100+2*DAY),"cleanup");
            check(Store.prefs(c).contains(id),"undo protected record deleted");
        } finally { Store.release(id); }
        check(HistoryCleanup.run(c,java.util.Collections.singleton("protected"),1,100+2*DAY),"active cleanup");
        check(Store.prefs(c).contains(id),"active notification deleted");
        check(HistoryCleanup.run(c,null,1,100+2*DAY),"disconnected cleanup");
        check(Store.prefs(c).contains(id),"disconnected notification deleted");
    }

    private void openMovesUnchangedItemToHistory(Context context) {
        check(Store.add(context, "item", "Title", "Body", "first.app", "regular"),
                "Failed to create the notification");
        var token = Store.openRevision(context, "item");
        check(Store.updateFullBody(context, "item", "Updated full body"),
                "Failed to update notification details");
        check(Store.completeOpen(context, "item", token) == Store.OpenTransition.CHANGED,
                "Expected completion to report a state change");

        var record = Store.get(context, "item");
        check("hidden".equals(record.optString("state")), "Expected the item in history");
        check("Updated full body".equals(record.optString("fullBody")),
                "Expected the updated notification details to survive");
    }

    private void openPreservesInterveningDecision(Context context) {
        check(Store.add(context, "item", "Title", "Body", "first.app", "regular"),
                "Failed to create the notification");
        var token = Store.openRevision(context, "item");
        check(Store.decide(context, "item", "saved"), "Failed to save the notification");
        check(Store.completeOpen(context, "item", token) == Store.OpenTransition.UNCHANGED,
                "Expected a stale completion to report no state change");
        check("saved".equals(Store.get(context, "item").optString("state")),
                "Open completion replaced a newer save");

        check(Store.decide(context, "item", "new"), "Failed to restore the notification");
        token = Store.openRevision(context, "item");
        check(Store.decide(context, "item", "saved"), "Failed to save the notification again");
        check(Store.decide(context, "item", "new"), "Failed to restore the notification again");
        check(Store.completeOpen(context, "item", token) == Store.OpenTransition.UNCHANGED,
                "Expected a stale completion after restore to report no state change");
        check("new".equals(Store.get(context, "item").optString("state")),
                "Open completion replaced a newer restore");
    }

    private void bulkChangePreservesChannelOverrides(Context context) {
        check(Store.rules(context).edit()
                .putString("first.app", "record")
                .putString("first.app|explicit", "original")
                .putString("unselected.app", "record")
                .commit(), "Failed to set up the rules");
        check(Store.add(context, "item", "Title", "Body", "first.app", "regular"),
                "Failed to create an inbox item");
        var inboxBefore = Store.prefs(context).getAll();

        check(Store.setAppModes(context, Arrays.asList("first.app", "second.app"), Store.MODE_TEMPORARY),
                "Bulk update failed");
        check("original".equals(Store.mode(context, "first.app", "explicit")),
                "Bulk update replaced a channel override");
        check(Store.MODE_TEMPORARY.equals(Store.mode(context, "first.app", "regular")),
                "An inherited channel must use the updated app setting");
        check(Store.MODE_TEMPORARY.equals(Store.mode(context, "second.app", "future")),
                "A new channel must use the updated app setting");
        check("record".equals(Store.mode(context, "unselected.app", "regular")),
                "Bulk update affected an unselected app");
        check(inboxBefore.equals(Store.prefs(context).getAll()),
                "Bulk update changed existing inbox items");
    }

    private void failedAddLeavesNoRecord(Context context) {
        Context failing = failNextCommit(context, "inbox");
        check(!Store.add(failing, "item", "Title", "Body", "first.app", "regular"),
                "A failed insert must report failure");
        check(!Store.prefs(context).contains("item"), "Failed insert left a record behind");
        check(Store.add(context, "item", "Title", "Body", "first.app", "regular"),
                "Expected to be able to retry the insert");
    }

    private void failedOpenCompletionRestoresOriginalRecord(Context context) {
        check(Store.add(context, "item", "Title", "Body", "first.app", "regular"),
                "Failed to create the notification");
        String before = Store.prefs(context).getString("item", null);
        long revision = Store.openRevision(context, "item");
        check(Store.completeOpen(failNextCommit(context, "inbox"), "item", revision)
                        == Store.OpenTransition.SAVE_FAILED,
                "Expected open completion to report the write failure");
        check(before.equals(Store.prefs(context).getString("item", null)),
                "Failed history move changed the original record");
    }

    private void failedBulkChangeRestoresPreviousRules(Context context) {
        check(Store.rules(context).edit().putString("first.app", "record")
                .putString("first.app|explicit", "original").commit(), "Failed to set up rules");
        var before = Store.rules(context).getAll();
        check(!Store.setAppModes(failNextCommit(context, "rules"),
                Arrays.asList("first.app", "second.app"), Store.MODE_TEMPORARY),
                "A failed bulk update must report failure");
        check(before.equals(Store.rules(context).getAll()),
                "Failed bulk update did not restore both the existing and absent settings");
    }

    private void failedFullBodyUpdateRestoresOriginalRecord(Context context) {
        check(Store.add(context, "item", "Title", "Body", "first.app", "regular", "Prior full body"),
                "Failed to create the notification");
        String before = Store.prefs(context).getString("item", null);
        Context failing = failNextCommit(context, "inbox");
        check(!Store.updateFullBody(failing, "item", "Updated full body"),
                "A failed full-body update must report failure");
        check(before.equals(Store.prefs(context).getString("item", null)),
                "Failed full-body update changed the original record");
        check(Store.updateFullBody(failing, "item", "Updated full body"),
                "Expected to be able to retry the full-body update");
        check("Updated full body".equals(Store.get(context, "item").optString("fullBody")),
                "Expected the retried update to store the new full body");
    }

    private void runRenderChecks() {
        Context context = getTargetContext();
        Bundle status = new Bundle();
        status.putString("id", "RenderFixture");
        status.putString("class", getClass().getName());
        status.putString("test", "filteredRender");
        sendStatus(1, status);
        String prefix = "render-fixture-" + UUID.randomUUID() + "-";
        java.util.List<String> keys = new java.util.ArrayList<>();
        MainActivity activity = null;
        try {
            check(android.os.Build.FINGERPRINT.contains("generic")
                    || android.os.Build.FINGERPRINT.contains("emulator")
                    || ("ranchu".equals(android.os.Build.HARDWARE)
                        && android.os.Build.PRODUCT.startsWith("sdk_")), "Render fixture requires an emulator");
            check(Store.prefs(context).getAll().isEmpty(), "Render fixture requires an empty inbox");
            android.app.NotificationManager manager = context.getSystemService(android.app.NotificationManager.class);
            for (android.service.notification.StatusBarNotification notification : manager.getActiveNotifications()) {
                check(!(notification.getId() == 30002 && "inbox_summary".equals(notification.getTag())),
                        "Render fixture requires no active summary notification");
            }
            java.util.concurrent.atomic.AtomicInteger inboxReads = new java.util.concurrent.atomic.AtomicInteger();
            Context observing = new ContextWrapper(context) {
                @Override
                public SharedPreferences getSharedPreferences(String name, int mode) {
                    if ("inbox".equals(name)) inboxReads.incrementAndGet();
                    return super.getSharedPreferences(name, mode);
                }
            };
            SummaryNotification.update(observing, false);
            check(inboxReads.get() == 0, "Inactive summary read the inbox");
            SharedPreferences.Editor editor = Store.prefs(context).edit();
            for (int i = 0; i < 403; i++) {
                String id = prefix + i;
                keys.add(id);
                String state = i < 3 ? "new" : "hidden";
                org.json.JSONObject record = new org.json.JSONObject();
                record.put("title", "Fixture " + i);
                record.put("body", "Body");
                record.put("pkg", "fixture.app");
                record.put("state", state);
                record.put("time", i < 3 ? i + 1 : 500);
                editor.putString(id, record.toString());
            }
            String malformed = prefix + "malformed";
            keys.add(malformed);
            editor.putString(malformed, "{broken");
            check(editor.commit(), "Could not insert render fixture");
            activity = launchMain();
            MainActivity current = activity;
            runOnMainSync(() -> {
                check(current.rows.getChildCount() == 3, "Hidden or malformed records appeared in new tab");
                check(hasText(current.rows.getChildAt(0), "Fixture 2"), "Newest item is not first");
                check(hasText(current.rows.getChildAt(1), "Fixture 1"), "Middle item is out of order");
                check(hasText(current.rows.getChildAt(2), "Fixture 0"), "Oldest item is not last");
                check(hasText(current.root, "未処理 3件"), "New count includes hidden history");
                current.selected = prefix + "3";
                current.render();
                check(current.rows.getChildCount() == 6, "Selected item and details are missing");
                check((prefix + "3").equals(current.rows.getChildAt(0).getTag()), "Selected card ID is incorrect");
                check((prefix + "2").equals(current.rows.getChildAt(3).getTag()), "Newest new card ID is incorrect");
                check((prefix + "1").equals(current.rows.getChildAt(4).getTag()), "Middle new card ID is incorrect");
                check((prefix + "0").equals(current.rows.getChildAt(5).getTag()), "Oldest new card ID is incorrect");
                check(hasText(current.rows.getChildAt(0), "Fixture 3"), "Selected item is not ordered by time");
                check(hasText(current.root, "未処理 3件"), "Selection changed new count");
            });
            sendStatus(0, status);
        } catch (AssertionError | Exception error) {
            failed = true;
            status.putString("stack", android.util.Log.getStackTraceString(error));
            sendStatus(-2, status);
        } finally {
            if (activity != null) finishActivity(activity);
            SharedPreferences.Editor editor = Store.prefs(context).edit();
            for (String key : keys) editor.remove(key);
            if (!editor.commit()) failed = true;
        }
    }

    private static boolean hasText(View view, String text) {
        if (view instanceof android.widget.TextView
                && text.contentEquals(((android.widget.TextView) view).getText())) return true;
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasText(group.getChildAt(i), text)) return true;
            }
        }
        return false;
    }

    // Run only on a disposable emulator with -e swipeFixture true.
    private void runSwipeChecks() {
        Context context = getTargetContext();
        Bundle status = new Bundle();
        status.putString("id", "SwipeFixture");
        status.putString("class", getClass().getName());
        status.putString("test", "blankAreaGestures");
        sendStatus(1, status);
        java.util.List<String> ids = new java.util.ArrayList<>();
        MainActivity activity = null;
        try {
            check(android.os.Build.FINGERPRINT.contains("generic")
                    || android.os.Build.FINGERPRINT.contains("emulator")
                    || ("ranchu".equals(android.os.Build.HARDWARE)
                        && android.os.Build.PRODUCT.startsWith("sdk_")),
                    "Swipe fixture requires an emulator");
            check(Store.prefs(context).getAll().isEmpty(), "Swipe fixture requires an empty inbox");
            activity = launchMain();
            gesture(activity, false, 0, 40, false);
            check(!activity.isFinishing(), "Short swipe closed the activity");
            gesture(activity, false, 0, 100, true);
            check(!activity.isFinishing(), "Cancelled swipe closed the activity");
            gesture(activity, false, 100, 20, false);
            check(!activity.isFinishing(), "Horizontal swipe closed the activity");
            gesture(activity, false, 0, -100, false);
            check(!activity.isFinishing(), "Downward swipe closed the activity");
            gesture(activity, false, 0, 100, false);
            check(activity.isFinishing(), "Upward swipe in empty area did not close");
            finishActivity(activity);
            activity = null;

            for (int i = 0; i < 30; i++) {
                String id = "swipe-fixture-" + UUID.randomUUID();
                ids.add(id);
                check(Store.add(context, id, "Fixture " + i, "Body", "fixture.app", "test"),
                        "Could not insert fixture");
            }
            activity = launchMain();
            check(activity.scroll.canScrollVertically(1), "Fixture must be scrollable");
            gesture(activity, true, 0, 100, false);
            check(!activity.isFinishing(), "Card swipe closed the activity");
            // The narrow margin belongs to the scroll view but is outside each card.
            gestureInCardGap(activity);
            check(!activity.isFinishing(), "Scrollable blank swipe closed the activity");
            MainActivity settingsActivity = activity;
            runOnMainSync(() -> settingsActivity.settings(0));
            waitForIdleSync();
            gestureOnView(activity, activity.root.getChildAt(0), 0, 100);
            check(!activity.isFinishing(), "Settings swipe closed the activity");
            sendStatus(0, status);
        } catch (AssertionError | Exception error) {
            failed = true;
            status.putString("stack", android.util.Log.getStackTraceString(error));
            sendStatus(-2, status);
        } finally {
            if (activity != null) finishActivity(activity);
            SharedPreferences.Editor editor = Store.prefs(context).edit();
            for (String id : ids) editor.remove(id);
            if (!editor.commit()) failed = true;
        }
    }

    private MainActivity launchMain() {
        Intent intent = new Intent(getTargetContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        MainActivity activity = (MainActivity) startActivitySync(intent);
        waitForIdleSync();
        return activity;
    }

    private void finishActivity(MainActivity activity) {
        runOnMainSync(activity::finish);
        waitForIdleSync();
    }

    private void gestureInCardGap(MainActivity activity) {
        runOnMainSync(() -> {
            check(activity.scroll.canScrollVertically(1), "List must scroll at gesture start");
            View first = activity.rows.getChildAt(0);
            View second = activity.rows.getChildAt(1);
            int[] a = new int[2];
            int[] b = new int[2];
            int[] viewport = new int[2];
            first.getLocationInWindow(a);
            second.getLocationInWindow(b);
            activity.scroll.getLocationInWindow(viewport);
            float y = (a[1] + first.getHeight() + b[1]) / 2f;
            check(y > a[1] + first.getHeight() && y < b[1], "No gap between cards");
            check(y > viewport[1] && y < viewport[1] + activity.scroll.getHeight(),
                    "Card gap is not visible");
            float x = a[0] + first.getWidth() / 2f;
            int before = activity.scroll.getScrollY();
            dispatchGesture(activity, x, y, 0,
                    100 * activity.getResources().getDisplayMetrics().density, false);
            check(activity.scroll.getScrollY() > before, "Blank swipe did not scroll the list");
        });
        waitForIdleSync();
    }

    private void gestureOnView(MainActivity activity, View view, int dxDp, int upDp) {
        runOnMainSync(() -> {
            int[] location = new int[2];
            view.getLocationInWindow(location);
            float density = activity.getResources().getDisplayMetrics().density;
            dispatchGesture(activity, location[0] + 2 * density,
                    location[1] + view.getHeight() / 2f, dxDp * density, upDp * density, false);
        });
        waitForIdleSync();
    }

    private void dispatchGesture(MainActivity activity, float x, float y,
                                 float dx, float up, boolean cancel) {
        long start = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent halfway = MotionEvent.obtain(start, start + 25, MotionEvent.ACTION_MOVE,
                x + dx / 2, y - up / 2, 0);
        MotionEvent move = MotionEvent.obtain(start, start + 50, MotionEvent.ACTION_MOVE,
                x + dx, y - up, 0);
        MotionEvent end = MotionEvent.obtain(start, start + 100,
                cancel ? MotionEvent.ACTION_CANCEL : MotionEvent.ACTION_UP, x + dx, y - up, 0);
        activity.dispatchTouchEvent(down);
        activity.dispatchTouchEvent(halfway);
        activity.dispatchTouchEvent(move);
        activity.dispatchTouchEvent(end);
        down.recycle(); halfway.recycle(); move.recycle(); end.recycle();
    }

    private void gesture(MainActivity activity, boolean card, int dxDp, int upDp, boolean cancel) {
        runOnMainSync(() -> {
            View view = card ? activity.rows.getChildAt(0) : activity.scroll;
            check(view != null && view.getHeight() > 0, "Gesture target is not laid out");
            int[] location = new int[2];
            view.getLocationInWindow(location);
            float density = activity.getResources().getDisplayMetrics().density;
            float x = card ? location[0] + view.getWidth() / 2f : location[0] + 2 * density;
            float y = card ? location[1] + view.getHeight() / 2f
                    : location[1] + view.getHeight() / 2f;
            dispatchGesture(activity, x, y, dxDp * density, upDp * density, cancel);
        });
        waitForIdleSync();
    }

    private static Context failNextCommit(Context context, String preferencesName) {
        AtomicBoolean pendingFailure = new AtomicBoolean(true);
        return new ContextWrapper(context) {
            @Override
            public SharedPreferences getSharedPreferences(String name, int mode) {
                SharedPreferences preferences = super.getSharedPreferences(name, mode);
                if (!preferencesName.equals(name)) return preferences;
                return (SharedPreferences) Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[]{SharedPreferences.class}, (proxy, method, args) -> {
                            Object result = invoke(method, preferences, args);
                            if (result instanceof SharedPreferences.Editor) {
                                return failingEditor((SharedPreferences.Editor) result, pendingFailure);
                            }
                            return result;
                        });
            }
        };
    }

    private static SharedPreferences.Editor failingEditor(SharedPreferences.Editor editor,
                                                          AtomicBoolean pendingFailure) {
        return (SharedPreferences.Editor) Proxy.newProxyInstance(StoreInstrumentation.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.Editor.class}, (proxy, method, args) -> {
                    Object result = invoke(method, editor, args);
                    // A disk write failure can be reported after the in-memory update is visible.
                    if ("commit".equals(method.getName()) && pendingFailure.getAndSet(false)) return false;
                    return result == editor ? proxy : result;
                });
    }

    private static Object invoke(Method method, Object receiver, Object[] args) throws Throwable {
        try {
            return method.invoke(receiver, args);
        } catch (InvocationTargetException failure) {
            throw failure.getCause();
        }
    }
}
