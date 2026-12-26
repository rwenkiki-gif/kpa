package tn.kpa.service;

import android.app.*;
import android.content.*;
import android.speech.RecognizerIntent;
import android.widget.*;
import java.util.*;
import org.json.*;

/** قاموس الكلمات (سمعت ← معناها) وتذكير الملاحظات المكتوبة. */
final class Teach {
  private static EditText word;
  private static TextView result;

  private static void listen(Activity a, int code) {
    try {
      a.startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
          .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-TN"), code);
    } catch (ActivityNotFoundException e) { Toast.makeText(a, "التعرف على الصوت غير متوفر", Toast.LENGTH_LONG).show(); }
  }

  /** 9 = تعليم، 10 = تجربة */
  static void heard(Context c, int code, String s) {
    if (word == null) return;
    String n = Brain.norm(s);
    if (code == 9) { word.setText(n); result.setText("سمعت: " + n); return; }
    String out = " " + n + " ";
    for (Map.Entry<String, ?> e : c.getSharedPreferences("kpa", 0).getAll().entrySet())
      if (e.getKey().startsWith("w_")) out = out.replace(" " + e.getKey().substring(2) + " ", " " + e.getValue() + " ");
    result.setText("سمعت: " + n + "\nفهمت: " + out.trim());
  }

  private static Button button(Activity a, LinearLayout box, String label, Runnable r) {
    Button b = new Button(a); b.setText(label); b.setOnClickListener(v -> r.run()); box.addView(b); return b;
  }

  static void screen(Activity a) {
    SharedPreferences p = a.getSharedPreferences("kpa", 0);
    LinearLayout f = new LinearLayout(a); f.setOrientation(LinearLayout.VERTICAL); f.setPadding(32, 8, 32, 8);
    button(a, f, "1. انطق الكلمة", () -> listen(a, 9));
    word = new EditText(a); word.setHint("الكلمة كيما سمعها الهاتف"); f.addView(word);
    EditText meaning = new EditText(a); meaning.setHint("معناها (مثلا: غدوه)"); f.addView(meaning);
    button(a, f, "2. احفظ", () -> {
      String w = Brain.norm(word.getText().toString()), m = Brain.norm(meaning.getText().toString());
      if (w.isEmpty() || m.isEmpty()) { result.setText("عمر الخانتين"); return; }
      p.edit().putString("w_" + w, m).apply(); result.setText("تعلمت: " + w + " ← " + m); Sync.add(a, "phrase", w, m);
    });
    button(a, f, "3. جربني بجملة", () -> listen(a, 10));
    result = new TextView(a); result.setTextSize(17); f.addView(result);
    for (Map.Entry<String, ?> e : p.getAll().entrySet()) {
      if (!e.getKey().startsWith("w_")) continue;
      String k = e.getKey();
      Button[] b = new Button[1];
      b[0] = button(a, f, "امسح: " + k.substring(2) + " ← " + e.getValue(), () -> { p.edit().remove(k).apply(); f.removeView(b[0]); });
    }
    button(a, f, "فعّل خدمة التحكم", () -> a.startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    button(a, f, "تعلم حركة (الاسم في خانة الكلمة)", () -> result.setText(MacroService.start(Brain.norm(word.getText().toString()))));
    button(a, f, "وقف التسجيل", () -> result.setText(MacroService.stop(a)));
    SharedPreferences mac = MacroService.store(a);
    for (String n : mac.getAll().keySet()) {
      button(a, f, "شارك: " + n, () -> {
        String steps = mac.getString(n, "[]");
        if (steps.length() > 20000) { result.setText("الحركة طويلة برشا"); return; }
        new AlertDialog.Builder(a).setTitle("تبعثها للوحدة الأم؟").setMessage("ثبت ما فيهاش أسماء ولا معلومات خاصة:\n" + steps)
            .setNegativeButton("لا", null).setPositiveButton("ابعث", (d, w) -> Sync.add(a, "macro", n, steps)).show();
      });
      button(a, f, "نفذ: " + n, () -> result.setText(MacroService.play(a, n)));
      button(a, f, "امسح الحركة: " + n, () -> { mac.edit().remove(n).apply(); result.setText("تمسحت: " + n); });
    }
    ScrollView s = new ScrollView(a); s.addView(f);
    new AlertDialog.Builder(a).setTitle("علّمني وجرّبني").setView(s).setNegativeButton("إغلاق", null).show();
  }

  static void note(Activity a) {
    EditText e = new EditText(a); e.setHint("شنوة نفكرك؟");
    new AlertDialog.Builder(a).setTitle("ملاحظة بتذكير مكتوب").setView(e).setNegativeButton("إلغاء", null)
      .setPositiveButton("اختار الوقت", (d, w) -> {
        String t = e.getText().toString().trim();
        if (t.isEmpty()) return;
        Calendar now = Calendar.getInstance();
        new TimePickerDialog(a, (v, h, m) -> {
          Calendar at = Calendar.getInstance();
          at.set(Calendar.HOUR_OF_DAY, h); at.set(Calendar.MINUTE, m); at.set(Calendar.SECOND, 0);
          if (at.getTimeInMillis() <= System.currentTimeMillis()) at.add(Calendar.DATE, 1);
          SharedPreferences p = a.getSharedPreferences("kpa", 0);
          try {
            JSONArray l = new JSONArray(p.getString("notes", "[]"));
            l.put(new JSONObject().put("title", "📝" + t).put("at", at.getTimeInMillis()));
            p.edit().putString("notes", l.toString()).apply();
            Reminder.schedule(a);
            Toast.makeText(a, "تسجلت الملاحظة", Toast.LENGTH_SHORT).show();
          } catch (JSONException x) { Toast.makeText(a, "تعذر الحفظ", Toast.LENGTH_SHORT).show(); }
        }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true).show();
      }).show();
  }
}
