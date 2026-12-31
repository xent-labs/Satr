package io.madar.local;

import java.io.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

public final class WordFile {
    static final String TYPE="application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static void entry(ZipOutputStream zip,String path,String body)throws IOException{
        zip.putNextEntry(new ZipEntry(path));
        zip.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"+body).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
    static void write(OutputStream dest,String text)throws IOException{
        try(ZipOutputStream zip=new ZipOutputStream(dest)){
            entry(zip,"[Content_Types].xml","<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" ContentType=\""+TYPE+".main+xml\"/></Types>");
            entry(zip,"_rels/.rels","<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>");
            StringBuilder doc=new StringBuilder("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>");
            // No w:jc: Word mirrors left/right in bidi paragraphs, while the default edge is the right one.
            for(String line:text.split("\\r?\\n",-1)){
                doc.append("<w:p><w:pPr><w:bidi/><w:spacing w:after=\"150\" w:line=\"390\" w:lineRule=\"auto\"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii=\"Arial\" w:hAnsi=\"Arial\" w:cs=\"Arial\"/><w:sz w:val=\"28\"/><w:szCs w:val=\"28\"/><w:rtl/><w:lang w:bidi=\"ar-SA\"/></w:rPr><w:t xml:space=\"preserve\">");
                doc.append(line.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]","").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"));
                doc.append("</w:t></w:r></w:p>");
            }
            entry(zip,"word/document.xml",doc.append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1200\" w:right=\"1200\" w:bottom=\"1200\" w:left=\"1200\" w:header=\"600\" w:footer=\"600\" w:gutter=\"0\"/><w:bidi/></w:sectPr></w:body></w:document>").toString());
        }
    }
}
