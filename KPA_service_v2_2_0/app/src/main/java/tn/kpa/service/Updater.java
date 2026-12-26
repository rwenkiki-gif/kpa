package tn.kpa.service;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;
import java.io.*;
import java.net.*;

/** ينزل التحديث من الوحدة الأم ويطلب موافقة أندرويد على التنصيب. */
public class Updater extends BroadcastReceiver {
  static void offer(Activity a) {
    new AlertDialog.Builder(a).setTitle("تحديث جديد متوفر").setNegativeButton("من بعد", null)
        .setPositiveButton("نصب", (d, w) -> download(a.getApplicationContext())).show();
  }

  private static void download(Context c) {
    SharedPreferences p = c.getSharedPreferences("kpa_sync", 0);
    android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    Toast.makeText(c, "قاعد ينزل...", Toast.LENGTH_LONG).show();
    new Thread(() -> {
      try {
        HttpURLConnection h = (HttpURLConnection) new URL(p.getString("url", "") + "/api/app.apk").openConnection();
        h.setRequestProperty("Authorization", "Bearer " + p.getString("token", ""));
        h.setConnectTimeout(10000); h.setReadTimeout(30000);
        if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        int id = pi.createSession(new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL));
        try (PackageInstaller.Session s = pi.openSession(id)) {
          try (InputStream in = h.getInputStream(); OutputStream out = s.openWrite("kpa.apk", 0, -1)) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            s.fsync(out);
          }
          int flags = PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
          s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Updater.class), flags).getIntentSender());
        }
      } catch (Exception e) {
        main.post(() -> Toast.makeText(c, "فشل التحديث: " + e.getMessage(), Toast.LENGTH_LONG).show());
      }
    }).start();
  }

  @Override public void onReceive(Context c, Intent i) {
    int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
    if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
      Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
      if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } else if (st != PackageInstaller.STATUS_SUCCESS) {
      Toast.makeText(c, "ما تنصبش: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE), Toast.LENGTH_LONG).show();
    }
  }
}
