package tn.kpa.service;
import android.content.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;
import org.json.*;

class Brain {
  private final SharedPreferences p;
  private JSONObject pending;
  private final Context ctx;
  Brain(Context c) { ctx = c.getApplicationContext(); p = c.getSharedPreferences("kpa", 0); }
  static String norm(String s) {
    s = Latin.toArabic(s);
    s = s.toLowerCase(Locale.ROOT).replaceAll("[\u064B-\u0652]", "").replaceAll("[أإآ]", "ا").replace('ة', 'ه').replace('ى', 'ي');
    for (int i = 0; i < 10; i++) s = s.replace((char) ('٠' + i), (char) ('0' + i));
    return s.replaceAll("[؟?.,،]", " ").replaceAll("\\s+", " ").trim();
  }
  private List<JSONObject> items() {
    List<JSONObject> l = new ArrayList<>();
    try { JSONArray a = new JSONArray(p.getString("a", "[]")); for (int i = 0; i < a.length(); i++) l.add(a.getJSONObject(i)); } catch (JSONException e) { }
    l.sort(Comparator.comparingLong(o -> o.optLong("at")));
    return l;
  }
  private void save(List<JSONObject> l) { p.edit().putString("a", new JSONArray(l).toString()).apply(); Reminder.schedule(ctx); }
  private static String fmt(JSONObject o) {
    return o.optString("title") + "، " + new SimpleDateFormat("EEEE d MMMM HH:mm", new Locale("ar", "TN")).format(new Date(o.optLong("at")));
  }
  private static String join(List<JSONObject> l) {
    if (l.isEmpty()) return "لا توجد مواعيد.";
    StringBuilder b = new StringBuilder(); for (JSONObject o : l) b.append(fmt(o)).append(".\n"); return b.toString();
  }
  String all() { return join(items()); }
  private static Calendar day(String s) {
    Calendar c = Calendar.getInstance();
    if (s.matches(".*بعد (غدوه|غدا|غد).*")) c.add(Calendar.DATE, 2);
    else if (s.matches(".*(غدوه|غدا|بكره).*")) c.add(Calendar.DATE, 1);
    else if (!s.contains("اليوم")) return null;
    return c;
  }
  private List<JSONObject> on(Calendar d) {
    List<JSONObject> r = new ArrayList<>();
    for (JSONObject o : items()) {
      Calendar x = Calendar.getInstance(); x.setTimeInMillis(o.optLong("at"));
      if (d == null ? o.optLong("at") > System.currentTimeMillis() : x.get(Calendar.YEAR) == d.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == d.get(Calendar.DAY_OF_YEAR)) r.add(o);
    }
    return r;
  }
  String run(String s) {
    Matcher learn = Pattern.compile("^تعلم ان (.+?) (?:تعني|يعني) (.+)$").matcher(s);
    if (learn.find()) { p.edit().putString("w_" + learn.group(1), learn.group(2)).apply(); Sync.add(ctx, "phrase", learn.group(1), learn.group(2)); return "تعلمت."; }
    for (Map.Entry<String, ?> e : p.getAll().entrySet())
      if (e.getKey().startsWith("w_")) s = (" " + s + " ").replace(" " + e.getKey().substring(2) + " ", " " + e.getValue() + " ").trim();
    if (pending != null) {
      JSONObject x = pending; pending = null;
      if (!s.matches("^(نعم|اي|ايه|اكيد)( .*)?$")) return "لم أحذف شيئاً.";
      List<JSONObject> l = items(); l.removeIf(o -> o.toString().equals(x.toString())); save(l); return "حذفت الموعد.";
    }
    String macro = MacroService.run(ctx, s); if (macro != null) return macro;
    String phone = Phone.run(ctx, s); if (phone != null) return phone;
    if (s.matches("^(احذف|الغ|امسح|فسخ).*")) {
      String q = s.replaceFirst("^\\S+( ال?موعد)?", "").trim();
      for (JSONObject o : items()) if (!q.isEmpty() && o.optString("title").contains(q)) { pending = o; return "هل أحذف " + fmt(o) + "؟ قل نعم أو لا."; }
      return "لم أجد هذا الموعد.";
    }
    if (s.matches("^(اضف|زيد|سجل|حط|ذكرني|موعد).*")) return add(s);
    if (s.contains("مواعيد") || s.contains("عندي")) return join(on(day(s)));
    return "لم أفهم. قل مثلا: أضف موعد مع علي غدوه الساعه 10.";
  }
  private String add(String s) {
    Matcher m = Pattern.compile("الساعه (\\d{1,2})(?:[: ](\\d{2}))?( و ?نصف| و ?ربع)?").matcher(s);
    if (!m.find()) return "في أي ساعة؟ أعد الأمر وأضف الساعه بالأرقام.";
    int h = Integer.parseInt(m.group(1)), min = m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
    if (m.group(3) != null) min = m.group(3).contains("نصف") ? 30 : 15;
    boolean pm = s.matches(".*(مساء|عشيه|ليلا|بعد الظهر|بعد الزوال).*");
    if (h < 12 && (pm || (h < 7 && !s.contains("صباح")))) h += 12;
    if (h > 23 || min > 59) return "لم أفهم الساعة.";
    String title = (s.substring(0, m.start()) + s.substring(m.end()))
        .replaceFirst("^(اضف|زيد|سجل|حط|ذكرني)", "")
        .replaceAll("بعد (غدوه|غدا|غد)|غدوه|غدا|بكره|اليوم|صباحا|صباح|مساء|عشيه|ليلا|بعد الظهر|بعد الزوال|موعد", "")
        .replaceAll("\\s+", " ").replaceAll(" (على|في)$", "").trim();
    if (title.isEmpty()) return "مع من الموعد؟ أعد الأمر كاملا.";
    Calendar d = day(s); boolean said = d != null; if (!said) d = Calendar.getInstance();
    d.set(Calendar.HOUR_OF_DAY, h); d.set(Calendar.MINUTE, min); d.set(Calendar.SECOND, 0); d.set(Calendar.MILLISECOND, 0);
    if (d.getTimeInMillis() < System.currentTimeMillis()) { if (said) return "هذا الوقت قد مضى."; d.add(Calendar.DATE, 1); }
    try {
      JSONObject n = new JSONObject().put("title", title).put("at", d.getTimeInMillis());
      List<JSONObject> l = items(); String warn = "";
      for (JSONObject o : l) if (Math.abs(o.optLong("at") - n.optLong("at")) < 3600000) warn = " انتبه، يوجد تعارض مع " + fmt(o);
      l.add(n); save(l); return "تم تسجيل " + fmt(n) + "." + warn;
    } catch (JSONException e) { return "تعذر الحفظ."; }
  }
  /* تذكير قبل 15 دقيقة، وملخص الصباح بين 8 و9 */
  String due() {
    Calendar c = Calendar.getInstance(); String today = c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR);
    if (c.get(Calendar.HOUR_OF_DAY) == 8 && !today.equals(p.getString("sum", ""))) {
      p.edit().putString("sum", today).apply(); return "صباح الخير. مواعيد اليوم: " + join(on(c));
    }
    List<JSONObject> l = items();
    for (JSONObject o : l) {
      long left = o.optLong("at") - System.currentTimeMillis();
      if (!o.optBoolean("told") && left < 900000 && left > -60000) {
        try { o.put("told", true); } catch (JSONException e) { } save(l); return "تذكير: " + fmt(o);
      }
    }
    return null;
  }
}
