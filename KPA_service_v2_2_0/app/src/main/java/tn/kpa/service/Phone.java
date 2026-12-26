package tn.kpa.service;

import android.app.NotificationManager;
import android.content.Context;
import android.hardware.camera2.*;
import android.media.AudioManager;

/** أوامر الهاتف. ترجع null إذا الجملة موش أمر للهاتف. النص يوصل بعد Brain.norm */
final class Phone {
  static String run(Context c, String s) {
    AudioManager a = c.getSystemService(AudioManager.class);
    try {
      if (s.matches("^(رجع|شعل|حل) (الصوت|صوت).*")) return mode(c, a, AudioManager.RINGER_MODE_NORMAL, "رجعت الصوت.");
      if (s.matches("^(سكت|اسكت|حط.*(صامت|سيلونس|silencieux)|تليفون (صامت|silencieux)|telephone silencieux|silencieux|صامت|سيلونسيو).*"))
        return mode(c, a, AudioManager.RINGER_MODE_SILENT, "حطيت التليفون صامت.");
      if (s.matches("^(حط.*)?(فيبرور|فيبرور|هزاز|vibreur).*"))
        return mode(c, a, AudioManager.RINGER_MODE_VIBRATE, "حطيت التليفون هزاز.");
      if (s.matches("^(علي|زيد في|طلع) (الصوت|صوت).*")) return volume(a, AudioManager.ADJUST_RAISE, "عليت الصوت.");
      if (s.matches("^(نقص|هبط) (من |في )?(الصوت|صوت).*")) return volume(a, AudioManager.ADJUST_LOWER, "نقصت الصوت.");
      if (s.matches("^(شعل|حل) (الضو|الفلاش|flash).*")) return torch(c, true);
      if (s.matches("^(طفي|سكر) (الضو|الفلاش|flash).*")) return torch(c, false);
    } catch (Exception e) { return "ما نجمتش ننفذ الأمر على هذا الهاتف."; }
    return null;
  }

  private static String mode(Context c, AudioManager a, int m, String done) {
    if (m != AudioManager.RINGER_MODE_VIBRATE && !c.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted())
      return "يلزمني إذن. حل التطبيق واضغط على إذن السكوت.";
    a.setRingerMode(m);
    return done;
  }

  private static String volume(AudioManager a, int dir, String done) {
    a.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI);
    a.adjustStreamVolume(AudioManager.STREAM_RING, dir, 0);
    return done;
  }

  private static String torch(Context c, boolean on) throws CameraAccessException {
    CameraManager m = c.getSystemService(CameraManager.class);
    for (String id : m.getCameraIdList())
      if (Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
        m.setTorchMode(id, on);
        return on ? "شعلت الضو." : "طفيت الضو.";
      }
    return "الهاتف ما فيهش فلاش.";
  }
}
