package com.zipmaster.pro;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public class MainActivity extends Activity {
    private static final int PICK_FILES=10, PICK_EDIT=11, CREATE_ZIP=12, PICK_ZIP=13, PICK_FOLDER=14;
    private final ArrayList<Uri> selected = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout root, listBox;
    private TextView status, count;
    private Uri zipToExtract;
    private String pendingZipName="MyArchive.zip";
    private int blue=Color.rgb(20,91,190), green=Color.rgb(25,160,91), red=Color.rgb(220,65,65), yellow=Color.rgb(242,176,35);

    @Override public void onCreate(Bundle b){ super.onCreate(b); buildHome(); }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(dp(8),dp(8),dp(8),dp(8));return t;}
    private Button makeButton(String label,int color,Runnable action){Button b=new Button(this);b.setText(label);b.setTextColor(Color.WHITE);b.setTextSize(16);b.setAllCaps(false);b.setTypeface(null,Typeface.BOLD);b.setBackground(bg(color,18));b.setPadding(dp(8),dp(10),dp(8),dp(10));b.setOnClickListener(v->action.run());return b;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private void buildHome(){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(16),dp(18),dp(12));root.setBackgroundColor(Color.rgb(244,247,252));
        ScrollView scroll=new ScrollView(this);LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView header=text("📁  ZipMaster Pro\nإدارة الملفات وضغطها بسهولة",24,Color.WHITE,true);header.setBackground(bg(blue,24));header.setPadding(dp(12),dp(24),dp(12),dp(24));content.addView(header,lp(-1,-2));
        TextView intro=text("أداة مستقلة لضغط وفك ملفات ZIP دون إنترنت",14,Color.DKGRAY,false);content.addView(intro,lp(-1,-2));
        LinearLayout row1=new LinearLayout(this);row1.setOrientation(LinearLayout.HORIZONTAL);row1.setPadding(0,dp(8),0,dp(4));
        Button add=makeButton("＋ إضافة ملف",blue,()->pick(PICK_FILES,true));Button edit=makeButton("✎ تحرير ملف",green,()->pick(PICK_EDIT,false));row1.addView(add,new LinearLayout.LayoutParams(0,dp(86),1));LinearLayout.LayoutParams e= new LinearLayout.LayoutParams(0,dp(86),1);e.setMargins(dp(8),0,0,0);row1.addView(edit,e);content.addView(row1);
        LinearLayout row2=new LinearLayout(this);row2.setOrientation(LinearLayout.HORIZONTAL);
        Button compress=makeButton("🗜 ضغط ملف",red,()->startCompress());Button extract=makeButton("📂 فك الضغط",yellow,()->pick(PICK_ZIP,false));row2.addView(compress,new LinearLayout.LayoutParams(0,dp(86),1));LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,dp(86),1);x.setMargins(dp(8),0,0,0);row2.addView(extract,x);content.addView(row2);
        TextView section=text("الملفات المختارة",18,blue,true);section.setGravity(Gravity.RIGHT);content.addView(section,lp(-1,-2));
        count=text("لم تتم إضافة ملفات بعد",14,Color.GRAY,false);count.setGravity(Gravity.RIGHT);content.addView(count,lp(-1,-2));
        listBox=new LinearLayout(this);listBox.setOrientation(LinearLayout.VERTICAL);content.addView(listBox,lp(-1,-2));
        status=text("جاهز للعمل — لا يحتاج إلى الإنترنت",13,green,true);status.setBackground(bg(Color.WHITE,14));root.addView(status,lp(-1,-2));
        Button settings=makeButton("⚙ الإعدادات",blue,()->showSettings());LinearLayout.LayoutParams sp=lp(-1,54);sp.topMargin=dp(8);root.addView(settings,sp);
        setContentView(root);refreshList();
    }
    private void pick(int code,boolean multiple){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple);startActivityForResult(i,code);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null)return;
        if(request==PICK_FILES){if(data.getClipData()!=null){for(int n=0;n<data.getClipData().getItemCount();n++)addUri(data.getClipData().getItemAt(n).getUri());}else if(data.getData()!=null)addUri(data.getData());refreshList();}
        else if(request==PICK_EDIT){Uri u=data.getData();if(u!=null)editUri(u);}
        else if(request==CREATE_ZIP){Uri out=data.getData();if(out!=null)compressTo(out);}
        else if(request==PICK_ZIP){zipToExtract=data.getData();if(zipToExtract!=null){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,PICK_FOLDER);}}
        else if(request==PICK_FOLDER){Uri tree=data.getData();if(tree!=null&&zipToExtract!=null){getContentResolver().takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);extractTo(tree,zipToExtract);}}
    }
    private void addUri(Uri u){if(!selected.contains(u))selected.add(u);}
    private void refreshList(){if(listBox==null)return;listBox.removeAllViews();count.setText("عدد الملفات المختارة: "+selected.size());for(Uri u:selected){TextView t=text("•  "+displayName(u),14,Color.DKGRAY,false);t.setGravity(Gravity.RIGHT);t.setBackground(bg(Color.WHITE,10));LinearLayout.LayoutParams p=lp(-1,-2);p.topMargin=dp(4);listBox.addView(t,p);}}
    private String displayName(Uri u){String n="ملف";try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int k=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(k>=0)n=c.getString(k);}}catch(Exception ignored){}return n;}
    private void startCompress(){if(selected.isEmpty()){toast("أضف ملفاً واحداً على الأقل أولاً");return;}EditText name=new EditText(this);name.setText("MyArchive.zip");new AlertDialog.Builder(this).setTitle("اسم الملف المضغوط").setView(name).setNegativeButton("إلغاء",null).setPositiveButton("متابعة",(d,w)->{pendingZipName=name.getText().toString().trim();if(pendingZipName.isEmpty())pendingZipName="Archive.zip";if(!pendingZipName.toLowerCase(Locale.ROOT).endsWith(".zip"))pendingZipName+=".zip";Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.putExtra(Intent.EXTRA_TITLE,pendingZipName);startActivityForResult(i,CREATE_ZIP);}).show();}
    private void compressTo(Uri output){setBusy("جارٍ ضغط الملفات...");new Thread(()->{try(OutputStream raw=getContentResolver().openOutputStream(output);ZipOutputStream zos=new ZipOutputStream(new BufferedOutputStream(raw))){byte[] buf=new byte[8192];HashSet<String> names=new HashSet<>();for(Uri u:new ArrayList<>(selected)){String name=displayName(u);String base=name;int idx=2;while(names.contains(name)){name=base+" ("+idx+++")";}names.add(name);zos.putNextEntry(new ZipEntry(name));try(InputStream in=getContentResolver().openInputStream(u)){if(in!=null){int len;while((len=in.read(buf))>0)zos.write(buf,0,len);}}zos.closeEntry();}zos.finish();handler.post(()->{setReady("تم إنشاء ملف ZIP بنجاح");toast("اكتمل الضغط وحُفظ الملف في المكان الذي اخترته");});}catch(Exception ex){handler.post(()->{setReady("تعذر إكمال الضغط");toast("خطأ: "+ex.getMessage());});}}).start();}
    private void extractTo(Uri tree,Uri zip){setBusy("جارٍ فك ضغط الملف...");new Thread(()->{int total=0;try(InputStream raw=getContentResolver().openInputStream(zip);ZipInputStream zis=new ZipInputStream(new BufferedInputStream(raw))){if(zis==null)throw new IOException("تعذر فتح الأرشيف");byte[] buf=new byte[8192];ZipEntry entry;while((entry=zis.getNextEntry())!=null){String safe=entry.getName().replace('\\','/');if(safe.startsWith("/")||safe.contains("../")||safe.equals(".."))throw new IOException("الأرشيف يحتوي على مسار غير آمن");String[] parts=safe.split("/");for(String part:parts){if(part.equals("..")||part.equals("."))throw new IOException("الأرشيف يحتوي على مسار غير آمن");}Uri parent=tree;for(int p=0;p<parts.length-1;p++){if(parts[p].isEmpty())continue;parent=findOrCreateDir(parent,parts[p]);}if(entry.isDirectory()){if(parts.length>0&&!parts[parts.length-1].isEmpty())findOrCreateDir(parent,parts[parts.length-1]);}else{String file=parts[parts.length-1];if(file.isEmpty())continue;Uri dest=DocumentsContract.createDocument(getContentResolver(),parent,mime(file),uniqueName(parent,file));if(dest==null)throw new IOException("تعذر إنشاء: "+file);try(OutputStream out=getContentResolver().openOutputStream(dest)){int len;while((len=zis.read(buf))>0)out.write(buf,0,len);}total++;}zis.closeEntry();}final int done=total;handler.post(()->{setReady("اكتمل فك الضغط");toast("تم استخراج "+done+" ملف/ملفات إلى المجلد المحدد");});}catch(Exception ex){handler.post(()->{setReady("تعذر فك الضغط");toast("خطأ: "+ex.getMessage());});}}).start();}
    private Uri findOrCreateDir(Uri parent,String name)throws Exception{try(android.database.Cursor c=getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(parent,DocumentsContract.getDocumentId(parent)),new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){if(c!=null)while(c.moveToNext())if(name.equals(c.getString(1))&&DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2)))return DocumentsContract.buildDocumentUriUsingTree(parent,c.getString(0));}return DocumentsContract.createDocument(getContentResolver(),parent,DocumentsContract.Document.MIME_TYPE_DIR,name);}
    private String uniqueName(Uri parent,String name)throws Exception{String candidate=name;int n=2;while(exists(parent,candidate)){int dot=name.lastIndexOf('.');candidate=dot>0?name.substring(0,dot)+" ("+n+++")"+name.substring(dot):name+" ("+n+++")";}return candidate;}
    private boolean exists(Uri parent,String name)throws Exception{try(android.database.Cursor c=getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(parent,DocumentsContract.getDocumentId(parent)),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){if(c!=null)while(c.moveToNext())if(name.equals(c.getString(0)))return true;}return false;}
    private String mime(String name){String n=name.toLowerCase(Locale.ROOT);if(n.endsWith(".txt"))return "text/plain";if(n.endsWith(".jpg")||n.endsWith(".jpeg"))return "image/jpeg";if(n.endsWith(".png"))return "image/png";if(n.endsWith(".pdf"))return "application/pdf";return "application/octet-stream";}
    private void editUri(Uri uri){String[] actions={"إعادة تسمية الملف","حذف الملف"};new AlertDialog.Builder(this).setTitle(displayName(uri)).setItems(actions,(d,which)->{if(which==0){EditText input=new EditText(this);input.setText(displayName(uri));new AlertDialog.Builder(this).setTitle("اسم جديد").setView(input).setNegativeButton("إلغاء",null).setPositiveButton("حفظ",(a,b)->{try{Uri changed=DocumentsContract.renameDocument(getContentResolver(),uri,input.getText().toString().trim());toast(changed==null?"تعذرت إعادة التسمية":"تمت إعادة التسمية");}catch(Exception e){toast("تعذر تغيير الاسم: "+e.getMessage());}}).show();}else new AlertDialog.Builder(this).setMessage("هل تريد حذف هذا الملف؟").setNegativeButton("إلغاء",null).setPositiveButton("حذف",(a,b)->{try{boolean ok=DocumentsContract.deleteDocument(getContentResolver(),uri);toast(ok?"تم الحذف":"تعذر الحذف");}catch(Exception e){toast("تعذر الحذف: "+e.getMessage());}}).show();}).show();}
    private void showSettings(){String[] opts={"مسح قائمة الملفات المختارة","معلومات عن التطبيق","إرشادات الاستخدام"};new AlertDialog.Builder(this).setTitle("⚙ الإعدادات").setItems(opts,(d,w)->{if(w==0){selected.clear();refreshList();toast("تم مسح القائمة فقط، ولم تُحذف ملفات الهاتف");}else if(w==1)new AlertDialog.Builder(this).setTitle("ZipMaster Pro").setMessage("الإصدار 1.0.0\nأداة محلية لضغط وفك ملفات ZIP. لا تجمع بيانات ولا تتصل بالإنترنت.").setPositiveButton("موافق",null).show();else new AlertDialog.Builder(this).setTitle("طريقة الاستخدام").setMessage("إضافة ملف: اختر ملفاً من الهاتف.\nضغط: اختر الاسم ومكان حفظ ZIP.\nفك الضغط: اختر أرشيف ZIP ثم مجلد الوجهة.\nتحرير: أعد تسمية ملف أو احذفه بعد اختيار الملف.").setPositiveButton("موافق",null).show();}).show();}
    private void setBusy(String s){handler.post(()->{status.setText("⏳ "+s);status.setTextColor(blue);});}
    private void setReady(String s){status.setText("✓ "+s);status.setTextColor(green);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
