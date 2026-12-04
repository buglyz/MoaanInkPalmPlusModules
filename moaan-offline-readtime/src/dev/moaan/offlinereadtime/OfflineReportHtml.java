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
    private static final int[] TARGET_OPTIONS = new int[]{30, 45, 60, 90};

    private OfflineReportHtml() {}

    public static String build(Context ctx) {
        ReadStatsHelper.syncRecentHistoryIfNeeded(ctx, true);
        int targetMin = LocalReadStore.getTargetMinutes(ctx);
        long targetSec = targetMin * 60L;

        long now = System.currentTimeMillis();
        long todayStart = ReadStatsHelper.getStartOfDayMillis(0);
        Map<String, Long> todayApps = ReadStatsHelper.queryPerAppSeconds(ctx, todayStart, now);
        long measuredToday = ReadStatsHelper.sumValues(todayApps);
        long todaySec = LocalReadStore.saveDaySecondsMax(ctx, LocalReadStore.toDateKey(todayStart), measuredToday);

        long allTimeSec = LocalReadStore.getAllTimeTotalSeconds(ctx);
        int totalFinishDays = LocalReadStore.getTotalFinishDays(ctx, targetMin);

        List<Map.Entry<String, Long>> appList = new ArrayList<Map.Entry<String, Long>>();
        for (Map.Entry<String, Long> e : todayApps.entrySet()) {
            if (e.getValue().longValue() >= 60L) {
                appList.add(e);
            }
        }
        Collections.sort(appList, new Comparator<Map.Entry<String, Long>>() {
            @Override
            public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                return Long.compare(b.getValue().longValue(), a.getValue().longValue());
            }
        });

        String targetBtns = buildTargetButtons(targetMin);
        String heatmapHtml = build30DayHeatmap(ctx, targetSec);
        String weekHtml = build7DayBars(ctx, todaySec, targetSec);
        String appsHtml = buildAppRows(ctx, appList);

        int todayPct = (int) Math.min(100L, (todaySec * 100L) / targetSec);
        return "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>"
                + "body{margin:0;padding:14px;background:#fff;color:#000;font-family:sans-serif;line-height:1.45;}"
                + ".card{border:2px solid #000;border-radius:8px;padding:12px;margin-bottom:12px;}"
                + ".title{font-size:17px;font-weight:bold;border-bottom:1px solid #000;padding-bottom:6px;margin-bottom:10px;display:flex;justify-content:space-between;}"
                + ".big{font-size:38px;font-weight:bold;margin:4px 0;}"
                + ".sub{font-size:15px;color:#111;margin-bottom:8px;}"
                + ".bar-bg{width:100%;height:11px;border:1px solid #000;background:#fff;}"
                + ".bar-fg{height:100%;background:#000;}"
                + ".btns{display:flex;margin-top:10px;}"
                + ".btn{flex:1;text-align:center;padding:7px 0;margin-right:8px;border:1.5px solid #000;border-radius:6px;text-decoration:none;color:#000;font-size:15px;font-weight:bold;}"
                + ".btn:last-child{margin-right:0;}"
                + ".btn.on{background:#000;color:#fff;}"
                + ".heat{display:grid;grid-template-columns:repeat(6,1fr);grid-gap:6px;gap:6px;}"
                + ".cell{border:1px solid #000;border-radius:4px;text-align:center;padding:6px 0;font-size:14px;}"
                + ".c0{background:#fff;color:#666;}"
                + ".c1{background:#d8d8d8;color:#000;font-weight:bold;}"
                + ".c2{background:#000;color:#fff;font-weight:bold;}"
                + ".legend{font-size:13px;color:#333;margin-top:8px;display:flex;align-items:center;}"
                + ".legend span{display:inline-flex;align-items:center;margin-right:14px;}"
                + ".sw{display:inline-block;width:11px;height:11px;border:1px solid #000;border-radius:2px;margin-right:4px;}"
                + ".row{margin-bottom:9px;}"
                + ".row-head,.app-row{display:flex;justify-content:space-between;font-size:16px;margin-bottom:3px;}"
                + ".app-row{padding:6px 0;border-bottom:1px dashed #666;}"
                + ".app-row:last-child{border-bottom:none;}"
                + ".empty{font-size:15px;color:#444;padding:4px 0;}"
                + "</style></head><body>"
                + "<div class='card'><div class='title'><span>今日阅读</span><span>目标 " + targetMin + "分钟</span></div>"
                + "<div class='big'>" + ReadStatsHelper.formatDuration(todaySec) + "</div>"
                + "<div class='sub'>今日完成 " + todayPct + "% · 历史累计 " + ReadStatsHelper.formatDuration(allTimeSec)
                + " · 累计达标 <b>" + totalFinishDays + "</b> 天</div>"
                + "<div class='bar-bg'><div class='bar-fg' style='width:" + todayPct + "%'></div></div>"
                + "<div class='btns'>" + targetBtns + "</div></div>"
                + "<div class='card'><div class='title'><span>近 30 天打卡热力图</span><span>实心=达标</span></div>"
                + "<div class='heat'>" + heatmapHtml + "</div>"
                + "<div class='legend'><span><i class='sw c0'></i>未读</span><span><i class='sw c1'></i>未达标</span><span><i class='sw c2'></i>已达标</span></div></div>"
                + "<div class='card'><div class='title'><span>今日阅读器明细</span><span></span></div>" + appsHtml + "</div>"
                + "<div class='card'><div class='title'><span>近 7 天阅读记录</span><span></span></div>" + weekHtml + "</div>"
                + "</body></html>";
    }

    private static String buildTargetButtons(int currentTarget) {
        StringBuilder sb = new StringBuilder();
        for (int opt : TARGET_OPTIONS) {
            String cls = (opt == currentTarget) ? "btn on" : "btn";
            sb.append("<a class='").append(cls).append("' href='moaan://setTarget?min=")
                    .append(opt).append("'>").append(opt).append("分钟</a>");
        }
        return sb.toString();
    }

    private static String build30DayHeatmap(Context ctx, long targetSec) {
        SimpleDateFormat dayFmt = new SimpleDateFormat("M/d", Locale.US);
        StringBuilder sb = new StringBuilder();
        for (int i = 29; i >= 0; i--) {
            long ms = ReadStatsHelper.getStartOfDayMillis(i);
            long sec = LocalReadStore.getDaySeconds(ctx, LocalReadStore.toDateKey(ms));
            String cls = (sec >= targetSec) ? "cell c2" : (sec >= 60L ? "cell c1" : "cell c0");
            sb.append("<div class='").append(cls).append("'>")
                    .append(i == 0 ? "今" : dayFmt.format(new Date(ms)))
                    .append("</div>");
        }
        return sb.toString();
    }

    private static String build7DayBars(Context ctx, long todaySec, long targetSec) {
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd (E)", Locale.CHINA);
        long[] daySecs = new long[7];
        String[] dayLabels = new String[7];
        long maxSec = targetSec;
        for (int i = 0; i < 7; i++) {
            long s = ReadStatsHelper.getStartOfDayMillis(i);
            long sec = (i == 0) ? todaySec : LocalReadStore.getDaySeconds(ctx, LocalReadStore.toDateKey(s));
            daySecs[i] = sec;
            dayLabels[i] = (i == 0) ? "今天" : fmt.format(new Date(s));
            if (sec > maxSec) {
                maxSec = sec;
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            int pct = (int) Math.min(100L, (daySecs[i] * 100L) / maxSec);
            String mark = (daySecs[i] >= targetSec) ? " ✓" : "";
            sb.append("<div class='row'><div class='row-head'><span>")
                    .append(dayLabels[i]).append(mark).append("</span><b>")
                    .append(ReadStatsHelper.formatDuration(daySecs[i])).append("</b></div>")
                    .append("<div class='bar-bg'><div class='bar-fg' style='width:")
                    .append(pct).append("%'></div></div></div>");
        }
        return sb.toString();
    }

    private static String buildAppRows(Context ctx, List<Map.Entry<String, Long>> appList) {
        if (appList.isEmpty()) {
            return "<div class='empty'>今日暂无满 1 分钟的阅读记录</div>";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Long> entry : appList) {
            sb.append("<div class='app-row'><span>")
                    .append(escapeHtml(getAppLabel(ctx, entry.getKey())))
                    .append("</span><b>")
                    .append(ReadStatsHelper.formatDuration(entry.getValue().longValue()))
                    .append("</b></div>");
        }
        return sb.toString();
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
