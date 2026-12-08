package com.xr.flash;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 导出 Flash 专项测试结果 HTML 报告。 */
public final class FlashReport {

    public static final class Row {
        public final FlashCases.Case testCase;
        public final String result;
        public final String detail;
        public Row(FlashCases.Case c, String result, String detail) {
            this.testCase = c;
            this.result = result;
            this.detail = detail;
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("\n", "<br>");
    }

    private static String color(String result) {
        if ("PASS".equals(result)) return "#2e7d32";
        if ("FAIL".equals(result)) return "#c62828";
        if ("SKIP".equals(result)) return "#9e9e9e";
        return "#1565c0";
    }

    public static File export(Context ctx, List<Row> rows) throws IOException {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA);
        String ts = fmt.format(new Date());
        File dir = ctx.getExternalFilesDir("flash_reports");
        if (dir == null) dir = ctx.getFilesDir();
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, "XR_flash_report_" + ts + ".html");

        int pass = 0, fail = 0, skip = 0;
        for (Row r : rows) {
            if ("PASS".equals(r.result)) pass++;
            else if ("FAIL".equals(r.result)) fail++;
            else skip++;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset='utf-8'>");
        sb.append("<title>XR Flash 专项测试报告</title>");
        sb.append("<style>body{font-family:Arial,'Microsoft YaHei',sans-serif;margin:24px;color:#222}");
        sb.append("h1{font-size:22px}h2{font-size:16px;margin-top:28px;border-bottom:2px solid #eee;padding-bottom:6px}");
        sb.append("table{border-collapse:collapse;width:100%;font-size:13px}");
        sb.append("th,td{border:1px solid #ddd;padding:8px;vertical-align:top;text-align:left}");
        sb.append("th{background:#f5f5f5}.r{font-weight:bold}.meta{color:#666;font-size:12px}</style></head><body>");
        sb.append("<h1>XR Flash 专项测试报告</h1>");
        sb.append("<p class='meta'>生成时间: ").append(ts).append(" &nbsp;|&nbsp; 设备: ")
                .append(esc(Build.MANUFACTURER + " " + Build.MODEL)).append(" &nbsp;|&nbsp; Android ")
                .append(esc(Build.VERSION.RELEASE)).append("</p>");
        sb.append("<p>用例总数: <b>").append(rows.size()).append("</b> &nbsp; PASS: <b style='color:#2e7d32'>")
                .append(pass).append("</b> &nbsp; FAIL: <b style='color:#c62828'>").append(fail)
                .append("</b> &nbsp; 未执行: <b>").append(skip).append("</b></p>");
        sb.append("<table><tr><th>编号</th><th>类别</th><th>用例</th><th>类型</th><th>结果</th><th>说明</th></tr>");
        for (Row r : rows) {
            sb.append("<tr><td>").append(esc(r.testCase.id)).append("</td><td>")
                    .append(esc(r.testCase.category)).append("</td><td>")
                    .append(esc(r.testCase.title)).append("</td><td>")
                    .append(esc(r.testCase.type)).append("</td><td class='r' style='color:")
                    .append(color(r.result)).append("'>").append(esc(r.result))
                    .append("</td><td><b>步骤:</b> ").append(esc(r.testCase.steps))
                    .append("<br><b>预期:</b> ").append(esc(r.testCase.expected))
                    .append("<br><b>实际:</b> ").append(esc(r.detail)).append("</td></tr>");
        }
        sb.append("</table></body></html>");

        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(sb.toString().getBytes("UTF-8"));
        }
        return out;
    }
}
