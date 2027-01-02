package com.lifeos.tracker;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

public final class StudyDocumentTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    static File docx(String xml)throws Exception{
        File f=File.createTempFile("scheduler-study",".docx");
        f.deleteOnExit();
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){
            z.putNextEntry(new ZipEntry("word/document.xml"));
            z.write(xml.getBytes(StandardCharsets.UTF_8));z.closeEntry();
        }
        return f;
    }
    public static void main(String[] args)throws Exception {
        String md=StudyDocument.markdown("# Azure\n**Queue** and *Topic*\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\n<script>alert(1)</script>\n```csharp\nList<int> items;\n```");
        check(md.contains("<h1>Azure</h1>"),"Markdown title");
        check(md.contains("<strong>Queue</strong>")&&md.contains("<em>Topic</em>"),"Markdown emphasis");
        check(md.contains("<table>")&&md.contains("<td>2</td>"),"Markdown table");
        check(!md.contains("<script>")&&md.contains("&lt;script&gt;"),"HTML escaped");
        check(md.contains("List&lt;int&gt; items;"),"Code preserved");
        String xml="<w:document xmlns:w='http://schemas.openxmlformats.org/wordprocessingml/2006/main'><w:body><w:p><w:pPr><w:pStyle w:val='Heading1'/></w:pPr><w:r><w:t>Study notes</w:t></w:r></w:p><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>Queue &amp; Topic</w:t></w:r></w:p><w:tbl><w:tr><w:tc><w:p><w:r><w:t>Example</w:t></w:r></w:p></w:tc></w:tr></w:tbl></w:body></w:document>";
        String word=StudyDocument.docx(docx(xml));
        check(word.contains("<h1>Study notes</h1>"),"Word heading");
        check(word.contains("<strong>Queue &amp; Topic</strong>"),"Word run");
        check(word.contains("<td><p>Example</p></td>"),"Word table");
        boolean rejected=false;
        try{StudyDocument.docx(docx("<!DOCTYPE x [<!ENTITY ext SYSTEM 'file:///etc/passwd'>]>"+xml));}catch(IOException ex){rejected=true;}
        check(rejected,"DTD rejected");
        System.out.println("PASS: Markdown and DOCX rendering, HTML escaping and DTD rejection");
    }
}
