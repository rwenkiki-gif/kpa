package tn.kpa.service;
import android.app.*;
import android.content.Intent;
import android.os.*;
import android.speech.*;
import android.speech.tts.*;
import java.util.*;
import java.util.regex.*;

public class ListenService extends Service implements RecognitionListener {
  private static final Pattern NAME = Pattern.compile("(كا ?بي ?ا(ي|يه)?|كي ?بي ?ا(ي|يه)?|كابيا|k ?p ?a)( |$)");
  private final Handler h = new Handler(Looper.getMainLooper());
  private SpeechRecognizer rec; private TextToSpeech tts; private Brain brain; private PowerManager.WakeLock wake;
  static boolean running;
  private boolean speaking; private long awakeUntil;
  private final Runnable listen = () -> {
    if (speaking) return;
    rec.cancel();
    rec.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-TN"));
  };
  private final Runnable tick = new Runnable() { public void run() {
    String m = brain.due(); if (m != null && !speaking) say(m);
    h.postDelayed(this, 30000);
  }};

  @Override public void onCreate() {
    super.onCreate();
    running = true;
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("kpa", "KPA", NotificationManager.IMPORTANCE_LOW));
    startForeground(1, note("أنتظر اسمي: KPA"));
    brain = new Brain(this);
    wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kpa:listen"); wake.acquire();
    tts = new TextToSpeech(this, s -> {
      tts.setLanguage(new Locale("ar"));
      tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
        public void onStart(String id) {}
        public void onDone(String id) { resume(); }
        public void onError(String id) { resume(); }
      });
    });
    rec = SpeechRecognizer.createSpeechRecognizer(this); rec.setRecognitionListener(this);
    h.post(listen); h.postDelayed(tick, 30000);
  }
  private Notification note(String t) {
    return new Notification.Builder(this, "kpa").setContentTitle("KPA service").setContentText(t)
        .setSmallIcon(android.R.drawable.ic_btn_speak_now).build();
  }
  private void resume() { h.post(() -> { speaking = false; awakeUntil = System.currentTimeMillis() + 8000; again(300); }); }
  private void again(long ms) { h.removeCallbacks(listen); h.postDelayed(listen, ms); }
  private void say(String m) {
    speaking = true; rec.cancel();
    getSystemService(NotificationManager.class).notify(1, note(m));
    if (tts.speak(m, TextToSpeech.QUEUE_FLUSH, null, "kpa") != TextToSpeech.SUCCESS) resume();
  }
  @Override public void onResults(Bundle r) {
    ArrayList<String> l = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
    if (l != null && !l.isEmpty()) {
      String t = Brain.norm(l.get(0));
      Matcher m = NAME.matcher(t);
      boolean named = m.find();
      if (named || System.currentTimeMillis() < awakeUntil) {
        String cmd = (named ? t.substring(m.end()) : t).trim();
        awakeUntil = 0;
        say(cmd.isEmpty() ? "نعم، تفضل" : brain.run(cmd));
        return;
      }
    }
    again(300);
  }
  @Override public void onError(int e) { if (!speaking) again(e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 2000 : 800); }
  public void onReadyForSpeech(Bundle b) {} public void onBeginningOfSpeech() {} public void onRmsChanged(float v) {}
  public void onBufferReceived(byte[] b) {} public void onEndOfSpeech() {} public void onPartialResults(Bundle b) {}
  public void onEvent(int t, Bundle b) {}
  @Override public IBinder onBind(Intent i) { return null; }
  @Override public void onDestroy() { running = false; h.removeCallbacksAndMessages(null); rec.destroy(); tts.shutdown(); if (wake.isHeld()) wake.release(); super.onDestroy(); }
}
