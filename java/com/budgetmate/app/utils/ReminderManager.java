package com.budgetmate.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import com.budgetmate.app.receivers.ReminderWorker;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class ReminderManager {

    public static class Alarm {
        public final String id;
        public final int hour;
        public final int minute;

        public Alarm(String id, int hour, int minute) {
            this.id     = id;
            this.hour   = hour;
            this.minute = minute;
        }

        /** e.g. "8:05 PM" */
        public String getLabel() {
            String amPm = hour >= 12 ? "PM" : "AM";
            int h12 = hour % 12 == 0 ? 12 : hour % 12;
            return String.format(java.util.Locale.getDefault(), "%d:%02d %s", h12, minute, amPm);
        }
    }

    private static final String PREFS     = "reminder_prefs";
    private static final String KEY_ALARMS = "alarms_json";
    private static final String WORK_PREFIX = "budgetmate_reminder_";

    private final Context context;
    private final SharedPreferences prefs;

    public ReminderManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs   = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Returns all saved alarms. */
    public List<Alarm> getAlarms() {
        List<Alarm> list = new ArrayList<>();
        try {
            String json = prefs.getString(KEY_ALARMS, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new Alarm(o.getString("id"), o.getInt("hour"), o.getInt("minute")));
            }
        } catch (Exception ignored) {}
        return list;
    }

    /** Add a new alarm and schedule it. Returns the new Alarm. */
    public Alarm addAlarm(int hour, int minute) {
        String id = "alarm_" + System.currentTimeMillis();
        List<Alarm> alarms = getAlarms();
        alarms.add(new Alarm(id, hour, minute));
        saveAlarms(alarms);
        scheduleWork(id, hour, minute);
        return new Alarm(id, hour, minute);
    }

    /** Remove an alarm by id and cancel its work. */
    public void removeAlarm(String id) {
        List<Alarm> alarms = getAlarms();
        alarms.removeIf(a -> a.id.equals(id));
        saveAlarms(alarms);
        WorkManager.getInstance(context).cancelUniqueWork(WORK_PREFIX + id);
    }

    /** Cancel ALL alarms and clear storage. */
    public void removeAll() {
        for (Alarm a : getAlarms()) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_PREFIX + a.id);
        }
        prefs.edit().remove(KEY_ALARMS).apply();
    }

    // ── Internal ──────────────────────────────────────────────────────────────

    private void scheduleWork(String id, int hour, int minute) {
        long delay = calculateInitialDelay(hour, minute);

        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(
                ReminderWorker.class, 1, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .addTag(WORK_PREFIX + id)
                .build();

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_PREFIX + id,
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                req
        );
    }

    private void saveAlarms(List<Alarm> alarms) {
        try {
            JSONArray arr = new JSONArray();
            for (Alarm a : alarms) {
                JSONObject o = new JSONObject();
                o.put("id",     a.id);
                o.put("hour",   a.hour);
                o.put("minute", a.minute);
                arr.put(o);
            }
            prefs.edit().putString(KEY_ALARMS, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    private long calculateInitialDelay(int hour, int minute) {
        Calendar now  = Calendar.getInstance();
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, hour);
        next.set(Calendar.MINUTE,      minute);
        next.set(Calendar.SECOND,      0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= now.getTimeInMillis()) {
            next.add(Calendar.DAY_OF_YEAR, 1);
        }
        return next.getTimeInMillis() - now.getTimeInMillis();
    }
}