package com.lifeos.tracker;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
    private WebView web; private ValueCallback<Uri[]> chooser; private String exportData; private String vaultImportParent="",vaultExportId;
    private static final String ORIGIN="https://lifeos.local/";
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(0xff101b32); getWindow().setNavigationBarColor(0xff101b32);
        web=new WebView(this); setContentView(web);
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(true);s.setBlockNetworkLoads(true);
        web.addJavascriptInterface(new Bridge(),"Android");
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                Uri uri=req.getUrl(); String path=uri.getPath();
                if(!"https".equals(uri.getScheme())||!"lifeos.local".equals(uri.getHost())||path==null)return blocked();
                if(path.equals("/"))path="/index.html";
                if(!path.matches("/(index\\.html|app\\.js|data\\.js|vault\\.js|style\\.css)"))return blocked();
                String mime=path.endsWith(".js")?"application/javascript":path.endsWith(".css")?"text/css":"text/html";
                try{return new WebResourceResponse(mime,"UTF-8",getAssets().open(path.substring(1)));}catch(IOException e){return blocked();}
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
                if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
                try{startActivityForResult(i,31);return true;}catch(Exception e){chooser=null;cb.onReceiveValue(null);return true;}
            }
        });
        web.loadUrl(ORIGIN+"index.html");
    }
    private WebResourceResponse blocked(){return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",java.util.Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
    @Override public void onResume(){super.onResume();if(web!=null)web.evaluateJavascript("if(typeof nativeRefresh==='function')nativeRefresh()",null);ReminderReceiver.schedule(this);}
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data); Uri u=result==RESULT_OK&&data!=null?data.getData():null;
        if(req==31&&chooser!=null){chooser.onReceiveValue(u==null?null:new Uri[]{u});chooser=null;}
        if(req==32&&u!=null&&exportData!=null){try(OutputStream o=getContentResolver().openOutputStream(u,"wt")){if(o==null)throw new IOException();o.write(exportData.getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"Export saved",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Export failed",Toast.LENGTH_LONG).show();}}
        if(req==32)exportData=null;
        if(req==41&&u!=null){ final String folder=vaultImportParent; final Uri picked=u;
            new Thread(()->{try{VaultStore.importFile(this,picked,folder);vaultNotify("Study material imported");}
            catch(Exception e){vaultNotify(e.getMessage()==null?"Import failed":e.getMessage());}}).start();
        }
        if(req==42){final String id=vaultExportId;vaultExportId=null;if(u!=null&&id!=null){
            new Thread(()->{try(InputStream in=new FileInputStream(VaultStore.file(this,id));OutputStream out=getContentResolver().openOutputStream(u,"wt")){
                if(out==null)throw new IOException("Export failed");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);vaultNotify("File exported");
            }catch(Exception e){vaultNotify("Export failed");}}).start();
        }}
    }
    private void vaultNotify(String message){runOnUiThread(()->web.evaluateJavascript("vaultRefresh("+org.json.JSONObject.quote(message)+")",null));}
    interface VaultAction{void run() throws Exception;}
    private String vaultResult(VaultAction action){try{action.run();return "";}catch(Exception e){return e.getMessage()==null?"Vault operation failed":e.getMessage();}}
    final class Bridge {
        @JavascriptInterface public String vaultList(){try{return VaultStore.list(MainActivity.this);}catch(Exception e){return "[]";}}
        @JavascriptInterface public String createVaultFolder(String folder,String name){return vaultResult(()->VaultStore.createFolder(MainActivity.this,folder,name));}
        @JavascriptInterface public String renameVaultEntry(String id,String name){return vaultResult(()->VaultStore.rename(MainActivity.this,id,name));}
        @JavascriptInterface public String deleteVaultEntry(String id){return vaultResult(()->VaultStore.delete(MainActivity.this,id));}
        @JavascriptInterface public void pickVaultFile(String folder){runOnUiThread(()->{
            vaultImportParent=folder;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
            try{startActivityForResult(i,41);}catch(Exception e){vaultNotify("File picker unavailable");}
        });}
        @JavascriptInterface public void openVaultFile(String id){runOnUiThread(()->{
            try{VaultStore.file(MainActivity.this,id);startActivity(new Intent(MainActivity.this,VaultReaderActivity.class).putExtra("vaultId",id));}
            catch(Exception e){vaultNotify("Could not open this file.");}
        });}
        @JavascriptInterface public void exportVaultFile(String id){runOnUiThread(()->{
            try{org.json.JSONObject entry=VaultStore.entry(MainActivity.this,id);VaultStore.file(MainActivity.this,id);vaultExportId=id;
                Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(VaultStore.mime(entry));i.putExtra(Intent.EXTRA_TITLE,entry.optString("name"));startActivityForResult(i,42);}
            catch(Exception e){vaultExportId=null;vaultNotify("Could not export this file.");}
        });}
        @JavascriptInterface public String readState(){return Store.read(MainActivity.this);}
        @JavascriptInterface public boolean writeState(String data){boolean ok=Store.write(MainActivity.this,data);if(ok)runOnUiThread(()->{AgendaWidget.refresh(MainActivity.this);ReminderReceiver.schedule(MainActivity.this);});return ok;}
        @JavascriptInterface public void exportFile(String name,String data,String mime){runOnUiThread(()->{exportData=data;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mime);i.putExtra(Intent.EXTRA_TITLE,name);try{startActivityForResult(i,32);}catch(Exception e){exportData=null;}});}
        @JavascriptInterface public void requestNotifications(){runOnUiThread(()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},33);else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));});}
        @JavascriptInterface public void testAlarm(){runOnUiThread(()->{
            if(!ReminderReceiver.notifications(MainActivity.this)){Toast.makeText(MainActivity.this,"Enable notifications first, then test again.",Toast.LENGTH_LONG).show();requestNotifications();return;}
            if(!ReminderReceiver.exact(MainActivity.this)){Toast.makeText(MainActivity.this,"Allow precise alarms, then test again.",Toast.LENGTH_LONG).show();alarmSettings();return;}
            NotificationChannel ch=getSystemService(NotificationManager.class).getNotificationChannel(AlarmService.CHANNEL);
            if(ch!=null&&ch.getImportance()==NotificationManager.IMPORTANCE_NONE){Toast.makeText(MainActivity.this,"Enable the Ringing alarms notification channel first.",Toast.LENGTH_LONG).show();requestNotifications();return;}
            ReminderReceiver.startTest(MainActivity.this);Toast.makeText(MainActivity.this,"Test alarm set for one minute from now.",Toast.LENGTH_LONG).show();
        });}
        @JavascriptInterface public void cancelTestAlarm(){runOnUiThread(()->{ReminderReceiver.cancelTest(MainActivity.this);Toast.makeText(MainActivity.this,"Pending test alarm cancelled.",Toast.LENGTH_SHORT).show();});}
        @JavascriptInterface public void alarmSettings(){runOnUiThread(()->{if(Build.VERSION.SDK_INT>=31){try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(MainActivity.this,"Alarm settings unavailable",Toast.LENGTH_LONG).show();}}else Toast.makeText(MainActivity.this,"Exact alarms supported",Toast.LENGTH_SHORT).show();});}
    }
}

