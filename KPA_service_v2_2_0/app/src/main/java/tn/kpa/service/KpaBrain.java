package tn.kpa.service;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

/**
 * KPA Brain: private, on-device learning memory.
 * It learns from explicit user corrections and app activity, but never edits
 * application code or business records by itself.
 */
final class KpaBrain {
  private final SharedPreferences prefs;
  KpaBrain(Context c) { prefs = c.getSharedPreferences("kpa_brain", Context.MODE_PRIVATE); }

  static String normalize(String s) {
    if (s == null) return "";
    return s.toLowerCase(new Locale("ar", "TN"))
      .replaceAll("[ًٌٍَُِّْـ]", "").replace('أ','ا').replace('إ','ا').replace('آ','ا')
      .replace('ة','ه').replace('ى','ي').replaceAll("[؟?.,،!؛]", " ")
      .replaceAll("\\s+", " ").trim();
  }

  synchronized void log(String action, String detail) {
    try {
      JSONArray a = new JSONArray(prefs.getString("activity", "[]"));
      a.put(new JSONObject().put("action", action).put("detail", detail == null ? "" : detail)
        .put("at", System.currentTimeMillis()));
      while (a.length() > 300) a.remove(0);
      prefs.edit().putString("activity", a.toString()).apply();
    } catch (Exception ignored) { }
  }

  synchronized void learnCorrection(String question, String correctedAnswer) {
    String q = normalize(question), answer = correctedAnswer == null ? "" : correctedAnswer.trim();
    if (q.isEmpty() || answer.isEmpty()) return;
    try {
      JSONArray a = new JSONArray(prefs.getString("lessons", "[]"));
      JSONObject lesson = new JSONObject().put("question", q).put("answer", answer)
        .put("at", System.currentTimeMillis()).put("uses", 0);
      a.put(lesson);
      while (a.length() > 200) a.remove(0);
      prefs.edit().putString("lessons", a.toString()).apply();
      log("lesson_saved", q);
    } catch (Exception ignored) { }
  }

  synchronized String recall(String question) {
    String q = normalize(question);
    try {
      JSONArray a = new JSONArray(prefs.getString("lessons", "[]"));
      for (int i = a.length() - 1; i >= 0; i--) {
        JSONObject item = a.optJSONObject(i);
        if (item != null && q.equals(item.optString("question"))) {
          item.put("uses", item.optInt("uses") + 1);
          prefs.edit().putString("lessons", a.toString()).apply();
          return item.optString("answer");
        }
      }
    } catch (Exception ignored) { }
    return null;
  }

  synchronized int lessonCount() {
    try { return new JSONArray(prefs.getString("lessons", "[]")).length(); }
    catch (Exception e) { return 0; }
  }
  synchronized int activityCount() {
    try { return new JSONArray(prefs.getString("activity", "[]")).length(); }
    catch (Exception e) { return 0; }
  }
  synchronized String summary() {
    return "ذاكرة KPA فيها " + lessonCount() + " تصحيح متعلّم و" + activityCount() +
      " حركة مسجلة. التعلم محفوظ على هذا الهاتف.";
  }
}
