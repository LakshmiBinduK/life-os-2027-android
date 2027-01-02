package com.lifeos.tracker;

import android.app.Activity;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Read-only native reader. Active planner timers continue from their saved timestamps. */
public final class VaultReaderActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final int accent=0xff7629c7,ink=0xff321159;
    private LinearLayout root,toolbar;
    private FrameLayout content;
    private TextView status;
    private Button prev,next;
    private ZoomImage zoom;
    private WebView text;
    private File source;
    private String id="",kind="";
    private int page=0,count=0;
    private boolean busy=false;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private Button button(String name,Runnable onClick){Button b=new Button(this);b.setText(name);b.setTextColor(accent);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(10),0,dp(10),0);b.setOnClickListener(v->onClick.run());return b;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);id=getIntent().getStringExtra("vaultId");getWindow().setStatusBarColor(0xff351071);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xfff6f0fa);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(4),0,dp(10),0);
        Button back=button("‹ Back",this::finish);header.addView(back);
        TextView title=new TextView(this);title.setTextColor(ink);title.setTextSize(16);title.setMaxLines(2);title.setTypeface(null,Typeface.BOLD);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
        toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER);toolbar.setOrientation(LinearLayout.HORIZONTAL);root.addView(toolbar);
        status=new TextView(this);status.setGravity(Gravity.CENTER);status.setTextColor(ink);status.setPadding(dp(8),dp(6),dp(8),dp(6));root.addView(status);
        content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        status.setText("Opening document…");
        try{JSONObject item=VaultStore.entry(this,id);if(item==null)throw new IOException("File not found.");kind=item.optString("kind");title.setText(item.optString("name"));source=VaultStore.file(this,id);}
        catch(Exception e){error(e);return;}
        if(kind.equals("pdf")){
            zoom=new ZoomImage();content.addView(zoom,new FrameLayout.LayoutParams(-1,-1));
            prev=button("‹ Page",()->showPage(page-1));next=button("Page ›",()->showPage(page+1));
            toolbar.addView(prev);toolbar.addView(button("−",()->zoom.scaleBy(.8f)));toolbar.addView(button("+",()->zoom.scaleBy(1.25f)));toolbar.addView(next);
            showPage(getPreferences(MODE_PRIVATE).getInt("page_"+id,0));
        }else if(kind.equals("image")){
            zoom=new ZoomImage();content.addView(zoom,new FrameLayout.LayoutParams(-1,-1));toolbar.addView(button("−",()->zoom.scaleBy(.8f)));toolbar.addView(button("+",()->zoom.scaleBy(1.25f)));toolbar.addView(button("Fit",()->zoom.fit()));
            worker.execute(()->{try{
                BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(source.getPath(),o);
                if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Image cannot be decoded.");
                int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>3600)sample*=2;
                o.inJustDecodeBounds=false;o.inSampleSize=sample;Bitmap bitmap=BitmapFactory.decodeFile(source.getPath(),o);if(bitmap==null)throw new IOException("Image cannot be decoded.");
                runOnUiThread(()->{if(isFinishing()||isDestroyed()){bitmap.recycle();return;}zoom.setBitmap(bitmap);status.setText("Pinch or drag to zoom and pan");});
            }catch(Exception e){error(e);}});
        }else if(kind.equals("markdown")||kind.equals("docx")){
            text=new WebView(this);WebSettings s=text.getSettings();s.setJavaScriptEnabled(false);s.setBlockNetworkLoads(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);s.setDefaultTextEncodingName("UTF-8");
            text.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}});
            content.addView(text,new FrameLayout.LayoutParams(-1,-1));toolbar.addView(button("−",()->text.zoomOut()));toolbar.addView(button("+",()->text.zoomIn()));toolbar.addView(button("Find",()->{
                EditText box=new EditText(this);box.setSingleLine(true);box.setHint("Search document");
                new android.app.AlertDialog.Builder(this).setTitle("Find in document").setView(box).setPositiveButton("Find",(d,w)->text.findAllAsync(box.getText().toString())).setNegativeButton("Cancel",null).show();
            }));toolbar.addView(button("Next match",()->text.findNext(true)));
            worker.execute(()->{try{
                String html=kind.equals("docx")?StudyDocument.docx(source):StudyDocument.markdown(StudyDocument.readText(source));
                runOnUiThread(()->{if(isFinishing()||isDestroyed()||text==null)return;text.loadDataWithBaseURL(null,html,"text/html","UTF-8",null);status.setText(kind.equals("docx")?"Word • reading view":"Markdown • reading view");});
            }catch(Exception e){error(e);}});
        }else error(new IOException("Unsupported document type."));
    }
    private void showPage(int requested){
        if(busy||requested<0||(count>0&&requested>=count))return;busy=true;prev.setEnabled(false);next.setEnabled(false);status.setText("Rendering page…");
        worker.execute(()->{
            try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(source,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer renderer=new PdfRenderer(fd)){
                int total=renderer.getPageCount();if(total<=0)throw new IOException("PDF has no pages.");
                int selected=Math.min(Math.max(0,requested),total-1);
                Bitmap bitmap;
                try(PdfRenderer.Page p=renderer.openPage(selected)){
                    float factor=Math.min(3f,2400f/Math.max(p.getWidth(),p.getHeight()));
                    bitmap=Bitmap.createBitmap(Math.max(1,Math.round(p.getWidth()*factor)),Math.max(1,Math.round(p.getHeight()*factor)),Bitmap.Config.ARGB_8888);
                    bitmap.eraseColor(Color.WHITE);p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                }
                runOnUiThread(()->{if(isFinishing()||isDestroyed()){bitmap.recycle();return;}page=selected;count=total;zoom.setBitmap(bitmap);busy=false;prev.setEnabled(page>0);next.setEnabled(page<count-1);status.setText("Page "+(page+1)+" of "+count+" · Pinch to zoom");getPreferences(MODE_PRIVATE).edit().putInt("page_"+id,page).apply();});
            }catch(Exception e){error(e);}
        });
    }
    private void error(Exception e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;busy=false;String detail=e.getMessage();status.setText("Unable to open document. "+(detail==null?"The file may be damaged, protected or unsupported.":detail));});}
    @Override protected void onDestroy(){
        worker.shutdownNow();if(zoom!=null)zoom.clear();if(text!=null){content.removeView(text);text.destroy();text=null;}super.onDestroy();
    }
    private final class ZoomImage extends View {
        private Bitmap bitmap;
        private float scale=1,fit=1,x=0,y=0,lastX,lastY;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final ScaleGestureDetector detector;
        ZoomImage(){super(VaultReaderActivity.this);setBackgroundColor(0xffefe9f4);setContentDescription("Document image. Pinch to zoom.");detector=new ScaleGestureDetector(VaultReaderActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){zoomAt(d.getScaleFactor(),d.getFocusX(),d.getFocusY());return true;}});}
        void setBitmap(Bitmap next){clear();bitmap=next;fit();}
        void clear(){if(bitmap!=null){bitmap.recycle();bitmap=null;}invalidate();}
        void fit(){if(bitmap==null||getWidth()==0||getHeight()==0)return;fit=Math.min((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());scale=fit;x=(getWidth()-bitmap.getWidth()*scale)/2;y=(getHeight()-bitmap.getHeight()*scale)/2;invalidate();}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){fit();}
        private void limit(){if(bitmap==null)return;float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;x=w<=getWidth()?(getWidth()-w)/2:Math.max(getWidth()-w,Math.min(0,x));y=h<=getHeight()?(getHeight()-h)/2:Math.max(getHeight()-h,Math.min(0,y));}
        void scaleBy(float f){zoomAt(f,getWidth()/2f,getHeight()/2f);}
        void zoomAt(float factor,float fx,float fy){if(bitmap==null)return;float old=scale;scale=Math.max(fit,Math.min(fit*8,scale*factor));float ratio=scale/old;x=fx-(fx-x)*ratio;y=fy-(fy-y)*ratio;limit();invalidate();}
        @Override protected void onDraw(Canvas c){super.onDraw(c);if(bitmap!=null){c.save();c.translate(x,y);c.scale(scale,scale);c.drawBitmap(bitmap,0,0,paint);c.restore();}}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            detector.onTouchEvent(e);int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_UP){lastX=e.getX();lastY=e.getY();}
            if(action==MotionEvent.ACTION_MOVE&&!detector.isInProgress()&&e.getPointerCount()==1){x+=e.getX()-lastX;y+=e.getY()-lastY;limit();invalidate();}
            lastX=e.getX();lastY=e.getY();return true;
        }
    }
}
