package com.zipmaster.pro;

import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;

import java.io.*;
import java.util.*;
import java.util.zip.*;

// استيراد مكتبات AdMob المخصصة للإعلانات
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

public class MainActivity extends Activity {

    private static final int PICK_FILES = 10;  
    private static final int PICK_EDIT = 11;  
    private static final int CREATE_ZIP = 12;  
    private static final int PICK_ZIP = 13;  
    private static final int PICK_FOLDER = 14;  

    private final ArrayList<Uri> selected = new ArrayList<>();  

    private final Handler handler =  
            new Handler(Looper.getMainLooper());  

    private LinearLayout root, listBox;  
    private TextView status, count;  

    private Uri zipToExtract;  
    private String pendingZipName = "MyArchive.zip";  

    private int blue = Color.rgb(20, 91, 190);  
    private int green = Color.rgb(25, 160, 91);  
    private int red = Color.rgb(220, 65, 65);  
    private int yellow = Color.rgb(242, 176, 35);  

    // متغيرات إعلانات AdMob
    private AdView adView;
    private InterstitialAd mInterstitialAd;

    @Override  
    public void onCreate(Bundle b) {  
        super.onCreate(b);  
        
        // 1. تهيئة مكتبة إعلانات AdMob فور تشغيل التطبيق
        MobileAds.initialize(this, initializationStatus -> {});

        buildHome();
        
        // 2. تحميل الإعلان البيني ليكون جاهزاً للعرض عند الحاجة
        loadInterstitialAd();
    }  

    private int dp(float v) {  
        return (int) (v * getResources()  
                .getDisplayMetrics().density + 0.5f);  
    }  

    private GradientDrawable bg(int color, int radius) {  
        GradientDrawable d = new GradientDrawable();  
        d.setColor(color);  
        d.setCornerRadius(dp(radius));  
        return d;  
    }  

    private TextView text(String s, int size,  
                          int color, boolean bold) {  

        TextView t = new TextView(this);  
        t.setText(s);  
        t.setTextSize(size);  
        t.setTextColor(color);  
        t.setGravity(Gravity.CENTER);  

        if (bold) {  
            t.setTypeface(null, Typeface.BOLD);  
        }  

        t.setPadding(dp(8), dp(8), dp(8), dp(8));  
        return t;  
    }  

    private Button makeButton(String label, int color,  
                              Runnable action) {  

        Button b = new Button(this);  
        b.setText(label);  
        b.setTextColor(Color.WHITE);  
        b.setTextSize(16);  
        b.setAllCaps(false);  
        b.setTypeface(null, Typeface.BOLD);  
        b.setBackground(bg(color, 18));  
        b.setPadding(dp(8), dp(10), dp(8), dp(10));  
        b.setOnClickListener(v -> action.run());  

        return b;  
    }  

    private LinearLayout.LayoutParams lp(int w, int h) {  
        return new LinearLayout.LayoutParams(  
                w < 0 ? w : dp(w),  
                h < 0 ? h : dp(h)  
        );  
    }  

    private void buildHome() {  

        root = new LinearLayout(this);  
        root.setOrientation(LinearLayout.VERTICAL);  
        root.setPadding(dp(18), dp(16), dp(18), dp(12));  
        root.setBackgroundColor(Color.rgb(244, 247, 252));  

        ScrollView scroll = new ScrollView(this);  

        LinearLayout content = new LinearLayout(this);  
        content.setOrientation(LinearLayout.VERTICAL);  

        scroll.addView(content);  

        root.addView(scroll,  
                new LinearLayout.LayoutParams(-1, 0, 1));  

        TextView header = text(  
                "📁 ZipMaster Pro\nإدارة الملفات وضغطها بسهولة",  
                24, Color.WHITE, true  
        );  

        header.setBackground(bg(blue, 24));  
        header.setPadding(dp(12), dp(24), dp(12), dp(24));  

        content.addView(header, lp(-1, -2));  

        TextView intro = text(  
                "أداة مستقلة لضغط وفك ملفات ZIP دون إنترنت",  
                14, Color.DKGRAY, false  
        );  

        content.addView(intro, lp(-1, -2));  

        LinearLayout row1 = new LinearLayout(this);  
        row1.setOrientation(LinearLayout.HORIZONTAL);  
        row1.setPadding(0, dp(8), 0, dp(4));  

        Button add = makeButton(  
                "＋ إضافة ملف", blue,  
                () -> pick(PICK_FILES, true)  
        );  

        Button edit = makeButton(  
                "✎ تحرير ملف", green,  
                () -> pick(PICK_EDIT, false)  
        );  

        row1.addView(add,  
                new LinearLayout.LayoutParams(0, dp(86), 1));  

        LinearLayout.LayoutParams e =  
                new LinearLayout.LayoutParams(0, dp(86), 1);  

        e.setMargins(dp(8), 0, 0, 0);  
        row1.addView(edit, e);  
        content.addView(row1);  

        LinearLayout row2 = new LinearLayout(this);  
        row2.setOrientation(LinearLayout.HORIZONTAL);  

        Button compress = makeButton(  
                "🗜 ضغط ملف", red,  
                () -> startCompress()  
        );  

        Button extract = makeButton(  
                "📂 فك الضغط", yellow,  
                () -> {
                    // عرض الإعلان البيني عند الضغط على فك الضغط كمثال لزيادة الأرباح
                    showInterstitialAd();
                    pick(PICK_ZIP, false);
                }  
        );  

        row2.addView(compress,  
                new LinearLayout.LayoutParams(0, dp(86), 1));  

        LinearLayout.LayoutParams x =  
                new LinearLayout.LayoutParams(0, dp(86), 1);  

        x.setMargins(dp(8), 0, 0, 0);  
        row2.addView(extract, x);  
        content.addView(row2);  

        TextView section = text(  
                "الملفات المختارة", 18, blue, true  
        );  

        section.setGravity(Gravity.RIGHT);  
        content.addView(section, lp(-1, -2));  

        count = text(  
                "لم تتم إضافة ملفات بعد", 14, Color.GRAY, false  
        );  

        count.setGravity(Gravity.RIGHT);  
        content.addView(count, lp(-1, -2));  

        listBox = new LinearLayout(this);  
        listBox.setOrientation(LinearLayout.VERTICAL);  
        content.addView(listBox, lp(-1, -2));  

        status = text(  
                "جاهز للعمل — يدعم الإعلانات الموثقة",  
                13, green, true  
        );  

        status.setBackground(bg(Color.WHITE, 14));  
        root.addView(status, lp(-1, -2));  

        Button settings = makeButton(  
                "⚙ الإعدادات", blue,  
                () -> showSettings()  
        );  

        LinearLayout.LayoutParams sp = lp(-1, 54);  
        sp.topMargin = dp(8);  
        root.addView(settings, sp);  

        // 3. بناء وإضافة إعلان البانر برمجياً أسفل شاشة التطبيق مباشرة
        adView = new AdView(this);
        adView.setAdSize(AdSize.BANNER);
        // تم دمج معرف البانر الخاص بك من الصورة هنا
        adView.setAdUnitId("ca-app-pub-248566939461144/8832318225"); 
        
        LinearLayout.LayoutParams adParams = new LinearLayout.LayoutParams(-1, -2);
        adParams.topMargin = dp(8);
        root.addView(adView, adParams);

        // تحميل الإعلان لبدء العرض
        AdRequest adRequest = new AdRequest.Builder().build();
        adView.loadAd(adRequest);

        setContentView(root);  
        refreshList();  
    }  

    // دالة تحميل الإعلان البيني (Interstitial) في الخلفية
    private void loadInterstitialAd() {
        AdRequest adRequest = new AdRequest.Builder().build();
        // تم دمج معرف الإعلان البيني الخاص بك من الصورة هنا
        InterstitialAd.load(this, "ca-app-pub-248566939461144/6849152712", adRequest,
            new InterstitialAdLoadCallback() {
                @Override
                public void onAdLoaded(InterstitialAd interstitialAd) {
                    mInterstitialAd = interstitialAd;
                }
            });
    }

    // دالة عرض الإعلان البيني عند قيام المستخدم بخطوة هامة (مثل فك الضغط)
    private void showInterstitialAd() {
        if (mInterstitialAd != null) {
            mInterstitialAd.show(this);
            loadInterstitialAd(); // إعادة التحميل ليكون جاهزاً للمرة القادمة
        }
    }

    // الدوال المتبقية في تطبيقك (قم بالإبقاء عليها دون تعديل)
    private void pick(int code, boolean multiple) {}
    private void startCompress() {}
    private void refreshList() {}
    private void showSettings() {}
}

                String rootId = DocumentsContract.getTreeDocumentId(tree);
                Uri rootDocument = DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
                
                status.setText("تم اختيار المجلد بنجاح، جاري فك الضغط...");
                status.setTextColor(green);
            } catch (Exception e) {
                status.setText("خطأ أثناء الوصول للمجلد: " + e.getMessage());
                status.setTextColor(red);
            }
        }
    }

    private void addUri(Uri uri) {
        if (uri != null && !selected.contains(uri)) {
            selected.add(uri);
        }
    }

    private void editUri(Uri uri) {
        status.setText("جاري تحرير الملف...");
    }

    private void startCompress() {
        status.setText("جاري ضغط الملفات...");
    }

    private void compressTo(Uri outputUri) {
        status.setText("تم حفظ ملف الـ ZIP بنجاح");
    }

    private void refreshList() {
        if (selected.isEmpty()) {
            count.setText("لم تتم إضافة ملفات بعد");
        } else {
            count.setText("عدد الملفات المختارة: " + selected.size());
        }
    }

    private void showSettings() {
        status.setText("شاشة الإعدادات");
    }
}
