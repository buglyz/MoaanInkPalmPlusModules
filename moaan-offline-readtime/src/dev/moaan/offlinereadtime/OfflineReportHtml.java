package dev.moaan.offlinereadtime;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class OfflineReportHtml {
    private OfflineReportHtml() {}

    public static String build(Context ctx) {
        long now = System.currentTimeMillis();
        long todayStart = ReadStatsHelper.getStartOfDayMillis(0);
        Map<String, Long> todayApps = ReadStatsHelper.queryPerAppSeconds(ctx, todayStart, now);
        long todaySec = 0L;
        List<Map.Entry<String, Long>> appList = new ArrayList<Map.Entry<String, Long>>();
        for (Map.Entry<String, Long> e : todayApps.entrySet()) {
            long sec = e.getValue().longValue();
            todaySec += sec;
            if (sec >= 60L) {
                appList.add(e);
            }
        }
        Collections.sort(appList, new Comparator<Map.Entry<String, Long>>() {
            @Override
            public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                return Long.compare(b.getValue().longValue(), a.getValue().longValue());
            }
        });

        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd (E)", Locale.CHINA);
        long weekTotalSec = 0L;
        int weekFinish = 0;
        long targetSec = ReadStatsHelper.TARGET_MINUTES * 60L;
        long maxSec = targetSec;
        long[] daySecs = new long[7];
        String[] dayLabels = new String[7];

        for (int i = 0; i < 7; i++) {
            long s = ReadStatsHelper.getStartOfDayMillis(i);
            long e = (i == 0) ? now : ReadStatsHelper.getStartOfDayMillis(i - 1);
            long sec = (i == 0) ? todaySec : sumValues(ReadStatsHelper.queryPerAppSeconds(ctx, s, e));
            daySecs[i] = sec;
            dayLabels[i] = (i == 0) ? "今天" : fmt.format(new Date(s));
            weekTotalSec += sec;
            if (sec >= targetSec) {
                weekFinish++;
            }
            if (sec > maxSec) {
                maxSec = sec;
            }
        }

        StringBuilder daysHtml = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            int pct = (int) Math.min(100L, (daySecs[i] * 100L) / maxSec);
            String mark = (daySecs[i] >= targetSec) ? " ✓" : "";
            daysHtml.append("<div class='row'><div class='row-head'><span>")
                    .append(dayLabels[i]).append(mark).append("</span><b>")
                    .append(ReadStatsHelper.formatDuration(daySecs[i])).append("</b></div>")
                    .append("<div class='bar-bg'><div class='bar-fg' style='width:")
                    .append(pct).append("%'></div></div></div>");
        }

        StringBuilder appsHtml = new StringBuilder();
        if (appList.isEmpty()) {
            appsHtml.append("<div class='empty'>今日暂无满 1 分钟的阅读记录</div>");
        } else {
            for (Map.Entry<String, Long> entry : appList) {
                appsHtml.append("<div class='app-row'><span>")
                        .append(escapeHtml(getAppLabel(ctx, entry.getKey())))
                        .append("</span><b>")
                        .append(ReadStatsHelper.formatDuration(entry.getValue().longValue()))
                        .append("</b></div>");
            }
        }

        int todayPct = (int) Math.min(100L, (todaySec * 100L) / targetSec);
        return "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>"
                + "body{margin:0;padding:16px;background:#fff;color:#000;font-family:sans-serif;line-height:1.5;}"
                + ".card{border:2px solid #000;border-radius:8px;padding:14px;margin-bottom:14px;}"
                + ".title{font-size:15px;font-weight:bold;border-bottom:1px solid #000;padding-bottom:6px;margin-bottom:10px;}"
                + ".big{font-size:32px;font-weight:bold;margin:6px 0;}"
                + ".sub{font-size:13px;color:#222;margin-bottom:8px;}"
                + ".bar-bg{width:100%;height:10px;border:1px solid #000;background:#fff;}"
                + ".bar-fg{height:100%;background:#000;}"
                + ".row{margin-bottom:10px;}"
                + ".row-head,.app-row{display:flex;justify-content:space-between;font-size:14px;margin-bottom:4px;}"
                + ".app-row{padding:6px 0;border-bottom:1px dashed #666;}"
                + ".app-row:last-child{border-bottom:none;}"
                + ".empty{font-size:14px;color:#444;padding:6px 0;}"
                + "</style></head><body>"
                + "<div class='card'><div class='title'>今日阅读（离线本地统计）</div>"
                + "<div class='big'>" + ReadStatsHelper.formatDuration(todaySec) + "</div>"
                + "<div class='sub'>每日目标 " + ReadStatsHelper.TARGET_MINUTES + "分钟 · 完成度 " + todayPct
                + "% · 近7天累计 " + ReadStatsHelper.formatDuration(weekTotalSec) + "（达标 " + weekFinish + " 天）</div>"
                + "<div class='bar-bg'><div class='bar-fg' style='width:" + todayPct + "%'></div></div></div>"
                + "<div class='card'><div class='title'>今日阅读器明细</div>" + appsHtml + "</div>"
                + "<div class='card'><div class='title'>近 7 天阅读记录</div>" + daysHtml + "</div>"
                + "</body></html>";
    }

    private static long sumValues(Map<String, Long> map) {
        long sum = 0L;
        for (Long v : map.values()) {
            sum += v.longValue();
        }
        return sum;
    }

    private static String getAppLabel(Context ctx, String pkg) {
        try {
            PackageManager pm = ctx.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(info);
            if (label != null && label.length() > 0) {
                return label.toString();
            }
        } catch (Throwable ignored) {
        }
        return pkg;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
