// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.link;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.LocaleList;

/** On-screen text, read from res/values/strings.xml in the phone's language or the one chosen in the app. */
public final class Str {
  private static String PREFS = "watch";
  public static final String VERSION = "1.0.5-beta5";
  private static final String KEY = "app_language";
  private static volatile Context app, fixed;
  private static volatile String fixedTag = "";

  /** Languages the app has text for, in the order shown. Keep res/xml/locales_config.xml in step. */
  static final String[] LANGUAGES = {"en", "zh-CN", "de", "es", "fr", "pt-BR", "ru", "hi"};
  /** Each language's name written in that language, matching LANGUAGES. */
  private static final String[] NAMES = {"English", "简体中文", "Deutsch", "Español", "Français", "Português (Brasil)", "Русский", "हिन्दी"};

  private Str() {}

  /** Called first by every screen and service. Each app keeps the choice with its own settings. */
  public static void init(Context c, String prefs) { app = c.getApplicationContext() == null ? c : c.getApplicationContext(); PREFS = prefs; }

  public static String t(int id) { return context().getString(id); }

  public static String f(int id, Object... args) { return context().getString(id, args); }

  /** Counted text, with the right plural form for the language. */
  public static String q(int id, int n, Object... args) { return context().getResources().getQuantityString(id, n, args); }

  /** The in-app choice: "" follows the phone (and Android's App languages); a tag from LANGUAGES fixes the language. */
  public static String language() {
    String tag = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
    for (String l : LANGUAGES) if (l.equals(tag)) return tag;
    return "";
  }

  private static void choose(String tag) { app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit(); }

  /** The name shown in Settings, written in its own language. */
  public static String name(String tag) {
    for (int i = 0; i < LANGUAGES.length; i++) if (LANGUAGES[i].equals(tag)) return NAMES[i];
    return t(R.string.language_automatic);
  }

  /** Call from attachBaseContext so a screen, its dialogs and its layouts all use the chosen language. */
  public static void apply(Activity a) {
    String tag = language();
    if (!tag.isEmpty()) a.applyOverrideConfiguration(only(tag));
  }

  private static Configuration only(String tag) {
    Configuration c = new Configuration();
    c.setLocales(LocaleList.forLanguageTags(tag));
    return c;
  }

  /** The Language list, each language in its own name. */
  public static void choose(Activity a) {
    String[] labels = new String[LANGUAGES.length + 1];
    int now = 0;
    for (int i = 0; i < labels.length; i++) {
      labels[i] = i == 0 ? t(R.string.language_automatic) : NAMES[i - 1];
      if (i > 0 && LANGUAGES[i - 1].equals(language())) now = i;
    }
    new android.app.AlertDialog.Builder(a).setTitle(t(R.string.language)).setSingleChoiceItems(labels, now, (d, n) -> {
      choose(n == 0 ? "" : LANGUAGES[n - 1]);
      d.dismiss();
      a.recreate();
    }).setNegativeButton(t(R.string.cancel), null).show();
  }

  public static String number(String format, double v) { return String.format(english() ? java.util.Locale.UK : context().getResources().getConfiguration().getLocales().get(0), format, v); }

  static boolean english() { return "en".equals(t(R.string.language_code)); }

  private static java.util.Map<String, Integer> whole;
  private static java.util.List<Object[]> parts;

  /**
   * Shows a status or an error. The apps keep these in English and send them between the watch and the phone, so an
   * older version on the other device still works and each screen shows them in its own language.
   */
  public static String show(String s) {
    if (s == null || s.isEmpty() || english()) return s;
    String d = one(s);
    if (d != null) return d;
    if (s.contains(" · ")) {
      StringBuilder b = new StringBuilder();
      for (String p : s.split(" · ")) b.append(b.length() > 0 ? " · " : "").append(show(p));
      return b.toString();
    }
    int c = s.indexOf(": ");
    String head = c > 0 ? one(s.substring(0, c)) : null;
    if (head == null) return s;
    String reason = s.substring(c + 2);
    String tail = one(reason);
    // A reason with no translation is still worth reading, so it is kept as it came.
    if (tail == null) tail = tidy(reason);
    return tail.isEmpty() ? head : f(R.string.with_reason, head, tail);
  }

  /** ": " and the reason for a failure, ready to add to a heading, or nothing if there is no useful reason. */
  public static String because(Throwable e) {
    String reason = e == null ? "" : tidy(e.getMessage());
    return reason.isEmpty() ? "" : ": " + reason;
  }

  /** Removes addresses, file paths and Java class names from a system message and keeps it short enough to read. */
  public static String tidy(String s) {
    if (s == null) return "";
    s = s.replaceAll("\\S*://\\S*", "").replaceAll("(^|\\s)/\\S+", "$1")
        .replaceAll("\\b(?:[A-Za-z_$][\\w$]*\\.)+[\\w$]*(?:Exception|Error)\\b:?", "").replaceAll("\\s+", " ").trim();
    return s.length() > 90 ? s.substring(0, 89).trim() + "…" : s;
  }

  private static synchronized String one(String s) {
    if (whole == null) {
      java.util.Map<String, Integer> w = new java.util.HashMap<>();
      parts = new java.util.ArrayList<>();
      android.content.res.Resources en = app.createConfigurationContext(only("en")).getResources();
      for (java.lang.reflect.Field f : R.string.class.getFields()) try {
        int id = f.getInt(null);
        String v = en.getString(id);
        if (v.contains("%1$s") && !v.contains("%2$s")) parts.add(new Object[] {java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(v.replace("%%", "%")).replace("%1$s", "\\E(.{1,40})\\Q")), id});
        else w.put(v, id);
      } catch (IllegalAccessException ignored) {}
      java.util.Collections.sort(parts, (x, y) -> y[0].toString().length() - x[0].toString().length());
      whole = w;
    }
    Integer id = whole.get(s);
    if (id != null) return t(id);
    for (Object[] p : parts) {
      java.util.regex.Matcher m = ((java.util.regex.Pattern) p[0]).matcher(s);
      if (m.matches()) return f((Integer) p[1], show(m.group(1)));
    }
    return null;
  }

  /** The app's context in the language being shown. */
  public static Context context() {
    String tag = language();
    if (tag.isEmpty()) return app;
    Context c = fixed;
    if (c == null || !tag.equals(fixedTag)) { c = app.createConfigurationContext(only(tag)); fixed = c; fixedTag = tag; }
    return c;
  }
}
