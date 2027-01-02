package com.lifeos.tracker;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.AtomicFile;
import android.graphics.BitmapFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import java.util.zip.ZipFile;

/** Vault documents are copied into app-private storage; names are never filesystem paths. */
final class VaultStore {
    static final long MAX_FILE = 100L*1024*1024;
    private static File dir(Context c) throws IOException {
        File d=new File(c.getFilesDir(),"knowledge-vault");
        if(!d.isDirectory()&&!d.mkdirs())throw new IOException("Cannot create vault storage");
        return d;
    }
    private static File bytes(Context c,String id) throws IOException {
        if(id==null||!id.matches("[0-9a-f-]{36}"))throw new IOException("Invalid file reference");
        return new File(dir(c),id+".bin");
    }
    private static AtomicFile index(Context c)throws IOException{return new AtomicFile(new File(dir(c),"index.json"));}
    private static JSONArray read(Context c)throws Exception {
        AtomicFile f=index(c); if(!f.getBaseFile().exists()&&!new File(f.getBaseFile().getPath()+".bak").exists())return new JSONArray();
        return new JSONArray(new String(f.readFully(),StandardCharsets.UTF_8));
    }
    private static void write(Context c,JSONArray a)throws Exception {
        AtomicFile f=index(c);FileOutputStream stream=null;
        try{stream=f.startWrite();stream.write(a.toString().getBytes(StandardCharsets.UTF_8));f.finishWrite(stream);}
        catch(Exception ex){if(stream!=null)f.failWrite(stream);throw ex;}
    }
    private static JSONObject get(JSONArray a,String id){
        for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x!=null&&x.optString("id").equals(id))return x;}return null;
    }
    private static void parent(JSONArray a,String id)throws IOException {
        if(id==null||id.isEmpty())return;JSONObject x=get(a,id);
        if(x==null||!x.optString("kind").equals("folder"))throw new IOException("Folder not found.");
    }
    private static String clean(String name)throws IOException {
        if(name==null)throw new IOException("Enter a name.");
        name=name.trim();if(name.isEmpty()||name.length()>180||name.contains("/")||name.contains("\\")||name.indexOf(0)>=0)throw new IOException("Enter a valid name without slashes (up to 180 characters).");
        return name;
    }
    private static String kind(String name){
        String n=name.toLowerCase(Locale.ROOT);
        if(n.endsWith(".pdf"))return "pdf";if(n.endsWith(".md")||n.endsWith(".markdown")||n.endsWith(".txt"))return "markdown";
        if(n.endsWith(".docx"))return "docx";
        if(n.matches(".*\\.(png|jpe?g|webp|gif|bmp|heic|heif)$"))return "image";
        return "";
    }
    static String mime(JSONObject x){
        switch(x.optString("kind")){case "pdf":return "application/pdf";case "docx":return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";case "markdown":return "text/markdown";case "image":return x.optString("mime","image/*");default:return "application/octet-stream";}
    }
    static synchronized String list(Context c)throws Exception{return read(c).toString();}
    static synchronized JSONObject entry(Context c,String id)throws Exception{return get(read(c),id);}
    static synchronized File file(Context c,String id)throws Exception{
        JSONObject x=entry(c,id);if(x==null||x.optString("kind").equals("folder"))throw new IOException("File not found.");
        File f=bytes(c,id);if(!f.isFile())throw new IOException("The saved file is missing.");return f;
    }
    static synchronized void createFolder(Context c,String p,String name)throws Exception {
        JSONArray a=read(c);parent(a,p);name=clean(name);
        a.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("parent",p).put("name",name).put("kind","folder"));write(c,a);
    }
    static synchronized void rename(Context c,String id,String name)throws Exception {
        JSONArray a=read(c);JSONObject x=get(a,id);if(x==null)throw new IOException("Item not found.");name=clean(name);
        // Preserve original format and export extension after renaming.
        if(!x.optString("kind").equals("folder")){
            String old=x.optString("name");int dot=old.lastIndexOf('.');
            String extension=dot>=0?old.substring(dot):"";
            if(!extension.isEmpty()&&!name.toLowerCase(Locale.ROOT).endsWith(extension.toLowerCase(Locale.ROOT)))name+=extension;
            name=clean(name);
        }
        x.put("name",name);write(c,a);
    }
    static synchronized void delete(Context c,String id)throws Exception {
        JSONArray a=read(c),next=new JSONArray();JSONObject x=get(a,id);if(x==null)throw new IOException("Item not found.");
        for(int i=0;i<a.length();i++){JSONObject v=a.getJSONObject(i);if(id.equals(v.optString("parent")))throw new IOException("Empty the folder before deleting it.");if(!id.equals(v.optString("id")))next.put(v);}
        write(c,next);if(!x.optString("kind").equals("folder"))bytes(c,id).delete();
    }
    static void importFile(Context c,Uri uri,String p)throws Exception {
        String label=null;try(Cursor cur=c.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(cur!=null&&cur.moveToFirst())label=cur.getString(0);}
        label=clean(label);String kind=kind(label);if(kind.isEmpty())throw new IOException("Choose a PDF, Markdown, DOCX or supported image file.");
        String id=UUID.randomUUID().toString();File target=bytes(c,id),temp=new File(target.getPath()+".tmp");long size=0;
        try{
            try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
                if(in==null)throw new IOException("Cannot open selected file.");
                byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){size+=n;if(size>MAX_FILE)throw new IOException("Files must be 100 MB or smaller.");out.write(b,0,n);}
            }
            if(size==0)throw new IOException("This file is empty.");
            if(kind.equals("docx"))try(ZipFile z=new ZipFile(temp)){if(z.getEntry("word/document.xml")==null)throw new IOException("Not a valid DOCX document.");}
            if(kind.equals("pdf"))try(InputStream in=new FileInputStream(temp)){byte[] b=new byte[5];if(in.read(b)!=5||!new String(b,StandardCharsets.US_ASCII).equals("%PDF-"))throw new IOException("Not a valid PDF file.");}
            if(kind.equals("markdown")&&size>8L*1024*1024)throw new IOException("Markdown files must be 8 MB or smaller.");
            String mime=c.getContentResolver().getType(uri);
            if(kind.equals("image")){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(temp.getPath(),o);if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Unsupported or damaged image.");mime=o.outMimeType;}
            synchronized(VaultStore.class){
                JSONArray a=read(c);parent(a,p);if(!temp.renameTo(target))throw new IOException("Could not save file.");
                try{a.put(new JSONObject().put("id",id).put("parent",p).put("name",label).put("kind",kind).put("mime",mime==null?"":mime).put("size",size));write(c,a);}
                catch(Exception e){target.delete();throw e;}
            }
        }finally{temp.delete();}
    }
}
