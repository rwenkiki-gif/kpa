package tn.kpa.service;

import android.app.*;
import android.content.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** المقترحات والمزامنة مع الوحدة الأم. تتبعث كان النصوص اللي يكتبها المستعمل في نافذة الاقتراح. */
final class Sync {
  private static boolean busy;
  private static SharedPreferences p(Context c) { return c.getSharedPreferences("kpa_sync", 0); }

  static String shared(Context c, String question) {
    return c.getSharedPreferences("kpa_shared", 0).getString(KpaBrain.normalize(question), null);
  }

  private static EditText field(LinearLayout box, String hint, String value) {
    EditText e = new EditText(box.getContext()); e.setHint(hint); e.setText(value); box.addView(e); return e;
  }
  private static LinearLayout box(Context c) {
    LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(32, 8, 32, 8); return l;
  }
  private static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }

  static void add(Context c, String kind, String text, String meaning) {
    try {
      JSONArray q = new JSONArray(p(c).getString("outbox", "[]"));
      q.put(new JSONObject().put("id", UUID.randomUUID().toString()).put("kind", kind).put("text", text).put("meaning", meaning));
      p(c).edit().putString("outbox", q.toString()).apply();
      run(c, false);
    } catch (JSONException ignored) {}
  }

  static void requestInterface(Activity a, String company, String domain) {
    LinearLayout f = box(a);
    String[] labels = {"شنوة تعمل في خدمتك؟", "الشاشات اللي تحب عليها", "المعلومات اللي تسجلها على كل طلب", "مراحل الخدمة بالترتيب", "ملاحظات أخرى"};
    EditText[] in = new EditText[labels.length];
    for (int i = 0; i < labels.length; i++) in[i] = field(f, labels[i], "");
    ScrollView scroll = new ScrollView(a); scroll.addView(f);
    new AlertDialog.Builder(a).setTitle("وصف الواجهة: " + domain).setView(scroll).setNegativeButton("إلغاء", null)
      .setPositiveButton("ابعث الطلب", (d, w) -> {
        StringBuilder desc = new StringBuilder("الشركة: " + company);
        boolean any = false;
        for (int i = 0; i < labels.length; i++) {
          String v = in[i].getText().toString().trim();
          if (v.isEmpty()) continue;
          any = true;
          desc.append("\n").append(labels[i]).append(": ").append(v.substring(0, Math.min(350, v.length())));
        }
        if (!any) { toast(a, "الوصف فارغ، ما تبعث شي"); return; }
        try {
          JSONArray q = new JSONArray(p(a).getString("outbox", "[]"));
          q.put(new JSONObject().put("id", UUID.randomUUID().toString()).put("kind", "suggestion")
              .put("text", "طلب واجهة خاصة: " + domain).put("meaning", desc.substring(0, Math.min(2000, desc.length()))));
          p(a).edit().putString("outbox", q.toString()).apply();
          toast(a, "تسجل الطلب، يتبعث كي تتم المزامنة"); run(a, false);
        } catch (JSONException e) { toast(a, "تعذر الحفظ"); }
      }).show();
  }

  static void suggestForm(Activity a, String spoken) {
    LinearLayout f = box(a);
    Spinner kind = new Spinner(a);
    kind.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item,
        new String[]{"اقتراح", "تصحيح إجابة", "عبارة ومعناها"}));
    f.addView(kind);
    EditText text = field(f, "الاقتراح / السؤال / العبارة", spoken);
    EditText meaning = field(f, "الإجابة الصحيحة أو المعنى", "");
    TextView note = new TextView(a); note.setText("ما تكتبش أسماء حرفاء ولا أرقام هواتف ولا أسعار."); f.addView(note);
    new AlertDialog.Builder(a).setTitle("اقترح على KPA").setView(f).setNegativeButton("إلغاء", null)
      .setPositiveButton("ابعث", (d, w) -> {
        String t = text.getText().toString().trim(), m = meaning.getText().toString().trim();
        if (t.isEmpty()) { toast(a, "الخانة الأولى فارغة، ما تبعث شي"); return; }
        try {
          JSONArray q = new JSONArray(p(a).getString("outbox", "[]"));
          q.put(new JSONObject().put("id", UUID.randomUUID().toString())
              .put("kind", new String[]{"suggestion", "correction", "phrase"}[kind.getSelectedItemPosition()])
              .put("text", t.substring(0, Math.min(500, t.length())))
              .put("meaning", m.substring(0, Math.min(500, m.length()))));
          p(a).edit().putString("outbox", q.toString()).apply();
          toast(a, "تسجل على الهاتف");
          run(a, false);
        } catch (JSONException e) { toast(a, "تعذر الحفظ"); }
      }).show();
  }

  static void settings(Activity a) {
    LinearLayout f = box(a);
    EditText url = field(f, "عنوان الوحدة الأم https://...", p(a).getString("url", ""));
    EditText token = field(f, "رمز الجهاز", p(a).getString("token", ""));
    new AlertDialog.Builder(a).setTitle("المزامنة").setView(f).setNegativeButton("إغلاق", null)
      .setPositiveButton("احفظ وزامن", (d, w) -> {
        String u = url.getText().toString().trim().replaceAll("/+$", "");
        if (!u.startsWith("https://")) { toast(a, "العنوان لازم يبدا بـ https://"); return; }
        p(a).edit().putString("url", u).putString("token", token.getText().toString().trim()).apply();
        run(a, true);
      }).show();
  }

  static void run(Context a, boolean loud) {
    String url = p(a).getString("url", ""), token = p(a).getString("token", "");
    if (url.isEmpty() || busy) return;
    busy = true;
    String body;
    try {
      JSONArray q = new JSONArray(p(a).getString("outbox", "[]")), batch = new JSONArray();
      for (int i = 0; i < q.length() && i < 100; i++) batch.put(q.get(i));
      body = new JSONObject().put("since", p(a).getInt("since", 0)).put("items", batch).toString();
    } catch (JSONException e) { busy = false; return; }
    new Thread(() -> {
      try {
        HttpURLConnection h = (HttpURLConnection) new URL(url + "/api/sync").openConnection();
        h.setConnectTimeout(10000); h.setReadTimeout(15000); h.setRequestMethod("POST"); h.setDoOutput(true);
        h.setRequestProperty("Authorization", "Bearer " + token);
        h.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try (OutputStream o = h.getOutputStream()) { o.write(body.getBytes("UTF-8")); }
        if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
        ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] buf = new byte[4096];
        try (InputStream in = h.getInputStream()) { for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n); }
        JSONObject r = new JSONObject(out.toString("UTF-8"));
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> apply(a, r, loud));
      } catch (Exception e) {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> { busy = false; if (loud) toast(a, "ما نجمتش نتصل: " + e.getMessage()); });
      }
    }).start();
  }

  private static void apply(Context a, JSONObject r, boolean loud) {
    busy = false;
    try {
      Set<String> ok = new HashSet<>(); JSONArray acc = r.getJSONArray("accepted");
      for (int i = 0; i < acc.length(); i++) ok.add(acc.getString(i));
      JSONArray q = new JSONArray(p(a).getString("outbox", "[]")), rest = new JSONArray();
      for (int i = 0; i < q.length(); i++) if (!ok.contains(q.getJSONObject(i).getString("id"))) rest.put(q.get(i));
      SharedPreferences shared = a.getSharedPreferences("kpa_shared", 0), words = a.getSharedPreferences("kpa", 0);
      JSONArray ch = r.getJSONArray("changes"); int since = p(a).getInt("since", 0);
      for (int i = 0; i < ch.length(); i++) {
        JSONObject c = ch.getJSONObject(i);
        boolean on = c.getString("status").equals("approved");
        String kind = c.getString("kind"), t = c.getString("text"), m = c.getString("meaning");
        if (kind.equals("correction")) {
          String k = KpaBrain.normalize(t);
          if (on && !m.isEmpty()) shared.edit().putString(k, m).apply(); else shared.edit().remove(k).apply();
        } else if (kind.equals("phrase")) {
          String k = "w_" + Brain.norm(t), v = Brain.norm(m);
          if (on && !v.isEmpty()) words.edit().putString(k, v).apply();
          else if (v.equals(words.getString(k, null))) words.edit().remove(k).apply();
        }
        if (kind.equals("macro")) {
          SharedPreferences mac = MacroService.store(a);
          if (on && !mac.contains(t)) mac.edit().putString(t, m).apply();
          else if (!on && m.equals(mac.getString(t, null))) mac.edit().remove(t).apply();
        }
        since = Math.max(since, c.getInt("seq"));
      }
      p(a).edit().putString("outbox", rest.toString()).putInt("since", since).apply();
      int mine = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
      if (r.optInt("appVersionCode") > mine) { if (a instanceof Activity && !((Activity) a).isFinishing()) Updater.offer((Activity) a); }
      else if (loud) toast(a, "تمت المزامنة");
    } catch (Exception e) { toast(a, "رد غير مفهوم من الوحدة الأم"); }
  }
}
