package tn.kpa.service;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.text.NumberFormat;
import java.util.*;

public class MainActivity extends Activity {
  private final String PREF="kpa_business";
  private LinearLayout root, content, nav;
  private String page="home";
  private final int ink=Color.rgb(25,38,58), blue=Color.rgb(19,112,190), pale=Color.rgb(240,246,251), green=Color.rgb(27,145,105);
  private JSONArray orders, stock, team;
  private SharedPreferences prefs;
  private KpaBrain brain;

  @Override public void onCreate(Bundle b){ super.onCreate(b); prefs=getSharedPreferences(PREF,0); brain=new KpaBrain(this); load(); show(); Reminder.schedule(this); SyncJob.schedule(this);
    if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},2); if(!prefs.contains("mode")) chooseMode();
    net=new android.net.ConnectivityManager.NetworkCallback(){ @Override public void onAvailable(android.net.Network n){ runOnUiThread(()->Sync.run(MainActivity.this,false)); } };
    getSystemService(android.net.ConnectivityManager.class).registerDefaultNetworkCallback(net); }
  private android.net.ConnectivityManager.NetworkCallback net;
  @Override protected void onDestroy(){ getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(net); super.onDestroy(); }
  private void chooseMode(){ new AlertDialog.Builder(this).setTitle("كيفاش باش تستعمل KPA؟").setCancelable(false)
    .setPositiveButton("شركة",(d,w)->{ setMode("company"); companySetup(); }).setNegativeButton("شخص",(d,w)->setMode("person")).show(); }
  private void setMode(String m){ prefs.edit().putString("mode",m).apply(); page="home"; show(); }
  private void companySetup(){ LinearLayout f=column(); f.setPadding(24,8,24,8);
    EditText n=field(f,"اسم الشركة",prefs.getString("cname",""),1), dm=field(f,"الاختصاص (كهرباء، دهان...)",prefs.getString("cdomain",""),1);
    f.addView(button("اختار اللوجو",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),8)));
    new AlertDialog.Builder(this).setTitle("إعدادات الشركة").setView(f).setNegativeButton("إلغاء",null).setPositiveButton("حفظ",(d,w)->{
      prefs.edit().putString("cname",n.getText().toString().trim()).putString("cdomain",dm.getText().toString().trim()).apply(); show(); }).show(); }
  private void dictate(){ try{ startActivityForResult(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"ar-TN"),7);
    }catch(ActivityNotFoundException e){ toast("التعرف على الصوت غير متوفر في الهاتف، اكتب الاقتراح"); Sync.suggestForm(this,""); } }
  @Override protected void onActivityResult(int r,int code,Intent data){ super.onActivityResult(r,code,data);
    if((r==9||r==10)&&code==RESULT_OK&&data!=null){ ArrayList<String> h=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
      if(h!=null&&!h.isEmpty()) Teach.heard(this,r,h.get(0)); }
    if(r==8&&code==RESULT_OK&&data!=null&&data.getData()!=null){ try(java.io.InputStream in=getContentResolver().openInputStream(data.getData()); java.io.OutputStream out=openFileOutput("logo",0)){
      byte[] b=new byte[8192]; for(int k;(k=in.read(b))>0;) out.write(b,0,k); toast("تسجل اللوجو، يظهر بعد الحفظ"); }catch(Exception e){ toast("تعذر فتح الصورة"); } }
    if(r==7&&code==RESULT_OK&&data!=null){ ArrayList<String> l=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
      if(l!=null&&!l.isEmpty()) Sync.suggestForm(this,l.get(0)); } }
  private void suggestionButtons(){ LinearLayout m=row();
    m.addView(button("اقتراح بالكتابة",()->Sync.suggestForm(this,"")),new LinearLayout.LayoutParams(0,-2,1));
    m.addView(button("اقتراح بالصوت",()->dictate()),new LinearLayout.LayoutParams(0,-2,1));
    m.addView(button("المزامنة",()->Sync.settings(this)),new LinearLayout.LayoutParams(0,-2,1)); root.addView(m);
    LinearLayout t=row();
    t.addView(button("علّمني وجرّبني",()->Teach.screen(this)),new LinearLayout.LayoutParams(0,-2,1));
    t.addView(button("ملاحظة جديدة",()->Teach.note(this)),new LinearLayout.LayoutParams(0,-2,1));
    boolean voice=getSharedPreferences("kpa",0).getBoolean("voice",true);
    t.addView(button(voice?"صوت المواعيد: شاعل":"صوت المواعيد: مطفي",()->{ getSharedPreferences("kpa",0).edit().putBoolean("voice",!voice).apply(); show(); }),new LinearLayout.LayoutParams(0,-2,1));
    root.addView(t);
    root.addView(button("اكتب أمر",()->typedCommand()));
    if(!getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted())
      root.addView(button("إذن السكوت",()->startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)))); }
  private Brain typed;
  private void typedCommand(){ EditText e=new EditText(this); e.setHint("مثلا: sakket telifoun");
    new AlertDialog.Builder(this).setTitle("اكتب أمر").setView(e).setNegativeButton("إلغاء",null).setPositiveButton("نفذ",(d,w)->{
      if(typed==null) typed=new Brain(this);
      new AlertDialog.Builder(this).setMessage(typed.run(Brain.norm(e.getText().toString()))).setPositiveButton("باهي",(a,b)->show()).show(); }).show(); }
  private void personScreen(){ ScrollView s=new ScrollView(this);LinearLayout c=column();s.addView(c);
    c.addView(text("مواعيدي",22,ink,true)); c.addView(text(new Brain(this).all(),16,ink,false));
    c.addView(button("أوامر بالصوت (قول KPA)",()->startVoice())); c.addView(button("حدّث القائمة",()->show()));
    c.addView(button("نحب نسخة الشركة",()->chooseMode()));
    root.addView(s,new LinearLayout.LayoutParams(-1,0,1)); suggestionButtons(); setContentView(root); }
  private void load(){ orders=array("orders"); stock=array("stock"); team=array("team"); }
  private JSONArray array(String k){ try{return new JSONArray(prefs.getString(k,"[]"));}catch(Exception e){return new JSONArray();} }
  private void save(){ brain.log("business_data_saved", "orders="+orders.length()+", stock="+stock.length()+", team="+team.length()); prefs.edit().putString("orders",orders.toString()).putString("stock",stock.toString()).putString("team",team.toString()).apply(); }
  private String money(double n){ return NumberFormat.getNumberInstance(new Locale("fr","TN")).format(n)+" د.ت"; }
  private TextView text(String s,int size,int color,boolean bold){ TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setGravity(Gravity.RIGHT);return t; }
  private LinearLayout column(){ LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l; }
  private LinearLayout row(){ LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l; }
  private void gap(LinearLayout l,int h){ View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,h)); }
  private Button button(String label,Runnable action){ Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setOnClickListener(v->action.run());return b; }
  private void card(LinearLayout parent,View child){ LinearLayout box=column();box.setPadding(18,14,18,14);box.setBackgroundColor(Color.WHITE);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,7,0,7);parent.addView(box,p);box.addView(child); }
  private void show(){
    root=column();root.setBackgroundColor(pale);root.setPadding(16,18,16,12);
    LinearLayout header=row(); boolean company="company".equals(prefs.getString("mode",""));
    String title=company&&!prefs.getString("cname","").isEmpty()?prefs.getString("cname","")+"  |  "+prefs.getString("cdomain",""):"KPA Service";
    java.io.File logo=new java.io.File(getFilesDir(),"logo");
    if(company&&logo.exists()){ android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options(); o.inJustDecodeBounds=true; android.graphics.BitmapFactory.decodeFile(logo.getPath(),o);
      o.inSampleSize=Math.max(1,Math.max(o.outWidth,o.outHeight)/256); o.inJustDecodeBounds=false;
      ImageView im=new ImageView(this); im.setImageBitmap(android.graphics.BitmapFactory.decodeFile(logo.getPath(),o)); header.addView(im,new LinearLayout.LayoutParams(110,110)); }
    TextView brand=text(title,20,Color.WHITE,true);brand.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);header.setPadding(16,18,16,18);header.setBackgroundColor(ink);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
    if("person".equals(prefs.getString("mode",""))){ personScreen(); return; }
    LinearLayout actions=row();actions.addView(button("الرئيسية",()->go("home")),new LinearLayout.LayoutParams(0,-2,1));actions.addView(button("الطلبات",()->go("orders")),new LinearLayout.LayoutParams(0,-2,1));actions.addView(button("الفريق",()->go("team")),new LinearLayout.LayoutParams(0,-2,1));actions.addView(button("المخزون",()->go("stock")),new LinearLayout.LayoutParams(0,-2,1));root.addView(actions);
    ScrollView scroll=new ScrollView(this);content=column();content.setPadding(2,8,2,20);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    setContentView(root); if(page.equals("home"))home(); else if(page.equals("orders"))ordersPage();else if(page.equals("team"))teamPage();else if(page.equals("stock"))stockPage();else if(page.equals("money"))moneyPage();
    LinearLayout bottom=row();bottom.addView(button("المالية",()->go("money")),new LinearLayout.LayoutParams(0,-2,1));bottom.addView(button("مواعيد الصوت",()->{startVoice();}),new LinearLayout.LayoutParams(0,-2,1));bottom.addView(button("مساعد KPA",()->assistant()),new LinearLayout.LayoutParams(0,-2,1));root.addView(bottom);
    suggestionButtons();
  }
  private void go(String p){page=p;show();}
  private int count(String status){int n=0;for(int i=0;i<orders.length();i++)if(orders.optJSONObject(i).optString("status").equals(status))n++;return n;}
  private double sum(String key){double n=0;for(int i=0;i<orders.length();i++)n+=orders.optJSONObject(i).optDouble(key);return n;}
  private void home(){
    content.addView(text("صباح الخير، مرحباً بك في KPA",22,ink,true));gap(content,8);
    LinearLayout stats=row(); stat(stats,"طلبات مفتوحة",count("جديد")+count("قيد الإنجاز"));stat(stats,"مكتملة",count("مكتمل"));card(content,stats);
    LinearLayout fin=column();fin.addView(text("المداخيل المسجلة",14,ink,false));fin.addView(text(money(sum("paid")),24,green,true));card(content,fin);
    content.addView(text("إدارة الشركة",18,ink,true));
    content.addView(button("إعدادات الشركة",()->companySetup()));
    content.addView(button("اطلب واجهة خاصة باختصاصك",()->{ if(prefs.getString("cdomain","").isEmpty()) companySetup(); else Sync.requestInterface(this,prefs.getString("cname",""),prefs.getString("cdomain","")); }));
    content.addView(button("＋ تسجيل طلب خدمة جديد",()->orderForm(-1)));
    content.addView(button("＋ إضافة فني للفريق",()->teamForm()));
    content.addView(button("＋ إضافة قطعة للمخزون",()->stockForm(-1)));
    content.addView(button("عرض جميع الطلبات",()->go("orders")));
    content.addView(text("آخر الطلبات",18,ink,true));
    for(int i=orders.length()-1;i>=Math.max(0,orders.length()-5);i--) orderCard(orders.optJSONObject(i),i);
    if(orders.length()==0)content.addView(text("ما فما حتى طلب مسجل. ابدأ بإضافة أول حريف.",15,Color.GRAY,false));
  }
  private void stat(LinearLayout l,String label,int n){LinearLayout c=column();c.setPadding(8,12,8,12);c.addView(text(label,12,ink,false));c.addView(text(""+n,23,blue,true));l.addView(c,new LinearLayout.LayoutParams(0,-2,1));}
  private void ordersPage(){content.addView(text("طلبات الحرفاء ومراحل الخدمة",21,ink,true));content.addView(button("＋ طلب جديد",()->orderForm(-1)));for(int i=orders.length()-1;i>=0;i--)orderCard(orders.optJSONObject(i),i);}
  private void orderCard(JSONObject o,int index){if(o==null)return;LinearLayout c=column();c.addView(text(o.optString("customer","حريف"),18,ink,true));c.addView(text(o.optString("type")+" • "+o.optString("phone"),14,Color.DKGRAY,false));c.addView(text("العنوان: "+o.optString("address","—"),13,Color.DKGRAY,false));c.addView(text("الحالة: "+o.optString("status")+"   |   الفني: "+o.optString("tech","غير معيّن"),14,blue,true));c.addView(text("المبلغ: "+money(o.optDouble("amount"))+"   |   المدفوع: "+money(o.optDouble("paid")),13,ink,false));LinearLayout a=row();a.addView(button("تعديل",()->orderForm(index)),new LinearLayout.LayoutParams(0,-2,1));a.addView(button("تغيير الحالة",()->nextStatus(index)),new LinearLayout.LayoutParams(0,-2,1));a.addView(button("＋ خلاص",()->payment(index)),new LinearLayout.LayoutParams(0,-2,1));c.addView(a);card(content,c);}
  private void nextStatus(int i){try{String[] s={"جديد","موعد محدد","قيد الإنجاز","مكتمل"};JSONObject o=orders.optJSONObject(i);int n=0;for(int j=0;j<s.length;j++)if(s[j].equals(o.optString("status")))n=j;o.put("status",s[(n+1)%s.length]);brain.log("status_changed",o.optString("customer")+":"+o.optString("status"));save();show();}catch(Exception e){toast("تعذر تحديث الحالة");}}
  private EditText field(LinearLayout box,String hint,String value,int type){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setText(value);e.setInputType(type);box.addView(e);return e;}
  private void orderForm(int idx){JSONObject old=idx>=0?orders.optJSONObject(idx):new JSONObject();LinearLayout f=column();f.setPadding(24,8,24,8);EditText name=field(f,"اسم الحريف",old.optString("customer"),1);EditText phone=field(f,"الهاتف",old.optString("phone"),3);EditText type=field(f,"نوع الخدمة",old.optString("type"),1);EditText address=field(f,"العنوان",old.optString("address"),1);EditText tech=field(f,"الفني المسؤول",old.optString("tech"),1);EditText amount=field(f,"المبلغ الجملي بالدينار",old.optString("amount"),8194);EditText notes=field(f,"ملاحظات وقطع مطلوبة",old.optString("notes"),1);new AlertDialog.Builder(this).setTitle(idx<0?"طلب خدمة جديد":"تعديل الطلب").setView(f).setNegativeButton("إلغاء",null).setPositiveButton("حفظ",(d,w)->{try{JSONObject o=idx>=0?old:new JSONObject();o.put("customer",name.getText().toString()).put("phone",phone.getText().toString()).put("type",type.getText().toString()).put("address",address.getText().toString()).put("tech",tech.getText().toString()).put("amount",Double.parseDouble(amount.getText().toString().isEmpty()?"0":amount.getText().toString())).put("notes",notes.getText().toString());if(idx<0){o.put("status","جديد").put("paid",0).put("created",System.currentTimeMillis());orders.put(o);}save();show();}catch(Exception e){toast("تثبت من المبلغ المدخل");}}).show();}
  private void payment(int i){EditText e=new EditText(this);e.setHint("المبلغ المستخلص بالدينار");e.setInputType(8194);new AlertDialog.Builder(this).setTitle("تسجيل خلاص").setView(e).setNegativeButton("إلغاء",null).setPositiveButton("تسجيل",(d,w)->{try{JSONObject o=orders.optJSONObject(i);o.put("paid",o.optDouble("paid")+Double.parseDouble(e.getText().toString()));save();show();}catch(Exception x){toast("المبلغ غير صحيح");}}).show();}
  private void teamPage(){content.addView(text("الفريق الفني",21,ink,true));content.addView(button("＋ فني جديد",()->teamForm()));for(int i=0;i<team.length();i++){final int idx=i;JSONObject t=team.optJSONObject(i);LinearLayout c=column();c.addView(text(t.optString("name"),18,ink,true));c.addView(text(t.optString("phone")+" • "+t.optString("skill"),14,Color.DKGRAY,false));c.addView(button("حذف",()->new AlertDialog.Builder(this).setMessage("حذف الفني؟").setNegativeButton("لا",null).setPositiveButton("نعم",(d,w)->{team.remove(idx);save();show();}).show()));card(content,c);}}
  private void teamForm(){LinearLayout f=column();EditText n=field(f,"اسم الفني", "",1),p=field(f,"الهاتف","",3),s=field(f,"الاختصاص","تركيب وصيانة",1);new AlertDialog.Builder(this).setTitle("إضافة فني").setView(f).setNegativeButton("إلغاء",null).setPositiveButton("حفظ",(d,w)->{try{team.put(new JSONObject().put("name",n.getText()).put("phone",p.getText()).put("skill",s.getText()));save();show();}catch(Exception e){toast("تعذر حفظ الفني");}}).show();}
  private void stockPage(){content.addView(text("المخزون وقطع الغيار",21,ink,true));content.addView(button("＋ قطعة جديدة",()->stockForm(-1)));for(int i=0;i<stock.length();i++){final int idx=i;JSONObject o=stock.optJSONObject(i);LinearLayout c=column();c.addView(text(o.optString("name"),17,ink,true));c.addView(text("الكمية: "+o.optInt("qty")+"   •   سعر الوحدة: "+money(o.optDouble("price")),14,Color.DKGRAY,false));c.addView(button("تعديل الكمية / القطعة",()->stockForm(idx)));card(content,c);}}
  private void stockForm(int idx){JSONObject old=idx>=0?stock.optJSONObject(idx):new JSONObject();LinearLayout f=column();EditText n=field(f,"اسم المادة أو القطعة",old.optString("name"),1),q=field(f,"الكمية",old.optString("qty"),2),p=field(f,"سعر الوحدة",old.optString("price"),8194);new AlertDialog.Builder(this).setTitle("بيانات المخزون").setView(f).setNegativeButton("إلغاء",null).setPositiveButton("حفظ",(d,w)->{try{JSONObject o=idx>=0?old:new JSONObject();o.put("name",n.getText()).put("qty",Integer.parseInt(q.getText().toString())).put("price",Double.parseDouble(p.getText().toString().isEmpty()?"0":p.getText().toString()));if(idx<0)stock.put(o);save();show();}catch(Exception e){toast("تثبت من الكمية والسعر");}}).show();}
  private void moneyPage(){content.addView(text("المالية ومتابعة الخلاص",21,ink,true));double due=0;for(int i=0;i<orders.length();i++){JSONObject o=orders.optJSONObject(i);due+=Math.max(0,o.optDouble("amount")-o.optDouble("paid"));}LinearLayout a=column();a.addView(text("إجمالي المبالغ المسجلة",14,ink,false));a.addView(text(money(sum("amount")),23,blue,true));card(content,a);LinearLayout b=column();b.addView(text("المبالغ المستخلصة",14,ink,false));b.addView(text(money(sum("paid")),23,green,true));card(content,b);LinearLayout c=column();c.addView(text("الديون المتبقية",14,ink,false));c.addView(text(money(due),23,Color.RED,true));card(content,c);content.addView(button("عرض الطلبات والخلاص",()->go("orders")));}
  private void assistant(){
    LinearLayout f=column(); f.setPadding(20,8,20,8);
    EditText e=field(f,"اكتب سؤالك أو أمرك لـ KPA", "",1);
    TextView memory=text(brain.summary(),13,green,false); f.addView(memory);
    new AlertDialog.Builder(this).setTitle("KPA BRAIN • المساعد المتعلّم").setMessage("يتعلّم من تصحيحاتك ويحفظ طريقة العمل على هذا الهاتف.").setView(f).setNegativeButton("إغلاق",null).setPositiveButton("اسأل KPA",(d,w)->{
      String q=e.getText().toString().trim(); if(q.isEmpty()) return;
      brain.log("question",q);
      String learned=brain.recall(q); if(learned==null) learned=Sync.shared(this,q); String ans;
      if(learned!=null) ans=learned;
      else if(q.contains("طلب")||q.contains("خدم")) ans="عندك "+orders.length()+" طلبات. الجديدة: "+count("جديد")+"، قيد الإنجاز: "+count("قيد الإنجاز")+"، المكتملة: "+count("مكتمل");
      else if(q.contains("دين")||q.contains("خلص")){double due=0;for(int i=0;i<orders.length();i++){JSONObject o=orders.optJSONObject(i);due+=Math.max(0,o.optDouble("amount")-o.optDouble("paid"));}ans="المبالغ المتبقية: "+money(due);}
      else if(q.contains("فريق")||q.contains("فني")) ans="عدد الفنيين المسجلين: "+team.length();
      else if(q.contains("مخزون")||q.contains("قطعة")) ans="عدد أصناف المخزون: "+stock.length();
      else ans="ما عنديش إجابة مؤكدة على السؤال هذا. صحّحني بالإجابة الصحيحة ونحفظها باش نستعملها في المرات القادمة.";
      showBrainAnswer(q,ans);
    }).show();
  }
  private void showBrainAnswer(String question,String answer){
    LinearLayout box=column(); box.setPadding(18,12,18,12); box.addView(text(answer,17,ink,true));
    box.addView(text("هل الإجابة صحيحة؟ إذا لا، علّمني الإجابة الصحيحة.",13,Color.GRAY,false));
    new AlertDialog.Builder(this).setTitle("KPA BRAIN").setView(box)
      .setPositiveButton("صحيحة",(d,w)->brain.log("answer_confirmed",question))
      .setNeutralButton("علّمني التصحيح",(d,w)->correctionForm(question))
      .setNegativeButton("إغلاق",null).show();
  }
  private void correctionForm(String question){
    LinearLayout f=column(); f.setPadding(18,8,18,8);
    f.addView(text("السؤال: "+question,14,ink,true));
    EditText correction=field(f,"اكتب الإجابة الصحيحة أو القاعدة التي تريدني نتعلمها", "",1);
    new AlertDialog.Builder(this).setTitle("تعليم KPA من تصحيحك").setView(f)
      .setNegativeButton("إلغاء",null).setPositiveButton("احفظ وتعلّم",(d,w)->{
        String value=correction.getText().toString().trim();
        if(value.isEmpty()){toast("اكتب التصحيح أولاً");return;}
        brain.learnCorrection(question,value); toast("حفظت التصحيح وسأستعمله عند تكرار نفس السؤال.");
      }).show();
  }
  private void startVoice(){if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=0){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO,"android.permission.POST_NOTIFICATIONS"},1);return;}startForegroundService(new Intent(this,ListenService.class));toast("تم تشغيل الاستماع الصوتي. قل: KPA ثم أمر موعد.");}
  @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==0)startForegroundService(new Intent(this,ListenService.class));}
  private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
