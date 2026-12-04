
package com.zipmaster.pro;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.widget.*;

import androidx.documentfile.provider.DocumentFile;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {

    private static final int PICK_FILES = 10;
    private static final int PICK_EDIT = 11;
    private static final int CREATE_ZIP = 12;
    private static final int PICK_ZIP = 13;
    private static final int PICK_FOLDER = 14;

    private static final String BANNER_ID =
            "ca-app-pub-2485966939461144/8832318225";

    private static final String INTERSTITIAL_ID =
            "ca-app-pub-2485966939461144/6849152712";

    private final ArrayList<Uri> selected = new ArrayList<>();

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private LinearLayout root;
    private LinearLayout listBox;

    private TextView status;
    private TextView count;

    private AdView adView;
    private InterstitialAd interstitialAd;

    private Uri zipToExtract;

    private final int blue = Color.rgb(20, 91, 190);
    private final int green = Color.rgb(25, 160, 91);
    private final int red = Color.rgb(220, 65, 65);
    private final int yellow = Color.rgb(242, 176, 35);

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        buildHome();

        MobileAds.initialize(this, initializationStatus -> {
            loadInterstitialAd();

            if (adView != null) {
                adView.loadAd(new AdRequest.Builder().build());
            }
        });
    }

    private int dp(float value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private TextView makeText(
            String value,
            int size,
            int color,
            boolean bold
    ) {
        TextView text = new TextView(this);

        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setGravity(Gravity.CENTER);
        text.setPadding(dp(8), dp(8), dp(8), dp(8));

        if (bold) {
            text.setTypeface(null, Typeface.BOLD);
        }

        return text;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(
                width < 0 ? width : dp(width),
                height < 0 ? height : dp(height)
        );
    }

    private Button makeButton(
            String title,
            int color,
            Runnable action
    ) {
        Button button = new Button(this);

        button.setText(title);
        button.setTextColor(Color.WHITE);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setTypeface(null, Typeface.BOLD);
        button.setBackground(background(color, 16));

        button.setOnClickListener(v -> action.run());

        return button;
    }

    private void buildHome() {

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(12), dp(14), dp(10));
        root.setBackgroundColor(Color.rgb(244, 247, 252));

        ScrollView scroll = new ScrollView(this);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        scroll.addView(content);

        root.addView(
                scroll,
                new LinearLayout.LayoutParams(
                        -1, 0, 1
                )
        );

        TextView header = makeText(
                "📁 ZipMaster Pro\nإدارة وضغط الملفات بسهولة",
                23,
                Color.WHITE,
                true
        );

        header.setBackground(background(blue, 22));
        header.setPadding(dp(12), dp(22), dp(12), dp(22));

        content.addView(header, params(-1, -2));

        TextView intro = makeText(
                "ضغط وفك ملفات ZIP دون الحاجة إلى الإنترنت",
                14,
                Color.DKGRAY,
                false
        );

        content.addView(intro, params(-1, -2));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);

        Button add = makeButton(
                "＋ إضافة ملفات",
                blue,
                () -> pick(PICK_FILES, true)
        );

        Button edit = makeButton(
                "✎ تحرير ملف",
                green,
                () -> pick(PICK_EDIT, false)
        );

        row1.addView(
                add,
                new LinearLayout.LayoutParams(0, dp(75), 1)
        );

        LinearLayout.LayoutParams editParams =
                new LinearLayout.LayoutParams(0, dp(75), 1);

        editParams.setMargins(dp(7), 0, 0, 0);

        row1.addView(edit, editParams);
        content.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);

        Button compress = makeButton(
                "🗜 ضغط ZIP",
                red,
                this::startCompress
        );

        Button extract = makeButton(
                "📂 فك الضغط",
                yellow,
                this::startExtract
        );

        row2.addView(
                compress,
                new LinearLayout.LayoutParams(0, dp(75), 1)
        );

        LinearLayout.LayoutParams extractParams =
                new LinearLayout.LayoutParams(0, dp(75), 1);

        extractParams.setMargins(dp(7), 0, 0, 0);

        row2.addView(extract, extractParams);
        content.addView(row2);

        TextView section = makeText(
                "الملفات المختارة",
                18,
                blue,
                true
        );

        section.setGravity(Gravity.RIGHT);

        content.addView(section, params(-1, -2));

        count = makeText(
                "لم تتم إضافة ملفات بعد",
                14,
                Color.GRAY,
                false
        );

        count.setGravity(Gravity.RIGHT);

        content.addView(count, params(-1, -2));

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);

        content.addView(listBox, params(-1, -2));

        status = makeText(
                "جاهز للعمل",
                13,
                green,
                true
        );

        status.setBackground(background(Color.WHITE, 12));

        root.addView(status, params(-1, -2));

        Button settings = makeButton(
                "⚙ الإعدادات",
                blue,
                this::showSettings
        );

        LinearLayout.LayoutParams settingsParams =
                params(-1, 52);

        settingsParams.topMargin = dp(7);

        root.addView(settings, settingsParams);

        // إعلان البانر أسفل التطبيق
        adView = new AdView(this);
        adView.setAdUnitId(BANNER_ID);
        adView.setAdSize(AdSize.BANNER);

        LinearLayout.LayoutParams adParams =
                new LinearLayout.LayoutParams(-1, -2);

        adParams.topMargin = dp(5);

        root.addView(adView, adParams);

        setContentView(root);

        refreshList();
    }

    // اختيار الملفات
    private void pick(int requestCode, boolean multiple) {

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);

        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");

        intent.putExtra(
                Intent.EXTRA_ALLOW_MULTIPLE,
                multiple
        );

        intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        );

        startActivityForResult(intent, requestCode);
    }

    private void rememberPermission(Uri uri, Intent data) {
        try {
            int flags = data.getFlags()
                    & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

            getContentResolver().takePersistableUriPermission(
                    uri,
                    flags
            );

        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onActivityResult(
            int request,
            int result,
            Intent data
    ) {
        super.onActivityResult(request, result, data);

        if (result != RESULT_OK || data == null) {
            return;
        }

        if (request == PICK_FILES) {

            if (data.getClipData() != null) {

                for (
                        int i = 0;
                        i < data.getClipData().getItemCount();
                        i++
                ) {
                    Uri uri = data.getClipData()
                            .getItemAt(i).getUri();

                    rememberPermission(uri, data);
                    addUri(uri);
                }

            } else if (data.getData() != null) {

                Uri uri = data.getData();

                rememberPermission(uri, data);
                addUri(uri);
            }

            refreshList();

        } else if (request == PICK_EDIT) {

            Uri uri = data.getData();

            if (uri != null) {
                rememberPermission(uri, data);
                editUri(uri);
            }

        } else if (request == CREATE_ZIP) {

            Uri output = data.getData();

            if (output != null) {
                rememberPermission(output, data);
                compressTo(output);
            }

        } else if (request == PICK_ZIP) {

            zipToExtract = data.getData();

            if (zipToExtract != null) {

                rememberPermission(zipToExtract, data);

                Intent folderIntent =
                        new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);

                folderIntent.addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                );

                startActivityForResult(
                        folderIntent,
                        PICK_FOLDER
                );
            }

        } else if (request == PICK_FOLDER) {

            Uri folderUri = data.getData();

            if (folderUri != null && zipToExtract != null) {

                try {
                    int flags = data.getFlags()
                            & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

                    getContentResolver().takePersistableUriPermission(
                            folderUri,
                            flags
                    );
                } catch (Exception ignored) {
                }

                extractTo(folderUri, zipToExtract);
            }
        }
    }

    private void addUri(Uri uri) {

        if (!selected.contains(uri)) {
            selected.add(uri);
        }
    }

    private String getFileName(Uri uri) {

        String name = null;

        try (Cursor cursor = getContentResolver()
                .query(uri, null, null, null, null)) {

            if (cursor != null && cursor.moveToFirst()) {

                int index = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME
                );

                if (index >= 0) {
                    name = cursor.getString(index);
                }
            }

        } catch (Exception ignored) {
        }

        if (name == null || name.trim().isEmpty()) {
            name = "File";
        }

        return name;
    }

    private void refreshList() {

        if (listBox == null || count == null) {
            return;
        }

        listBox.removeAllViews();

        count.setText(
                "عدد الملفات: " + selected.size()
        );

        for (Uri uri : selected) {

            TextView item = makeText(
                    "📄 " + getFileName(uri),
                    14,
                    Color.DKGRAY,
                    false
            );

            item.setGravity(Gravity.RIGHT);
            item.setBackground(background(Color.WHITE, 10));

            LinearLayout.LayoutParams itemParams =
                    params(-1, -2);

            itemParams.bottomMargin = dp(4);

            listBox.addView(item, itemParams);
        }
    }

    // ضغط الملفات
    private void startCompress() {

        if (selected.isEmpty()) {

            toast("أضف ملفاً واحداً على الأقل أولاً");
            return;
        }

        Intent intent = new Intent(
                Intent.ACTION_CREATE_DOCUMENT
        );

        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");

        intent.putExtra(
                Intent.EXTRA_TITLE,
                "ZipMaster_Archive.zip"
        );

        startActivityForResult(intent, CREATE_ZIP);
    }

    private void compressTo(Uri outputUri) {

        ArrayList<Uri> files = new ArrayList<>(selected);

        setBusy("جاري ضغط الملفات...");

        executor.execute(() -> {

            boolean success = false;

            try (OutputStream output =
                         getContentResolver().openOutputStream(outputUri);

                 ZipOutputStream zip =
                         new ZipOutputStream(output)) {

                if (output == null) {
                    throw new IOException("تعذر فتح ملف الحفظ");
                }

                byte[] buffer = new byte[8192];

                Set<String> names = new HashSet<>();

                for (Uri uri : files) {

                    String originalName = getFileName(uri);
                    String entryName = uniqueName(originalName, names);

                    ZipEntry entry = new ZipEntry(entryName);

                    zip.putNextEntry(entry);

                    try (InputStream input =
                                 getContentResolver().openInputStream(uri)) {

                        if (input == null) {
                            throw new IOException(
                                    "تعذر قراءة الملف: " + originalName
                            );
                        }

                        int length;

                        while ((length = input.read(buffer)) != -1) {
                            zip.write(buffer, 0, length);
                        }
                    }

                    zip.closeEntry();
                }

                zip.finish();
                success = true;

            } catch (Exception e) {

                final String error = e.getMessage();

                handler.post(() ->
                        setStatus("فشل الضغط: " + error, red)
                );
            }

            final boolean completed = success;

            handler.post(() -> {

                if (completed) {

                    setStatus(
                            "تم ضغط الملفات بنجاح",
                            green
                    );

                    toast("تم إنشاء ملف ZIP بنجاح");

                    // الإعلان يظهر بعد نجاح الضغط فقط
                    showInterstitialAd();

                }
            });
        });
    }

    private String uniqueName(
            String original,
            Set<String> used
    ) {
        String name = original;
        int number = 1;

        while (used.contains(name)) {

            int dot = original.lastIndexOf('.');

            if (dot > 0) {

                name = original.substring(0, dot)
                        + "_" + number
                        + original.substring(dot);

            } else {

                name = original + "_" + number;
            }

            number++;
        }

        used.add(name);

        return name;
    }

    // فك الضغط
    private void startExtract() {

        Intent intent = new Intent(
                Intent.ACTION_OPEN_DOCUMENT
        );

        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");

        intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        );

        startActivityForResult(intent, PICK_ZIP);
    }

    private void extractTo(
            Uri folderUri,
            Uri zipUri
    ) {

        setBusy("جاري فك الضغط...");

        executor.execute(() -> {

            boolean success = false;

            try {

                DocumentFile rootFolder =
                        DocumentFile.fromTreeUri(this, folderUri);

                if (rootFolder == null || !rootFolder.canWrite()) {
                    throw new IOException(
                            "لا يمكن الكتابة داخل المجلد المختار"
                    );
                }

                try (
                        InputStream input =
                                getContentResolver().openInputStream(zipUri);

                        ZipInputStream zip =
                                new ZipInputStream(input)
                ) {

                    if (input == null) {
                        throw new IOException("تعذر قراءة ملف ZIP");
                    }

                    ZipEntry entry;

                    byte[] buffer = new byte[8192];

                    while ((entry = zip.getNextEntry()) != null) {

                        String path = entry.getName();

                        if (path == null) {
                            zip.closeEntry();
                            continue;
                        }

                        path = path.replace('\\', '/');

                        if (path.startsWith("/")) {
                            throw new IOException(
                                    "مسار غير آمن داخل ملف ZIP"
                            );
                        }

                        String[] parts = path.split("/");
                        boolean unsafe = false;

                        for (String part : parts) {
                            if (part.equals("..")) {
                                unsafe = true;
                                break;
                            }
                        }

                        if (unsafe) {
                            throw new IOException(
                                    "ملف ZIP يحتوي على مسار غير آمن"
                            );
                        }

                        if (path.trim().isEmpty()) {
                            zip.closeEntry();
                            continue;
                        }

                        DocumentFile current = rootFolder;

                        int limit = entry.isDirectory()
                                ? parts.length
                                : parts.length - 1;

                        for (int i = 0; i < limit; i++) {

                            String part = parts[i];

                            if (part.isEmpty() || part.equals(".")) {
                                continue;
                            }

                            current = findOrCreateDirectory(
                                    current,
                                    part
                            );
                        }

                        if (!entry.isDirectory()) {

                            String fileName =
                                    parts[parts.length - 1];

                            if (!fileName.isEmpty()) {

                                DocumentFile file =
                                        createUniqueFile(
                                                current,
                                                fileName
                                        );

                                try (
                                        OutputStream output =
                                                getContentResolver()
                                                        .openOutputStream(
                                                                file.getUri()
                                                        )
                                ) {

                                    if (output == null) {
                                        throw new IOException(
                                                "تعذر إنشاء الملف"
                                        );
                                    }

                                    int length;

                                    while (
                                            (length = zip.read(buffer)) != -1
                                    ) {
                                        output.write(buffer, 0, length);
                                    }
                                }
                            }
                        }

                        zip.closeEntry();
                    }
                }

                success = true;

            } catch (Exception e) {

                final String error = e.getMessage();

                handler.post(() ->
                        setStatus("فشل فك الضغط: " + error, red)
                );
            }

            final boolean completed = success;

            handler.post(() -> {

                if (completed) {

                    setStatus(
                            "تم فك الضغط بنجاح",
                            green
                    );

                    toast("اكتمل فك الضغط بنجاح");
                }
            });
        });
    }

    private DocumentFile findOrCreateDirectory(
            DocumentFile parent,
            String name
    ) throws IOException {

        DocumentFile existing = parent.findFile(name);

        if (existing != null && existing.isDirectory()) {
            return existing;
        }

        if (existing != null) {
            throw new IOException(
                    "يوجد ملف يحمل اسم مجلد مطلوب: " + name
            );
        }

        DocumentFile created =
                parent.createDirectory(name);

        if (created == null) {
            throw new IOException(
                    "تعذر إنشاء المجلد: " + name
            );
        }

        return created;
    }

    private DocumentFile createUniqueFile(
            DocumentFile parent,
            String name
    ) throws IOException {

        String candidate = name;
        int index = 1;

        while (parent.findFile(candidate) != null) {

            int dot = name.lastIndexOf('.');

            if (dot > 0) {

                candidate = name.substring(0, dot)
                        + "_" + index
                        + name.substring(dot);

            } else {

                candidate = name + "_" + index;
            }

            index++;
        }

        DocumentFile file = parent.createFile(
                "application/octet-stream",
                candidate
        );

        if (file == null) {
            throw new IOException(
                    "تعذر إنشاء الملف: " + candidate
            );
        }

        return file;
    }

    // تحرير ملف: إعادة تسمية أو حذف
    private void editUri(Uri uri) {

        DocumentFile file =
                DocumentFile.fromSingleUri(this, uri);

        if (file == null) {
            toast("تعذر الوصول إلى الملف");
            return;
        }

        String[] options = {
                "إعادة تسمية الملف",
                "حذف الملف"
        };

        new AlertDialog.Builder(this)
                .setTitle(getFileName(uri))
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {
                        renameFile(file);
                    } else {
                        deleteFile(file);
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void renameFile(DocumentFile file) {

        EditText input = new EditText(this);

        input.setText(file.getName());

        new AlertDialog.Builder(this)
                .setTitle("اسم الملف الجديد")
                .setView(input)
                .setPositiveButton("حفظ", (dialog, which) -> {

                    String newName =
                            input.getText().toString().trim();

                    if (newName.isEmpty()) {
                        toast("اكتب اسماً صحيحاً");
                        return;
                    }

                    if (file.renameTo(newName)) {
                        toast("تم تغيير الاسم");
                    } else {
                        toast("تعذر تغيير الاسم");
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void deleteFile(DocumentFile file) {

        new AlertDialog.Builder(this)
                .setTitle("حذف الملف")
                .setMessage(
                        "هل تريد حذف هذا الملف نهائياً؟"
                )
                .setPositiveButton("حذف", (dialog, which) -> {

                    if (file.delete()) {
                        toast("تم حذف الملف");
                    } else {
                        toast("تعذر حذف الملف");
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showSettings() {

        String[] options = {
                "مسح قائمة الملفات المختارة",
                "طريقة استخدام التطبيق",
                "معلومات التطبيق"
        };

        new AlertDialog.Builder(this)
                .setTitle("إعدادات ZipMaster Pro")
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {

                        selected.clear();
                        refreshList();

                        toast("تم مسح القائمة");

                    } else if (which == 1) {

                        new AlertDialog.Builder(this)
                                .setTitle("طريقة الاستخدام")
                                .setMessage(
                                        "1- اختر الملفات من إضافة ملفات.\n\n"
                                        + "2- اضغط ضغط ZIP لإنشاء ملف مضغوط.\n\n"
                                        + "3- اختر ملف ZIP من فك الضغط.\n\n"
                                        + "4- اختر المجلد الذي تريد استخراج الملفات إليه.\n\n"
                                        + "5- استخدم تحرير ملف لإعادة التسمية أو الحذف."
                                )
                                .setPositiveButton("حسناً", null)
                                .show();

                    } else {

                        new AlertDialog.Builder(this)
                                .setTitle("ZipMaster Pro")
                                .setMessage(
                                        "الإصدار 1.0\n\n"
                                        + "برنامج لضغط وفك ضغط ملفات ZIP.\n\n"
                                        + "عمليات الملفات تعمل محلياً دون إنترنت."
                                )
                                .setPositiveButton("حسناً", null)
                                .show();
                    }
                })
                .setNegativeButton("إغلاق", null)
                .show();
    }

    // إعلانات AdMob
    private void loadInterstitialAd() {

        AdRequest request =
                new AdRequest.Builder().build();

        InterstitialAd.load(
                this,
                INTERSTITIAL_ID,
                request,
                new InterstitialAdLoadCallback() {

                    @Override
                    public void onAdLoaded(
                            InterstitialAd ad
                    ) {
                        interstitialAd = ad;

                        interstitialAd.setFullScreenContentCallback(
                                new FullScreenContentCallback() {

                                    @Override
                                    public void onAdDismissedFullScreenContent() {
                                        interstitialAd = null;
                                        loadInterstitialAd();
                                    }

                                    @Override
                                    public void onAdFailedToShowFullScreenContent(
                                            com.google.android.gms.ads.AdError error
                                    ) {
                                        interstitialAd = null;
                                        loadInterstitialAd();
                                    }
                                }
                        );
                    }

                    @Override
                    public void onAdFailedToLoad(
                            LoadAdError error
                    ) {
                        interstitialAd = null;
                    }
                }
        );
    }

    private void showInterstitialAd() {

        if (interstitialAd != null) {

            InterstitialAd ad = interstitialAd;
            interstitialAd = null;

            ad.show(this);
        }
    }

    private void setBusy(String message) {

        handler.post(() ->
                setStatus(message, blue)
        );
    }

    private void setStatus(
            String message,
            int color
    ) {

        if (status != null) {
            status.setText(message);
            status.setTextColor(color);
        }
    }

    private void toast(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onPause() {
        if (adView != null) {
            adView.pause();
        }

        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (adView != null) {
            adView.resume();
        }
    }

    @Override
    protected void onDestroy() {

        if (adView != null) {
            adView.destroy();
            adView = null;
        }

        executor.shutdown();

        super.onDestroy();
    }
}
