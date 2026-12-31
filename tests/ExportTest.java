package io.madar.local;

import java.io.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;

public final class ExportTest {
    public static void main(String[] args) throws Exception {
        String first = "أوّل ما نزل المطر <&> 📝";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        WordFile.write(bytes, first + "\r\nمراكب من ورق.");
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            for (ZipEntry file; (file = zip.getNextEntry()) != null;) {
                if (!file.getName().equals("word/document.xml")) continue;
                var xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new ByteArrayInputStream(zip.readAllBytes()));
                var lines = xml.getElementsByTagName("w:t");
                if (lines.getLength() != 2 || !first.equals(lines.item(0).getTextContent())
                        || !"مراكب من ورق.".equals(lines.item(1).getTextContent())
                        || xml.getElementsByTagName("w:rtl").getLength() != 2)
                    throw new AssertionError("Unexpected text or direction");
                if (xml.getElementsByTagName("w:bidi").getLength() != 3
                        || xml.getElementsByTagName("w:jc").getLength() != 0)
                    throw new AssertionError("Paragraphs must follow the RTL leading edge");
                System.out.println("PASS: DOCX Arabic, RTL, XML escaping and line breaks");
                return;
            }
        }
        throw new AssertionError("Missing document");
    }
}
