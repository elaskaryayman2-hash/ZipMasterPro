package com.zipmaster.pro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.documentfile.provider.DocumentFile;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private static final int REQ_FILES = 100;
    private static final int REQ_ZIP = 101;
    private static final int REQ_FOLDER = 102;

    // AdMob IDs supplied by the app owner.
    private static final String BANNER_AD_UNIT_ID =
            "ca-app-pub-2485966939461144/8832318225";
    private static final String INTERSTITIAL_AD_UNIT_ID =
            "ca-app-pub-2485966939461144/6849152712";

    private final ArrayList<Uri> selectedFiles = new ArrayList<>();
    private final ArrayList<String> selectedNames = new ArrayList<>();

    private LinearLayout fileList;
    private TextView status;
    private TextView count;
    private AdView adView;
    private InterstitialAd interstitialAd;
    private Uri pendingZip;
    private boolean extracting = false;
    private boolean adsInitialized = false;
    private boolean operationRunning = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        initializeAds();
    }

    private void initializeAds() {
        MobileAds.initialize(this, initializationStatus -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            adsInitialized = true;
            if (adView != null) {
                adView.loadAd(new AdRequest.Builder().build());
            }
            loadInterstitialAd();
        }));
    }

    private void loadInterstitialAd() {
        if (!adsInitialized || isFinishing() || isDestroyed()) return;

        InterstitialAd.load(
                this,
                INTERSTITIAL_AD_UNIT_ID,
                new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback() {
                    @Override
                    public void onAdLoaded(InterstitialAd ad) {
                        interstitialAd = ad;
                    }

                    @Override
                    public void onAdFailedToLoad(LoadAdError error) {
                        interstitialAd = null;
                    }
                }
        );
    }

    private void showInterstitialAfterSuccessfulCompression() {
        if (interstitialAd == null || isFinishing() || isDestroyed()) {
            // The ZIP operation has already succeeded; never delay or block it for an ad.
            return;
        }

        InterstitialAd adToShow = interstitialAd;
        interstitialAd = null;

        adToShow.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                interstitialAd = null;
                loadInterstitialAd();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError adError) {
                interstitialAd = null;
                loadInterstitialAd();
            }

            @Override
            public void onAdShowedFullScreenContent() {
                // The full-screen ad is now being displayed.
            }
        });

        adToShow.show(this);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(242, 246, 255));
        root.setPadding(dp(16), dp(14), dp(16), dp(8));

        TextView title = new TextView(this);
        title.setText("ZipMaster Pro");
        title.setTextColor(Color.WHITE);
        title.setTextSize(25);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(null, 1);
        title.setPadding(8, dp(22), 8, dp(22));
        title.setBackgroundColor(Color.rgb(12, 67, 155));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView subtitle = new TextView(this);
        subtitle.setText("ضغط الملفات • فك الضغط • إدارة الملفات");
        subtitle.setTextColor(Color.rgb(35, 60, 95));
        subtitle.setTextSize(14);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(4, dp(12), 4, dp(12));
        root.addView(subtitle);

        Button add = makeButton("＋ إضافة ملفات");
        add.setOnClickListener(v -> pickFiles());
        root.addView(add);

        Button compress = makeButton("ضغط الملفات إلى ZIP");
        compress.setOnClickListener(v -> {
            if (operationRunning) {
                toast("انتظر انتهاء العملية الحالية");
            } else if (selectedFiles.isEmpty()) {
                toast("أضف ملفات أولاً");
            } else {
                extracting = false;
                pendingZip = null;
                pickDestinationFolder();
            }
        });
        root.addView(compress);

        Button extract = makeButton("فك ضغط ملف ZIP");
        extract.setOnClickListener(v -> {
            if (operationRunning) {
                toast("انتظر انتهاء العملية الحالية");
            } else {
                pickZip();
            }
        });
        root.addView(extract);

        Button clear = makeButton("مسح قائمة الملفات");
        clear.setBackgroundTintList(ColorStateList.valueOf(Color.rgb(90, 105, 125)));
        clear.setOnClickListener(v -> {
            selectedFiles.clear();
            selectedNames.clear();
            refreshFiles();
            setStatus("تم مسح القائمة");
        });
        root.addView(clear);

        count = new TextView(this);
        count.setTextColor(Color.rgb(20, 45, 80));
        count.setTextSize(16);
        count.setTypeface(null, 1);
        count.setPadding(2, dp(12), 2, dp(6));
        root.addView(count);

        ScrollView scroll = new ScrollView(this);
        fileList = new LinearLayout(this);
        fileList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(fileList);

        LinearLayout.LayoutParams scrollParams =
                new LinearLayout.LayoutParams(-1, 0, 1);
        scrollParams.topMargin = dp(4);
        root.addView(scroll, scrollParams);

        status = new TextView(this);
        status.setText("جاهز للعمل. تتم معالجة الملفات محلياً على الهاتف.");
        status.setTextColor(Color.DKGRAY);
        status.setTextSize(12);
        status.setPadding(4, dp(8), 4, dp(8));
        root.addView(status);

        adView = new AdView(this);
        adView.setAdSize(AdSize.BANNER);
        adView.setAdUnitId(BANNER_AD_UNIT_ID);
        root.addView(adView, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
        refreshFiles();
    }

    private Button makeButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(15);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setBackgroundTintList(
                ColorStateList.valueOf(Color.rgb(20, 91, 190)));
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(7);
        button.setLayoutParams(params);
        return button;
    }

    private void pickFiles() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, REQ_FILES);
    }

    private void pickZip() {
        // Use */* because some Android document providers do not expose ZIP MIME types consistently.
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, REQ_ZIP);
    }

    private void pickDestinationFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQ_FOLDER);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == REQ_FILES) {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    addUri(data.getClipData().getItemAt(i).getUri(), data);
                }
            } else if (data.getData() != null) {
                addUri(data.getData(), data);
            }
            refreshFiles();
            setStatus("تمت إضافة الملفات");
        } else if (requestCode == REQ_ZIP) {
            pendingZip = data.getData();
            if (pendingZip != null) {
                extracting = true;
                pickDestinationFolder();
            }
        } else if (requestCode == REQ_FOLDER) {
            Uri treeUri = data.getData();
            if (treeUri == null) {
                setStatus("لم يتم اختيار مجلد");
                return;
            }
            try {
                int flags = data.getFlags()
                        & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                getContentResolver().takePersistableUriPermission(treeUri, flags);
            } catch (Exception ignored) {
                // Some providers return a temporary grant; continue while it remains valid.
            }

            if (extracting && pendingZip != null) {
                extractZip(pendingZip, treeUri);
            } else {
                createZip(treeUri);
            }
        }
    }

    private void addUri(Uri uri, Intent data) {
        if (uri == null || selectedFiles.contains(uri)) return;
        try {
            int flags = data.getFlags()
                    & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getContentResolver().takePersistableUriPermission(uri, flags);
        } catch (Exception ignored) {
            // Keep the temporary URI permission if persistence is unsupported.
        }

        selectedFiles.add(uri);
        String name = queryName(uri);
        selectedNames.add(name == null || name.trim().isEmpty() ? "ملف" : name);
    }

    private String queryName(Uri uri) {
        try (android.database.Cursor cursor = getContentResolver().query(
                uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME},
                null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception ignored) {
        }
        return uri.getLastPathSegment();
    }

    private void refreshFiles() {
        if (fileList == null) return;
        fileList.removeAllViews();
        if (count != null) {
            count.setText("الملفات المحددة: " + selectedFiles.size());
        }

        for (int i = 0; i < selectedNames.size(); i++) {
            final int index = i;
            TextView item = new TextView(this);
            item.setText("📄  " + selectedNames.get(i) + "    ×");
            item.setTextColor(Color.rgb(25, 48, 75));
            item.setTextSize(14);
            item.setPadding(dp(10), dp(12), dp(10), dp(12));
            item.setBackgroundColor(Color.WHITE);

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(-1, -2);
            params.bottomMargin = dp(5);
            fileList.addView(item, params);

            item.setOnClickListener(v -> {
                if (index >= selectedNames.size()) return;
                new AlertDialog.Builder(this)
                        .setTitle("إزالة الملف من القائمة؟")
                        .setMessage(selectedNames.get(index))
                        .setNegativeButton("إلغاء", null)
                        .setPositiveButton("إزالة", (dialog, which) -> {
                            selectedFiles.remove(index);
                            selectedNames.remove(index);
                            refreshFiles();
                        })
                        .show();
            });
        }
    }

    private void createZip(Uri treeUri) {
        if (operationRunning) return;
        operationRunning = true;
        setStatus("جارٍ إنشاء ملف ZIP...");

        new Thread(() -> {
            String zipName = "ZipMaster_" + System.currentTimeMillis() + ".zip";
            try {
                DocumentFile folder = DocumentFile.fromTreeUri(this, treeUri);
                if (folder == null) throw new Exception("المجلد غير صالح");

                DocumentFile outFile =
                        folder.createFile("application/zip", zipName);
                if (outFile == null) throw new Exception("تعذر إنشاء ملف ZIP");

                OutputStream raw = getContentResolver()
                        .openOutputStream(outFile.getUri());
                if (raw == null) throw new Exception("تعذر فتح ملف الحفظ");

                try (OutputStream output = raw;
                     ZipOutputStream zip = new ZipOutputStream(
                             new BufferedOutputStream(output))) {
                    byte[] buffer = new byte[8192];

                    for (int i = 0; i < selectedFiles.size(); i++) {
                        Uri uri = selectedFiles.get(i);
                        String entryName = safeEntryName(selectedNames.get(i));

                        InputStream input =
                                getContentResolver().openInputStream(uri);
                        if (input == null) {
                            throw new Exception("تعذر قراءة الملف: " + entryName);
                        }

                        try (InputStream in = new BufferedInputStream(input)) {
                            zip.putNextEntry(new ZipEntry(entryName));
                            int length;
                            while ((length = in.read(buffer)) != -1) {
                                zip.write(buffer, 0, length);
                            }
                            zip.closeEntry();
                        }
                    }
                    zip.finish();
                }

                runOnUiThread(() -> {
                    operationRunning = false;
                    setStatus("تم إنشاء الملف بنجاح: " + zipName);
                    showInterstitialAfterSuccessfulCompression();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    operationRunning = false;
                    setStatus("فشل الضغط: " + readableError(e));
                });
            }
        }).start();
    }

    private void extractZip(Uri zipUri, Uri treeUri) {
        if (operationRunning) return;
        operationRunning = true;
        setStatus("جارٍ فك الضغط...");

        new Thread(() -> {
            int extractedCount = 0;
            try {
                DocumentFile folder = DocumentFile.fromTreeUri(this, treeUri);
                if (folder == null) throw new Exception("المجلد غير صالح");

                InputStream raw = getContentResolver().openInputStream(zipUri);
                if (raw == null) throw new Exception("تعذر قراءة ملف ZIP");

                try (InputStream input = new BufferedInputStream(raw);
                     ZipInputStream zip = new ZipInputStream(input)) {
                    byte[] buffer = new byte[8192];
                    ZipEntry entry;

                    while ((entry = zip.getNextEntry()) != null) {
                        String entryName = entry.getName();

                        // Reject absolute paths and traversal attempts.
                        if (entryName == null
                                || entryName.trim().isEmpty()
                                || entryName.startsWith("/")
                                || entryName.startsWith("\\")
                                || entryName.contains("../")
                                || entryName.equals("..")
                                || entryName.contains("\\")) {
                            zip.closeEntry();
                            continue;
                        }

                        if (entry.isDirectory()) {
                            zip.closeEntry();
                            continue;
                        }

                        // This simple version writes files into the chosen folder.
                        String cleanName = entryName.substring(
                                entryName.lastIndexOf('/') + 1);
                        cleanName = safeEntryName(cleanName);
                        if (cleanName.isEmpty()) {
                            zip.closeEntry();
                            continue;
                        }

                        DocumentFile outputFile = folder.createFile(
                                "application/octet-stream", cleanName);
                        if (outputFile == null) {
                            throw new Exception("تعذر إنشاء الملف: " + cleanName);
                        }

                        OutputStream output =
                                getContentResolver().openOutputStream(outputFile.getUri());
                        if (output == null) {
                            throw new Exception("تعذر حفظ الملف: " + cleanName);
                        }

                        try (OutputStream out = new BufferedOutputStream(output)) {
                            int length;
                            while ((length = zip.read(buffer)) != -1) {
                                out.write(buffer, 0, length);
                            }
                        }
                        extractedCount++;
                        zip.closeEntry();
                    }
                }

                final int total = extractedCount;
                runOnUiThread(() -> {
                    operationRunning = false;
                    setStatus("اكتمل فك الضغط. عدد الملفات: " + total);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    operationRunning = false;
                    setStatus("فشل فك الضغط: " + readableError(e));
                });
            }
        }).start();
    }

    private String safeEntryName(String name) {
        if (name == null) return "file";
        String clean = name.replace("\\", "_")
                .replace("/", "_")
                .replace("..", "_")
                .trim();
        return clean.isEmpty() ? "file" : clean;
    }

    private String readableError(Exception error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty()
                ? error.getClass().getSimpleName()
                : message;
    }

    private void setStatus(String message) {
        if (status != null) status.setText(message);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adView != null) adView.resume();
    }

    @Override
    protected void onPause() {
        if (adView != null) adView.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (adView != null) {
            adView.destroy();
            adView = null;
        }
        interstitialAd = null;
        super.onDestroy();
    }
}
