package tn.kpa.service;

import android.app.*;
import android.content.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** إشعار قبل كل موعد بربع ساعة، حتى والتطبيق مسكر. */
public class Reminder extends BroadcastReceiver {
  static void schedule(Context c) {
    AlarmManager am = c.getSystemService(AlarmManager.class);
    SharedPreferences state = c.getSharedPreferences("kpa_reminders", 0);
    Set<String> old = state.getStringSet("set", new HashSet<>()), now = new HashSet<>();
    Set<String> done = state.getStringSet("done", new HashSet<>());
    try {
      JSONArray a = new JSONArray(c.getSharedPreferences("kpa", 0).getString("a", "[]"));
      JSONArray notes = new JSONArray(c.getSharedPreferences("kpa", 0).getString("notes", "[]"));
      for (int i = 0; i < notes.length(); i++) a.put(notes.get(i));
      for (int i = 0; i < a.length(); i++) {
        JSONObject o = a.getJSONObject(i);
        long at = o.optLong("at");
        String key = at + "|" + o.optString("title");
        if (at <= System.currentTimeMillis() || done.contains(key)) continue;
        now.add(key);
        long when = Math.max(at - (o.optString("title").startsWith("📝") ? 0 : 900000), System.currentTimeMillis() + 2000);
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
          am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, intent(c, key));
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, intent(c, key));
      }
    } catch (JSONException e) { return; }
    for (String key : old) if (!now.contains(key)) am.cancel(intent(c, key));
    state.edit().putStringSet("set", now).apply();
  }

  private static PendingIntent intent(Context c, String key) {
    Intent i = new Intent(c, Reminder.class).setData(android.net.Uri.fromParts("kpa", key, null)).putExtra("key", key);
    return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  @Override public void onReceive(Context c, Intent i) {
    String key = i.getStringExtra("key");
    if (key == null) { schedule(c); return; } // بعد إعادة تشغيل الهاتف أو تحديث التطبيق
    int cut = key.indexOf('|');
    String when = new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date(Long.parseLong(key.substring(0, cut))));
    boolean note = key.substring(cut + 1).startsWith("📝");
    NotificationManager n = c.getSystemService(NotificationManager.class);
    n.createNotificationChannel(new NotificationChannel("remind", "تذكير المواعيد", NotificationManager.IMPORTANCE_HIGH));
    if (note) n.createNotificationChannel(new NotificationChannel("note", "تذكير الملاحظات", NotificationManager.IMPORTANCE_LOW));
    n.notify(key.hashCode(), new Notification.Builder(c, note ? "note" : "remind")
        .setSmallIcon(android.R.drawable.ic_popup_reminder)
        .setContentTitle((note ? "ملاحظة " : "موعد ") + when).setContentText(key.substring(cut + 1)).setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
        .build());
    SharedPreferences state = c.getSharedPreferences("kpa_reminders", 0);
    Set<String> done = new HashSet<>(state.getStringSet("done", new HashSet<>()));
    done.add(key);
    state.edit().putStringSet("done", done).apply();
    if (!note && !ListenService.running && c.getSharedPreferences("kpa", 0).getBoolean("voice", true)
        && c.getSystemService(android.media.AudioManager.class).getRingerMode() == android.media.AudioManager.RINGER_MODE_NORMAL)
      speak(c.getApplicationContext(), "تذكير. عندك موعد على الساعة " + when + ". " + key.substring(cut + 1));
  }

  /** محاولة قدر الإمكان: النظام يعطي المستقبل بضع ثواني فقط. */
  private void speak(Context c, String text) {
    PendingResult pending = goAsync();
    android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    android.speech.tts.TextToSpeech[] tts = new android.speech.tts.TextToSpeech[1];
    boolean[] closed = {false};
    Runnable end = () -> { if (closed[0]) return; closed[0] = true; tts[0].shutdown(); pending.finish(); };
    tts[0] = new android.speech.tts.TextToSpeech(c, status -> h.post(() -> {
      if (status != android.speech.tts.TextToSpeech.SUCCESS) { end.run(); return; }
      tts[0].setLanguage(new Locale("ar"));
      tts[0].setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
        public void onStart(String id) {}
        public void onDone(String id) { h.post(end); }
        public void onError(String id) { h.post(end); }
      });
      tts[0].speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "r");
    }));
    h.postDelayed(end, 9000);
  }
}
