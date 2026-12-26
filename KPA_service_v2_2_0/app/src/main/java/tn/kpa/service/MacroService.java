package tn.kpa.service;

import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.graphics.Rect;
import android.os.*;
import android.view.accessibility.*;
import android.widget.Toast;
import java.util.*;
import org.json.*;

/** "ورّيني وأنا نتعلم": يسجل الضغطات والتمرير وقت التعليم برك. محلي، ما يتبعثش للسيرفر. */
public class MacroService extends AccessibilityService {
  private static MacroService me;
  private static String name;           // != null وقت التسجيل
  private static JSONArray steps;
  private static long lastScroll;
  private static boolean playing;
  private final Handler h = new Handler(Looper.getMainLooper());

  static SharedPreferences store(Context c) { return c.getSharedPreferences("kpa_macros", 0); }

  /** أوامر صوتية. النص بعد Brain.norm؛ null = موش أمر متاعنا */
  static String run(Context c, String s) {
    if (s.matches("^(خلاص|وقف التعليم|كمل التعليم|وقف التسجيل)$")) return stop(c);
    if (s.matches("^(وقف|اوقف|حبس)$")) { playing = false; return "وقفت."; }
    if (s.startsWith("تعلم ") && !s.contains("تعني")) return start(s.substring(5).trim());
    if (store(c).contains(s)) return play(c, s);
    return null;
  }

  static String start(String n) {
    if (me == null) return "فعل خدمة التحكم من علمني وجربني.";
    if (n.isEmpty()) return "اعطيني اسم الأمر.";
    playing = false; name = n; steps = new JSONArray();
    me.h.postDelayed(() -> me.performGlobalAction(GLOBAL_ACTION_HOME), 1500);
    return "وريني. كي تكمل قول خلاص.";
  }

  static String stop(Context c) {
    if (name == null) return "ما كنتش نسجل.";
    String n = name; name = null;
    if (steps.length() == 0) return "ما سجلت حتى حركة.";
    store(c).edit().putString(n, steps.toString()).apply();
    return "تعلمت " + n + "، " + steps.length() + " حركات.";
  }

  static String play(Context c, String n) {
    if (me == null) return "خدمة التحكم موش مفعلة.";
    if (name != null) return "كمل التعليم قبل.";
    try {
      JSONArray l = new JSONArray(store(c).getString(n, "[]"));
      playing = true;
      me.performGlobalAction(GLOBAL_ACTION_HOME);
      me.h.postDelayed(() -> me.step(l, 0, 0), 2500);
      return "حاضر.";
    } catch (JSONException e) { return "التسجيل فاسد."; }
  }

  private void step(JSONArray l, int i, int tries) {
    if (!playing || i >= l.length()) { playing = false; return; }
    JSONObject o = l.optJSONObject(i);
    AccessibilityNodeInfo root = getRootInActiveWindow(), best = null;
    if (root != null && o.optString("pkg").contentEquals(String.valueOf(root.getPackageName()))) {
      ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<>(); q.add(root);
      double dist = Double.MAX_VALUE;
      while (!q.isEmpty()) {
        AccessibilityNodeInfo n = q.poll();
        for (int k = 0; k < n.getChildCount(); k++) if (n.getChild(k) != null) q.add(n.getChild(k));
        if (!key(n).equals(o.optString("key"))) continue;
        Rect r = new Rect(); n.getBoundsInScreen(r);
        double d = Math.hypot(r.centerX() - o.optInt("x"), r.centerY() - o.optInt("y"));
        if (d < dist) { dist = d; best = n; }
      }
    }
    String type = o.optString("type");
    int action = type.equals("long") ? AccessibilityNodeInfo.ACTION_LONG_CLICK : type.equals("down") ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        : type.equals("up") ? AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD : AccessibilityNodeInfo.ACTION_CLICK;
    while (best != null && !best.performAction(action)) best = best.getParent();
    if (best != null) h.postDelayed(() -> step(l, i + 1, 0), 900);
    else if (tries < 6) h.postDelayed(() -> step(l, i, tries + 1), 700);
    else { playing = false; Toast.makeText(this, "وقفت في الحركة " + (i + 1) + "، عاود علمني", Toast.LENGTH_LONG).show(); }
  }

  private static String key(AccessibilityNodeInfo n) {
    return n.getViewIdResourceName() + "|" + n.getClassName() + "|" + n.getText() + "|" + n.getContentDescription();
  }

  @Override public void onAccessibilityEvent(AccessibilityEvent e) {
    if (name == null || e.getPackageName() == null) return;
    String pkg = e.getPackageName().toString();
    if (pkg.equals(getPackageName()) || pkg.contains("inputmethod") || pkg.contains("keyboard")) return;
    AccessibilityNodeInfo n = e.getSource();
    if (n == null || n.isPassword() || n.isEditable()) return;
    String type;
    if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED) type = "click";
    else if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) type = "long";
    else {
      int dy = Build.VERSION.SDK_INT >= 28 ? e.getScrollDeltaY() : 0;
      if (dy == 0 || e.getEventTime() - lastScroll < 800) return;
      lastScroll = e.getEventTime(); type = dy > 0 ? "down" : "up";
    }
    Rect r = new Rect(); n.getBoundsInScreen(r);
    try {
      steps.put(new JSONObject().put("type", type).put("pkg", pkg).put("key", key(n)).put("x", r.centerX()).put("y", r.centerY()));
    } catch (JSONException ignored) {}
  }

  @Override protected void onServiceConnected() { me = this; }
  @Override public void onInterrupt() { playing = false; }
  @Override public boolean onUnbind(Intent i) { me = null; name = null; playing = false; return false; }
}
