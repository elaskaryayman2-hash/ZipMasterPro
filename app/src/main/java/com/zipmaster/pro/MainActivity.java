package com.zipmaster.pro;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

import androidx.documentfile.provider.DocumentFile;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.FullScreenContentCallback;

import java.io.*;
import java.util.*;
import java.util.zip.*;

public class MainActivity extends Activity {
    private static final int REQ_PICK_FILES = 101;
    private static final int REQ_CREATE_ZIP = 102;
    private static final int REQ_PICK_ZIP = 103;
    private static final int REQ_PICK_FOLDER = 104;
    private static final String PREFS = "zipmaster_settings";
    private static final String REAL_BANNER = "ca-app-pub-2485966939461144/8832318225";
    private static final String REAL_INTERSTITIAL = "ca-app-pub-2485966939461144/6849152712";
    private static final String TEST_BANNER = "ca-app-pub-3940256099942544/6300978111";
    private static final String TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712";

    private LinearLayout root, content, bannerHost;
    private boolean arabic = true;
    private boolean dark = false;
    private InterstitialAd interstitialAd;
    private AdView bannerAd;
    private final ArrayList<String> history = new ArrayList<>();
    private Uri pendingZipUri;
    private final int navy = Color.rgb(11,31,53);
    private final int teal = Color.rgb(19,168,135);
    private final int bg = Color.rgb(244,247,250);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        arabic = p.getBoolean("arabic", true);
        dark = p.getBoolean("dark", false);
        MobileAds.initialize(this, status -> {});
        buildScreen();
        loadInterstitial();
    }

    private String s(String ar, String en) { return arabic ? ar : en; }
    private int surfaceColor() { return dark ? Color.rgb(22,35,50) : Color.WHITE; }
    private int textColor() { return dark ? Color.WHITE : navy; }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }

    private TextView text(String value, int size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }

    private void buildScreen() {
        root = column();
        root.setBackgroundColor(dark ? Color.rgb(13,25,38) : bg);
        setContentView(root);

        LinearLayout header = column();
        header.setPadding(dp(20), dp(18), dp(20), dp(18));
        header.setBackground(shape(navy, 0));
        LinearLayout top = row();
        TextView logo = text("▣", 30, true, teal);
        top.addView(logo, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout titles = column();
        TextView title = text("ZipMaster Pro", 22, true, Color.WHITE);
        TextView subtitle = text(s("مدير ضغط وفك ضغط الملفات", "File compression manager"), 12, false, 0xFFB8CAD8);
        titles.addView(title); titles.addView(subtitle);
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        Button language = smallButton(arabic ? "EN" : "ع", Color.WHITE, navy);
        language.setOnClickListener(v -> { arabic = !arabic; savePrefs(); buildScreen(); });
        top.addView(language);
        header.addView(top);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        content = column();
        content.setPadding(dp(18), dp(18), dp(18), dp(18));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView welcome = text(s("مرحباً بك في ZipMaster Pro", "Welcome to ZipMaster Pro"), 19, true, textColor());
        content.addView(welcome);
        TextView hint = text(s("اضغط على العملية المطلوبة للبدء", "Choose an operation to get started"), 13, false, 0xFF718096);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2); hp.topMargin = dp(5); hp.bottomMargin = dp(16);
        content.addView(hint, hp);

        addAction("📦", s("ضغط الملفات", "Compress files"), s("اجمع ملفات متعددة في ملف ZIP واحد", "Combine multiple files into one ZIP archive"), teal, this::pickFiles);
        addAction("🗂", s("فك ضغط ملف", "Extract ZIP"), s("استخراج الملفات والمجلدات إلى مكان تختاره", "Extract files and folders to a location you choose"), 0xFF2878C8, this::pickZip);
        addAction("📁", s("استعراض الملفات", "Browse files"), s("اختر الملفات من ذاكرة الهاتف أو بطاقة الذاكرة", "Choose files from phone storage or SD card"), 0xFF6B70C9, this::pickFiles);
        addAction("🕘", s("سجل العمليات", "Operation history"), s("عرض آخر العمليات المنفذة", "View recent operations"), 0xFFDA8B35, this::showHistory);
        addAction("⚙", s("الإعدادات", "Settings"), s("اللغة والمظهر ومعلومات التطبيق", "Language, appearance and app information"), 0xFF607D8B, this::showSettings);

        TextView foot = text(s("تتم معالجة ملفاتك على جهازك ولا نرفعها إلى خوادمنا.", "Your files are processed on your device and are not uploaded to our servers."), 12, false, 0xFF718096);
        foot.setPadding(dp(4), dp(16), dp(4), dp(8));
        content.addView(foot);

        bannerHost = column();
        bannerHost.setGravity(Gravity.CENTER);
        bannerHost.setPadding(dp(4), dp(4), dp(4), dp(4));
        root.addView(bannerHost, new LinearLayout.LayoutParams(-1, -2));
        loadBanner();
    }

    private void addAction(String icon, String title, String desc, int accent, Runnable action) {
        LinearLayout card = row();
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        card.setBackground(shape(surfaceColor(), 16));
        card.setElevation(dp(2));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.bottomMargin = dp(12);
        content.addView(card, cp);

        TextView badge = text(icon, 25, true, Color.WHITE);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(shape(accent, 13));
        card.addView(badge, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout labels = column();
        labels.setPadding(dp(13), 0, dp(8), 0);
        labels.addView(text(title, 16, true, textColor()));
        TextView description = text(desc, 12, false, 0xFF718096);
        description.setPadding(0, dp(3), 0, 0);
        labels.addView(description);
        card.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(text("›", 28, true, accent));
        card.setOnClickListener(v -> action.run());
    }

    private Button smallButton(String label, int bgColor, int fg) {
        Button b = new Button(this);
        b.setText(label); b.setTextSize(12); b.setTextColor(fg);
        b.setAllCaps(false); b.setMinWidth(dp(48)); b.setMinimumHeight(dp(40));
        b.setPadding(dp(8), 0, dp(8), 0); b.setBackground(shape(bgColor, 12));
        return b;
    }

    private void pickFiles() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*"); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_FILES);
    }
    private void pickZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("application/zip"); i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_ZIP);
    }
    private void createZipDestination() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, "ZipMaster_Archive.zip");
        startActivityForResult(i, REQ_CREATE_ZIP);
    }
    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(i, REQ_PICK_FOLDER);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_PICK_FILES) {
            ArrayList<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i=0; i<data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
            } else if (data.getData() != null) uris.add(data.getData());
            if (!uris.isEmpty()) { selectedForZip = uris; createZipDestination(); }
        } else if (requestCode == REQ_CREATE_ZIP) {
            Uri output = data.getData();
            if (selectedForZip != null && output != null) compress(selectedForZip, output);
        } else if (requestCode == REQ_PICK_ZIP) {
            pendingZipUri = data.getData(); pickFolder();
        } else if (requestCode == REQ_PICK_FOLDER) {
            Uri tree = data.getData();
            if (pendingZipUri != null && tree != null) extract(pendingZipUri, tree);
        }
    }
    private ArrayList<Uri> selectedForZip;

    private String displayName(Uri uri) {
        String name = "file";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        } catch (Exception ignored) {}
        return name == null ? "file" : name.replace("/", "_").replace("\\", "_");
    }

    private void compress(ArrayList<Uri> uris, Uri destination) {
        setBusy(true, s("جارٍ ضغط الملفات...", "Compressing files..."));
        new Thread(() -> {
            boolean ok = false; String error = "";
            try (OutputStream raw = getContentResolver().openOutputStream(destination);
                 ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(raw))) {
                if (raw == null) throw new IOException("Cannot open destination");
                byte[] buffer = new byte[64 * 1024];
                HashSet<String> names = new HashSet<>();
                for (Uri uri : uris) {
                    String name = uniqueName(displayName(uri), names);
                    zip.putNextEntry(new ZipEntry(name));
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        if (in == null) throw new IOException("Cannot read selected file");
                        int n; while ((n = in.read(buffer)) != -1) zip.write(buffer, 0, n);
                    }
                    zip.closeEntry();
                }
                zip.finish(); ok = true;
            } catch (Exception e) { error = e.getMessage() == null ? "Unknown error" : e.getMessage(); }
            final boolean success = ok; final String msg = error;
            runOnUiThread(() -> {
                setBusy(false, "");
                if (success) {
                    addHistory(s("ضغط ناجح: ", "Compressed: ") + uris.size() + s(" ملف", " files"));
                    Toast.makeText(this, s("تم إنشاء ملف ZIP بنجاح", "ZIP archive created successfully"), Toast.LENGTH_LONG).show();
                    loadInterstitial();
                    showInterstitialAfterSuccess();
                } else Toast.makeText(this, s("فشل الضغط: ", "Compression failed: ") + msg, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private String uniqueName(String original, Set<String> used) {
        String name = original;
        int n = 2;
        while (used.contains(name)) {
            int dot = original.lastIndexOf('.');
            name = dot > 0 ? original.substring(0,dot) + "_" + n + original.substring(dot) : original + "_" + n;
            n++;
        }
        used.add(name); return name;
    }

    private void extract(Uri zipUri, Uri treeUri) {
        setBusy(true, s("جارٍ فك الضغط...", "Extracting archive..."));
        new Thread(() -> {
            boolean ok = false; String error = "";
            try {
                DocumentFile rootDir = DocumentFile.fromTreeUri(this, treeUri);
                if (rootDir == null || !rootDir.canWrite()) throw new IOException("Destination is not writable");
                getContentResolver().takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                try (InputStream raw = getContentResolver().openInputStream(zipUri);
                     ZipInputStream zin = new ZipInputStream(new BufferedInputStream(raw))) {
                    if (raw == null) throw new IOException("Cannot read ZIP");
                    byte[] buffer = new byte[64 * 1024];
                    ZipEntry entry; int count = 0; long total = 0;
                    while ((entry = zin.getNextEntry()) != null) {
                        if (++count > 10000) throw new IOException("Too many entries in archive");
                        String safe = safeEntryName(entry.getName());
                        if (safe.isEmpty()) { zin.closeEntry(); continue; }
                        DocumentFile target = rootDir;
                        String[] parts = safe.split("/");
                        for (int i=0; i<parts.length; i++) {
                            if (parts[i].isEmpty()) continue;
                            DocumentFile child = target.findFile(parts[i]);
                            boolean last = i == parts.length - 1;
                            if (last && !entry.isDirectory()) {
                                if (child != null) child.delete();
                                child = target.createFile("application/octet-stream", parts[i]);
                                if (child == null) throw new IOException("Cannot create output file");
                                try (OutputStream out = getContentResolver().openOutputStream(child.getUri())) {
                                    int n;
                                    while ((n = zin.read(buffer)) != -1) {
                                        total += n;
                                        if (total > 1024L*1024L*1024L) throw new IOException("Archive exceeds 1 GB extraction limit");
                                        out.write(buffer, 0, n);
                                    }
                                }
                            } else {
                                if (child == null) child = target.createDirectory(parts[i]);
                                if (child == null) throw new IOException("Cannot create output folder");
                                target = child;
                            }
                        }
                        zin.closeEntry();
                    }
                }
                ok = true;
            } catch (Exception e) { error = e.getMessage() == null ? "Unknown error" : e.getMessage(); }
            final boolean success = ok; final String msg = error;
            runOnUiThread(() -> {
                setBusy(false, "");
                if (success) {
                    addHistory(s("فك ضغط ناجح", "Extraction completed"));
                    Toast.makeText(this, s("تم فك الضغط بنجاح", "Archive extracted successfully"), Toast.LENGTH_LONG).show();
                } else Toast.makeText(this, s("فشل فك الضغط: ", "Extraction failed: ") + msg, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private String safeEntryName(String name) throws IOException {
        if (name == null || name.startsWith("/") || name.startsWith("\\") || name.matches("^[A-Za-z]:.*"))
            throw new IOException("Unsafe archive path");
        String normalized = name.replace('\\','/');
        ArrayList<String> clean = new ArrayList<>();
        for (String part : normalized.split("/")) {
            if (part.equals("..")) throw new IOException("Unsafe archive path");
            if (!part.isEmpty() && !part.equals(".")) clean.add(part);
        }
        StringBuilder joined = new StringBuilder();
        for (String part : clean) {
            if (joined.length() > 0) joined.append('/');
            joined.append(part);
        }
        return joined.toString();
    }

    private void setBusy(boolean busy, String message) {
        runOnUiThread(() -> {
            if (busy) Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        });
    }

    private void loadBanner() {
        if (bannerHost == null) return;
        bannerHost.removeAllViews();
        bannerAd = new AdView(this);
        bannerAd.setAdUnitId(BuildConfig.USE_TEST_ADS ? TEST_BANNER : REAL_BANNER);
        bannerAd.setAdSize(AdSize.BANNER);
        bannerHost.addView(bannerAd, new LinearLayout.LayoutParams(-1, -2));
        bannerAd.loadAd(new AdRequest.Builder().build());
    }

    private void loadInterstitial() {
        String id = BuildConfig.USE_TEST_ADS ? TEST_INTERSTITIAL : REAL_INTERSTITIAL;
        InterstitialAd.load(this, id, new AdRequest.Builder().build(),
            new InterstitialAdLoadCallback() {
                @Override public void onAdLoaded(InterstitialAd ad) { interstitialAd = ad; }
                @Override public void onAdFailedToLoad(LoadAdError error) { interstitialAd = null; }
            });
    }

    private void showInterstitialAfterSuccess() {
        if (interstitialAd == null) return;
        InterstitialAd ad = interstitialAd; interstitialAd = null;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() { loadInterstitial(); }
            @Override public void onAdFailedToShowFullScreenContent(com.google.android.gms.ads.AdError error) { loadInterstitial(); }
        });
        ad.show(this);
    }

    private void addHistory(String item) {
        history.add(0, item + " • " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date()));
        if (history.size() > 30) history.remove(history.size()-1);
    }

    private void showHistory() {
        StringBuilder b = new StringBuilder();
        if (history.isEmpty()) b.append(s("لا توجد عمليات حتى الآن.", "No operations yet."));
        else for (String h : history) b.append("• ").append(h).append("\n");
        new android.app.AlertDialog.Builder(this).setTitle(s("سجل العمليات", "Operation history"))
            .setMessage(b.toString()).setPositiveButton(s("إغلاق", "Close"), null).show();
    }

    private void showSettings() {
        String[] items = { s("تغيير اللغة (عربي / English)", "Change language (Arabic / English)"),
                           s("تغيير المظهر (فاتح / داكن)", "Change appearance (Light / Dark)"),
                           s("حول التطبيق", "About") };
        new android.app.AlertDialog.Builder(this).setTitle(s("الإعدادات", "Settings"))
            .setItems(items, (d, which) -> {
                if (which == 0) { arabic = !arabic; savePrefs(); buildScreen(); }
                else if (which == 1) { dark = !dark; savePrefs(); buildScreen(); }
                else new android.app.AlertDialog.Builder(this).setTitle("ZipMaster Pro 3.0")
                    .setMessage(s("أداة محلية لضغط وفك ضغط ملفات ZIP. لا يتم رفع ملفاتك إلى خوادمنا.", "Offline ZIP compression and extraction. Your files are not uploaded to our servers."))
                    .setPositiveButton(s("موافق", "OK"), null).show();
            }).setNegativeButton(s("إغلاق", "Close"), null).show();
    }

    private void savePrefs() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("arabic", arabic).putBoolean("dark", dark).apply();
    }

    @Override protected void onDestroy() {
        if (bannerAd != null) bannerAd.destroy();
        super.onDestroy();
    }
}
