package com.qingmo.print.core;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * docx 解析：直接读 word/document.xml，抽出段落、加粗、字号、表格。
 * 不引第三方库（POI 在安卓上跑不动）。
 */
public final class DocxParser {

    private DocxParser() {}

    public static String toHtml(File docx) throws Exception {
        ZipFile zip = new ZipFile(docx);
        ZipEntry e = zip.getEntry("word/document.xml");
        if (e == null) {
            zip.close();
            throw new IOException("不是有效的 docx（缺少 document.xml）");
        }
        StringBuilder out = new StringBuilder();
        XmlPullParser p = Xml.newPullParser();
        p.setInput(zip.getInputStream(e), "UTF-8");

        int paraBold = 0;          // 段落级加粗深度
        int runBold = 0;
        int runSize = 0;           // 半磅
        boolean inParagraph = false;
        boolean inRun = false;
        StringBuilder paraBuf = new StringBuilder();
        boolean paraHasBold = false;
        int paraSize = 0;
        int tableDepth = 0;
        int cellDepth = 0;
        List<String> rowCells = new ArrayList<>();
        StringBuilder cellBuf = new StringBuilder();

        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            String tag = p.getName() == null ? "" : p.getName();
            if (tag.contains(":")) tag = tag.substring(tag.indexOf(':') + 1);
            if (ev == XmlPullParser.START_TAG) {
                switch (tag) {
                    case "p":
                        inParagraph = true;
                        paraBuf.setLength(0);
                        paraHasBold = false;
                        paraSize = 0;
                        break;
                    case "r":
                        inRun = true;
                        runBold = 0;
                        runSize = 0;
                        break;
                    case "b":
                        if (inRun) runBold = 1; else paraBold++;
                        break;
                    case "sz":
                        runSize = parseInt(p.getAttributeValue(null, "val"), 0);
                        break;
                    case "tbl":
                        tableDepth++;
                        if (tableDepth == 1) out.append("<p>");
                        break;
                    case "tr":
                        if (tableDepth == 1) out.append("");
                        break;
                    case "tc":
                        cellDepth++;
                        cellBuf.setLength(0);
                        break;
                    case "t":
                        String txt = p.nextText();
                        if (cellDepth > 0) cellBuf.append(txt);
                        if (inParagraph) paraBuf.append(txt);
                        break;
                    case "tab":
                        if (inParagraph) paraBuf.append("    ");
                        break;
                    case "br":
                        if (inParagraph) paraBuf.append("\n");
                        break;
                    default:
                        break;
                }
            } else if (ev == XmlPullParser.END_TAG) {
                switch (tag) {
                    case "r":
                        inRun = false;
                        if (runBold > 0) paraHasBold = true;
                        if (runSize > 0) paraSize = runSize;
                        break;
                    case "tc":
                        cellDepth--;
                        if (tableDepth == 1) {
                            out.append(Importer.escape(cellBuf.toString())).append("   ");
                        }
                        break;
                    case "tr":
                        if (tableDepth == 1) out.append("<br/>");
                        break;
                    case "tbl":
                        tableDepth--;
                        if (tableDepth == 0) out.append("<p></p>");
                        break;
                    case "p":
                        inParagraph = false;
                        if (cellDepth > 0) { paraBuf.setLength(0); break; }
                        String body = Importer.escape(paraBuf.toString());
                        if (body.trim().isEmpty()) {
                            out.append("<p><br></p>");
                        } else {
                            String style = "";
                            if (paraSize > 0) style = " style=\"font-size:" + (paraSize / 2f) + "pt\"";
                            if (paraHasBold) {
                                out.append("<p><b><span").append(style).append(">").append(body)
                                        .append("</span></b></p>");
                            } else if (!style.isEmpty()) {
                                out.append("<p><span").append(style).append(">").append(body)
                                        .append("</span></p>");
                            } else {
                                out.append("<p>").append(body).append("</p>");
                            }
                        }
                        break;
                    default:
                        break;
                }
            }
            ev = p.next();
        }
        zip.close();
        return out.toString();
    }

    private static int parseInt(String s, int def) {
        if (s == null) return def;
        try { return (int) Float.parseFloat(s); } catch (Exception e) { return def; }
    }
}
