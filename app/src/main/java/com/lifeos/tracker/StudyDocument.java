package com.lifeos.tracker;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Offline, inert HTML projections: no external resource fetches and no executable document content. */
final class StudyDocument {
    static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    static String readText(File file)throws IOException{
        if(file.length()>8L*1024*1024)throw new IOException("Text file is too large.");
        return new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8);
    }
    static String wrap(String content){
        return "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; img-src data:; style-src 'unsafe-inline'\"><style>"+
            "body{font-family:system-ui,sans-serif;color:#261641;margin:0;padding:20px;line-height:1.62;background:#fff;overflow-wrap:anywhere}h1,h2,h3,h4{color:#6325a8;line-height:1.25;margin-top:1.35em}pre{white-space:pre-wrap;background:#f4effa;border:1px solid #e5d9f2;padding:12px;border-radius:9px;font-family:monospace;line-height:1.45}code{font-family:monospace;background:#f4effa;color:#302045}table{border-collapse:collapse;width:100%;font-size:14px}th,td{border:1px solid #ddd1eb;padding:7px;vertical-align:top}th{background:#efe4fd}img{max-width:100%;height:auto}blockquote{margin:1em 0;padding:5px 14px;border-left:4px solid #8e4ed1;background:#f7f0ff}hr{border:0;border-top:1px solid #e2d5ee}li{margin:4px 0}</style></head><body>"+content+"</body></html>";
    }
    private static String inline(String input){
        // Split around code spans so formatting never mutates or executes their contents.
        StringBuilder b=new StringBuilder();String[] chunks=input.split("`",-1);
        for(int i=0;i<chunks.length;i++){
            String text=esc(chunks[i]);
            if(i%2==1)b.append("<code>").append(text).append("</code>");
            else b.append(text.replaceAll("\\*\\*([^*]+)\\*\\*","<strong>$1</strong>").replaceAll("(?<!\\*)\\*([^*]+)\\*(?!\\*)","<em>$1</em>"));
        }return b.toString();
    }
    static String markdown(String input){
        String[] lines=input.replace("\r\n","\n").replace('\r','\n').split("\n",-1);
        StringBuilder out=new StringBuilder();boolean code=false;String list="";
        for(int i=0;i<lines.length;i++){
            String line=lines[i],trim=line.trim();
            if(trim.startsWith("```")||trim.startsWith("~~~")){
                if(!list.isEmpty()){out.append("</").append(list).append(">");list="";}
                out.append(code?"</code></pre>":"<pre><code>");code=!code;continue;
            }
            if(code){out.append(esc(line)).append("\n");continue;}
            Matcher li=Pattern.compile("^\\s*([-+*]|\\d+[.)])\\s+(.*)$").matcher(line);
            if(li.matches()){
                String kind=Character.isDigit(li.group(1).charAt(0))?"ol":"ul";
                if(!list.equals(kind)){if(!list.isEmpty())out.append("</").append(list).append(">");out.append("<").append(kind).append(">");list=kind;}
                out.append("<li>").append(inline(li.group(2))).append("</li>");continue;
            }
            if(!list.isEmpty()){out.append("</").append(list).append(">");list="";}
            if(trim.isEmpty())continue;
            if(trim.matches("([-*_])(?:\\s*\\1){2,}")){out.append("<hr>");continue;}
            Matcher h=Pattern.compile("^(#{1,6})\\s+(.*)$").matcher(trim);
            if(h.matches()){int level=h.group(1).length();out.append("<h").append(level).append(">").append(inline(h.group(2))).append("</h").append(level).append(">");continue;}
            if(trim.startsWith(">")){out.append("<blockquote>").append(inline(trim.substring(1).trim())).append("</blockquote>");continue;}
            if(trim.contains("|")&&i+1<lines.length&&lines[i+1].matches("^[| :\\-]+$")&&lines[i+1].contains("-")){
                out.append("<table>").append(mdRow(trim,"th"));i++;
                while(i+1<lines.length&&lines[i+1].contains("|")&&!lines[i+1].trim().isEmpty())out.append(mdRow(lines[++i],"td"));
                out.append("</table>");continue;
            }
            out.append("<p>").append(inline(line)).append("</p>");
        }
        if(code)out.append("</code></pre>");if(!list.isEmpty())out.append("</").append(list).append(">");
        return wrap(out.toString());
    }
    private static String mdRow(String line,String tag){
        String s=line.trim();if(s.startsWith("|"))s=s.substring(1);if(s.endsWith("|"))s=s.substring(0,s.length()-1);
        StringBuilder b=new StringBuilder("<tr>");for(String cell:s.split("\\|",-1))b.append("<").append(tag).append(">").append(inline(cell.trim())).append("</").append(tag).append(">");return b.append("</tr>").toString();
    }
    static byte[] entry(ZipFile z,String name,int limit)throws IOException{
        ZipEntry e=z.getEntry(name);if(e==null)return null;if(e.getSize()>limit)throw new IOException("Document contains an oversized entry.");
        try(InputStream in=z.getInputStream(e);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Document contains an oversized entry.");out.write(b,0,n);}return out.toByteArray();
        }
    }
    private static Document parse(byte[] data)throws Exception{
        if(data==null)throw new IOException("Document XML is missing.");
        // DOCX XML must not contain DTDs/entities. Reject even UTF-16 encodings before parsing.
        String scan=new String(data,StandardCharsets.UTF_8).replace(String.valueOf((char)0),"").toUpperCase(Locale.ROOT);
        if(scan.contains("<!DOCTYPE")||scan.contains("<!ENTITY"))throw new IOException("Unsafe XML is not supported.");
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setExpandEntityReferences(false);
        try{f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(Exception ignored){}
        try{f.setFeature("http://xml.org/sax/features/external-general-entities",false);}catch(Exception ignored){}
        try{f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);}catch(Exception ignored){}
        javax.xml.parsers.DocumentBuilder builder=f.newDocumentBuilder();builder.setEntityResolver((pub,sys)->new org.xml.sax.InputSource(new StringReader("")));
        return builder.parse(new ByteArrayInputStream(data));
    }
    private static String name(Node n){String l=n.getLocalName();return l==null?n.getNodeName():l;}
    private static String attr(Node n,String key){NamedNodeMap a=n.getAttributes();if(a!=null)for(int i=0;i<a.getLength();i++)if(name(a.item(i)).equals(key))return a.item(i).getNodeValue();return "";}
    private static Node child(Node n,String key){for(Node c=n.getFirstChild();c!=null;c=c.getNextSibling())if(c.getNodeType()==Node.ELEMENT_NODE&&name(c).equals(key))return c;return null;}
    static String docx(File file)throws Exception{
        try(ZipFile z=new ZipFile(file)){
            Document doc=parse(entry(z,"word/document.xml",8*1024*1024));
            Map<String,String> links=new HashMap<>();byte[] raw=entry(z,"word/_rels/document.xml.rels",512*1024);
            if(raw!=null){Document rel=parse(raw);NodeList ns=rel.getDocumentElement().getChildNodes();for(int i=0;i<ns.getLength();i++){Node n=ns.item(i);if(!name(n).equals("Relationship")||attr(n,"TargetMode").equalsIgnoreCase("External"))continue;String t=attr(n,"Target");if(t.matches("media/[A-Za-z0-9_.-]+"))links.put(attr(n,"Id"),"word/"+t);}}
            Node body=child(doc.getDocumentElement(),"body");if(body==null)throw new IOException("Invalid DOCX body.");
            StringBuilder html=new StringBuilder();int[] imageBudget={12*1024*1024};
            for(Node n=body.getFirstChild();n!=null;n=n.getNextSibling())block(n,html,z,links,imageBudget,0);
            return wrap(html.toString());
        }
    }
    private static void block(Node n,StringBuilder b,ZipFile z,Map<String,String> rel,int[] budget,int depth)throws Exception{
        if(depth>24||b.length()>25*1024*1024)throw new IOException("Document is too complex.");
        String k=name(n);
        if(k.equals("p")){
            String tag="p";Node prop=child(n,"pPr"),style=prop==null?null:child(prop,"pStyle");
            String s=style==null?"":attr(style,"val").toLowerCase(Locale.ROOT);
            if(s.equals("title"))tag="h1";else if(s.matches("heading[1-6]"))tag="h"+s.substring(7);else if(s.contains("code"))tag="pre";
            b.append("<").append(tag).append(">");for(Node c=n.getFirstChild();c!=null;c=c.getNextSibling())run(c,b,z,rel,budget,depth+1);b.append("</").append(tag).append(">");
        }else if(k.equals("tbl")){b.append("<table>");for(Node row=n.getFirstChild();row!=null;row=row.getNextSibling())if(name(row).equals("tr")){b.append("<tr>");for(Node cell=row.getFirstChild();cell!=null;cell=cell.getNextSibling())if(name(cell).equals("tc")){b.append("<td>");for(Node c=cell.getFirstChild();c!=null;c=c.getNextSibling())block(c,b,z,rel,budget,depth+1);b.append("</td>");}b.append("</tr>");}b.append("</table>");}
    }
    private static void run(Node n,StringBuilder b,ZipFile z,Map<String,String> rel,int[] budget,int depth)throws Exception{
        if(depth>32||b.length()>25*1024*1024)throw new IOException("Document is too complex.");
        String k=name(n);
        if(k.equals("t")){b.append(esc(n.getTextContent()));return;}if(k.equals("tab")){b.append("&emsp;");return;}if(k.equals("br")||k.equals("cr")){b.append("<br>");return;}
        if(k.equals("pPr")||k.equals("rPr")||k.equals("instrText")||k.equals("delText"))return;
        if(k.equals("blip")){
            String path=rel.get(attr(n,"embed"));if(path==null)return;String lower=path.toLowerCase(Locale.ROOT);
            String mime=lower.endsWith(".png")?"image/png":lower.matches(".*\\.jpe?g$")?"image/jpeg":lower.endsWith(".gif")?"image/gif":lower.endsWith(".webp")?"image/webp":"";
            if(mime.isEmpty()||budget[0]<=0){b.append("<span>[Image omitted]</span>");return;}
            try{byte[] image=entry(z,path,Math.min(budget[0],5*1024*1024));if(image!=null){budget[0]-=image.length;b.append("<img alt='Embedded image' src='data:").append(mime).append(";base64,").append(Base64.getEncoder().encodeToString(image)).append("'>");}}
            catch(IOException ex){b.append("<span>[Large image omitted]</span>");}return;
        }
        Node pr=k.equals("r")?child(n,"rPr"):null;boolean bold=pr!=null&&child(pr,"b")!=null,italic=pr!=null&&child(pr,"i")!=null;
        if(bold)b.append("<strong>");if(italic)b.append("<em>");
        for(Node c=n.getFirstChild();c!=null;c=c.getNextSibling())if(c.getNodeType()==Node.ELEMENT_NODE)run(c,b,z,rel,budget,depth+1);
        if(italic)b.append("</em>");if(bold)b.append("</strong>");
    }
}
