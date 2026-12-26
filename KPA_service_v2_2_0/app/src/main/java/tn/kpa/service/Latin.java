package tn.kpa.service;

import java.util.*;

/** الدارجة بالحروف اللاتينية والفرنسية: قاموس كلمات، موش تحويل حرف بحرف. */
final class Latin {
  private static final String PAIRS =
      "telephone silencieux=سكت التليفون;mode silencieux=سكت التليفون;"
    + "sakket=سكت;sakkat=سكت;skot=سكت;silencieux=صامت;silence=صامت;telifoun=التليفون;tilifoun=التليفون;telephone=التليفون;portable=التليفون;"
    + "vibreur=فيبرور;rajja3=رجع;rajaa=رجع;sout=الصوت;son=الصوت;3alli=علي;alli=علي;na9es=نقص;nakes=نقص;"
    + "cha3el=شعل;sha3al=شعل;tafi=طفي;taffi=طفي;dhaw=الضو;dhow=الضو;dou=الضو;flash=الفلاش;lampe=الفلاش;"
    + "zid=زيد;fasakh=فسخ;fassa5=فسخ;fasa5=فسخ;maw3ed=موعد;mawed=موعد;rdv=موعد;rendez-vous=موعد;"
    + "ghodwa=غدوه;ghedwa=غدوه;lyoum=اليوم;elyoum=اليوم;"
    + "t3allem=تعلم;ta3allem=تعلم;taalem=تعلم;5las=خلاص;khlas=خلاص;khalas=خلاص;wa9ef=وقف;wakef=وقف;anna=ان;ta3ni=تعني;"
    + "7ot=حط;hot=حط;samet=صامت";

  static String toArabic(String s) {
    if (!s.matches("(?s).*[a-zA-Z].*")) return s;
    String out = " " + s.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim() + " ";
    for (String pair : PAIRS.split(";")) {
      String[] kv = pair.split("=");
      String from = " " + kv[0] + " ", to = " " + kv[1] + " ";
      while (out.contains(from)) out = out.replace(from, to);
    }
    return out.trim();
  }
}
