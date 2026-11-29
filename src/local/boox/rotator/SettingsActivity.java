package local.boox.rotator;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.util.List;

/** Plain, e-ink friendly Reverie Home screen: bottom-button single / double / long press actions; page buttons: swap, and apps where they act as volume keys or scroll. */
public class SettingsActivity extends Activity {
    private List<String[]> actions;
    private SharedPreferences prefs;
    private TextView volBtn, scrollBtn;
    private android.widget.Switch swapSw;
    private LinearLayout setup;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(KeyService.PREFS, MODE_PRIVATE);
        actions = Actions.all(this);
        String[] labels = new String[actions.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = actions.get(i)[1];

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        col.setPadding(pad, pad, pad, pad);
        col.setBackgroundColor(Color.WHITE);

        col.addView(text("Reverie", 26, true));
        setup = new LinearLayout(this);
        setup.setOrientation(LinearLayout.VERTICAL);
        col.addView(setup);

        TextView home = text("Reverie Home", 22, true);
        home.setPadding(0, dp(32), 0, 0);
        col.addView(home);

        row(col, labels, "Single press", KeyService.SINGLE, KeyService.DEF_SINGLE);
        row(col, labels, "Double press", KeyService.DOUBLE, KeyService.DEF_DOUBLE);
        row(col, labels, "Long press", KeyService.LONG, KeyService.DEF_LONG);

        TextView pt = text("Page Turn Buttons", 22, true);
        pt.setPadding(0, dp(32), 0, 0);
        col.addView(pt);

        // The swap label with an on/off switch on the same line.
        LinearLayout swapRow = new LinearLayout(this);
        swapRow.setOrientation(LinearLayout.HORIZONTAL);
        swapRow.setGravity(Gravity.CENTER_VERTICAL);
        swapRow.setPadding(0, dp(24), 0, 0);
        swapRow.addView(text("Swap Next and Previous", 18, true), new LinearLayout.LayoutParams(0, -2, 1f));
        swapSw = new android.widget.Switch(this);
        swapSw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                if (on == prefs.getBoolean(PageKeys.SWAP, false)) return;
                prefs.edit().putBoolean(PageKeys.SWAP, on).apply();
                // Reverie is in front, so no volume keys; KeyService adjusts per app when it runs.
                PageKeys.apply(SettingsActivity.this, on, false);
            }
        });
        swapRow.addView(swapSw, new LinearLayout.LayoutParams(-2, -2));
        col.addView(swapRow);

        volBtn = appsRow(col, "Act as Volume Keys In", KeyService.VOL_APPS);
        scrollBtn = appsRow(col, "Scroll Up/Down In", KeyService.SCROLL_APPS);
        updateAppBtns();

        Button acc = new Button(this);
        acc.setText("Open Accessibility settings");
        acc.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(32);
        col.addView(acc, lp);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.WHITE);
        sv.addView(col);
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        buildSetup();
        swapSw.setEnabled(PageKeys.allowed(this));
        swapSw.setChecked(prefs.getBoolean(PageKeys.SWAP, false));
    }

    /** Setup checklist (details in README): each missing piece gets a button. */
    private void buildSetup() {
        setup.removeAllViews();
        String pkg = getPackageName();
        String notif = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        String a11y = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean notifOn = notif != null && notif.contains(pkg + "/");
        boolean a11yOn = a11y != null && a11y.contains(pkg + "/");
        boolean canWrite = android.os.Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(this);
        boolean ksync = installed("com.onyx.android.ksync");

        TextView h = text("Setup", 18, true);
        h.setPadding(0, dp(20), 0, dp(4));
        setup.addView(h);
        step(notifOn, "Notification access",
                new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        step(a11yOn, "Accessibility: Reverie Home",
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        step(canWrite, "Modify system settings",
                new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:" + pkg)));
        step(ksync, "Onyx ksync installed", null);
    }

    private void step(boolean ok, String label, final Intent fix) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        TextView t = text((ok ? "\u2713  " : "\u2717  ") + label, 15, !ok);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (!ok && fix != null) {
            Button b = new Button(this);
            b.setText("Turn on");
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { try { startActivity(fix); } catch (Exception e) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS)); } }
            });
            row.addView(b, new LinearLayout.LayoutParams(-2, -2));
        }
        setup.addView(row);
    }

    private boolean installed(String p) {
        try { getPackageManager().getPackageInfo(p, 0); return true; } catch (Exception e) { return false; }
    }

    private void row(LinearLayout col, String[] labels, String title, final String key, String def) {
        TextView t = text(title, 18, true);
        t.setPadding(0, dp(24), 0, dp(4));
        col.addView(t);
        Spinner sp = new Spinner(this, Spinner.MODE_DIALOG);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        sp.setPrompt(title);
        String cur = prefs.getString(key, def);
        for (int i = 0; i < actions.size(); i++) if (actions.get(i)[0].equals(cur)) sp.setSelection(i);
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                prefs.edit().putString(key, actions.get(pos)[0]).apply();
            }
            public void onNothingSelected(AdapterView<?> p) {}
        });
        col.addView(sp, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Same look as the press rows: bold title, then a spinner-style field that opens the app picker. */
    private TextView appsRow(LinearLayout col, String title, final String key) {
        TextView t = text(title, 18, true);
        t.setPadding(0, dp(24), 0, dp(4));
        col.addView(t);
        TextView f = new TextView(this, null, android.R.attr.spinnerStyle);
        f.setTextAppearance(this, android.R.style.TextAppearance_Widget_TextView_SpinnerItem);
        f.setTextColor(Color.BLACK);
        f.setPadding(f.getPaddingLeft() + dp(8), f.getPaddingTop(), f.getPaddingRight(), f.getPaddingBottom());
        f.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickApps(key); } });
        col.addView(f, new LinearLayout.LayoutParams(-1, -2));
        return f;
    }

    private java.util.Set<String> apps(String key) {
        return new java.util.HashSet<>(key.equals(KeyService.VOL_APPS)
                ? prefs.getStringSet(key, KeyService.DEF_VOL_APPS) : prefs.getStringSet(key, new java.util.HashSet<String>()));
    }

    private void updateAppBtns() {
        volBtn.setText(appNames(apps(KeyService.VOL_APPS)));
        scrollBtn.setText(appNames(apps(KeyService.SCROLL_APPS)));
    }

    private String appNames(java.util.Set<String> sel) {
        StringBuilder sb = new StringBuilder();
        for (String[] a : actions)
            if (a[0].startsWith("app:") && sel.contains(a[0].substring(4)))
                sb.append(sb.length() == 0 ? "" : ", ").append(a[1].substring(5));
        return sb.length() == 0 ? "None" : sb.toString();
    }

    /**
     * Ticks the apps for one page-button mode. An app has one mode: apps of the other list are shown grey with
     * that mode's name, and ticking one moves it to this list.
     */
    private void pickApps(final String key) {
        final boolean vol = key.equals(KeyService.VOL_APPS);
        final String otherKey = vol ? KeyService.SCROLL_APPS : KeyService.VOL_APPS;
        final java.util.ArrayList<String> pkgs = new java.util.ArrayList<>();
        java.util.ArrayList<String> names = new java.util.ArrayList<>();
        for (String[] a : actions) if (a[0].startsWith("app:")) { pkgs.add(a[0].substring(4)); names.add(a[1].substring(5)); }
        final java.util.Set<String> sel = apps(key), other = apps(otherKey);
        final String otherName = vol ? "  (Scroll)" : "  (Volume Keys)";
        final ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_multiple_choice, names) {
            @Override public View getView(int pos, View v, android.view.ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, v, parent);
                boolean grey = other.contains(pkgs.get(pos)) && !list.isItemChecked(pos);
                t.setText(getItem(pos) + (grey ? otherName : ""));
                t.setTextColor(grey ? Color.GRAY : Color.BLACK);
                return t;
            }
        });
        for (int i = 0; i < pkgs.size(); i++) list.setItemChecked(i, sel.contains(pkgs.get(i)));
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                ((ArrayAdapter<?>) list.getAdapter()).notifyDataSetChanged();
            }
        });
        new android.app.AlertDialog.Builder(this)
            .setTitle(vol ? "Page buttons act as volume keys in" : "Page buttons scroll up/down in")
            .setView(list)
            .setPositiveButton("OK", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) {
                    sel.clear();
                    for (int i = 0; i < pkgs.size(); i++) if (list.isItemChecked(i)) sel.add(pkgs.get(i));
                    other.removeAll(sel);
                    prefs.edit().putStringSet(key, sel).putStringSet(otherKey, other).apply();
                    updateAppBtns();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.BLACK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.START);
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
