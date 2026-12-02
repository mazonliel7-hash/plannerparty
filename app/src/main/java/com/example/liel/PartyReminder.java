
package com.example.liel;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

public class PartyReminder {

    private static final String PREFS_NAME = "scheduled_party_reminders";
    private static final String PREF_KEY_PREFIX = "party_";

    public static void schedule(
            Context context,
            String partyId,
            String partyName,
            String partyDate) {

        long reminderTime;

        try {
            SimpleDateFormat format = new SimpleDateFormat(
                    "dd/MM/yyyy", Locale.getDefault());
            format.setLenient(false);
            Date parsedDate = format.parse(partyDate);
            if (parsedDate == null) return;

            Calendar reminder = Calendar.getInstance();
            reminder.setTime(parsedDate);
            reminder.add(Calendar.DAY_OF_YEAR, -1);
            reminder.set(Calendar.HOUR_OF_DAY, 10);
            reminder.set(Calendar.MINUTE, 0);
            reminder.set(Calendar.SECOND, 0);
            reminder.set(Calendar.MILLISECOND, 0);
            reminderTime = reminder.getTimeInMillis();
            if (reminderTime <= System.currentTimeMillis()) return;
        } catch (ParseException e) {
            return;
        }

        Intent intent = new Intent(
                context,
                PartyReminderReceiver.class);

        intent.putExtra("partyId", partyId);
        intent.putExtra("partyName", partyName);
        intent.putExtra("partyDate", partyDate);

        PendingIntent pendingIntent =
                PendingIntent.getBroadcast(
                        context,
                        partyId.hashCode(),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE);

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(
                        Context.ALARM_SERVICE);

        if (alarmManager != null) {
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminderTime,
                    pendingIntent);
            JSONObject savedReminder = new JSONObject();
            try {
                savedReminder.put("partyName", partyName);
                savedReminder.put("partyDate", partyDate);
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(PREF_KEY_PREFIX + partyId, savedReminder.toString())
                        .apply();
            } catch (JSONException e) {
                alarmManager.cancel(pendingIntent);
            }
        }
    }

    public static void restoreScheduledReminders(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(
                PREFS_NAME, Context.MODE_PRIVATE);
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (!key.startsWith(PREF_KEY_PREFIX) || !(value instanceof String)) continue;
            String partyId = key.substring(PREF_KEY_PREFIX.length());
            try {
                JSONObject reminder = new JSONObject((String) value);
                schedule(context, partyId,
                        reminder.optString("partyName"),
                        reminder.optString("partyDate"));
            } catch (JSONException ignored) {
                preferences.edit().remove(key).apply();
            }
        }
    }

    public static void cancel(
            Context context,
            String partyId) {

        Intent intent = new Intent(
                context,
                PartyReminderReceiver.class);

        PendingIntent pendingIntent =
                PendingIntent.getBroadcast(
                        context,
                        partyId.hashCode(),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE);

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(
                        Context.ALARM_SERVICE);

        if (alarmManager != null) {
            alarmManager.cancel(pendingIntent);
        }

        pendingIntent.cancel();
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(PREF_KEY_PREFIX + partyId)
                .apply();
    }
}
