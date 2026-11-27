package dev.moaan.offlinereadtime;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ReadStatsHelper {
    public static final int TARGET_MINUTES = 30;
    private static final long ONE_DAY_MS = 24L * 3600L * 1000L;

    private static volatile long cachedHistoryDayKey = -1L;
    private static volatile int cachedPastFinishDays = 0;

    private static final Set<String> FALLBACK_READ_APPS = new HashSet<String>(Arrays.asList(
            "com.tencent.weread.eink", "com.tencent.weread",
            "com.duokan.einkreader", "com.duokan.reader",
            "org.koreader.launcher",
            "com.flyersoft.moonreader", "com.flyersoft.moonreaderp",
            "com.zhangyue.read.iReader.eink", "com.zhangyue.read.iReader",
            "com.chaozh.iReaderFree",
            "com.amazon.kindlefc", "com.amazon.kindle",
            "com.jd.app.reader", "com.jingdong.app.reader",
            "com.netease.snailread.ink", "com.netease.snailread",
            "com.ophone.reader.ui", "com.dragon.read",
            "com.qidian.QDReader", "io.legado.app.release",
            "org.readera", "com.fbreader", "com.moan.reader"
    ));

    private static final Set<String> EXCLUDED_APPS = new HashSet<String>(Arrays.asList(
            "com.android.packageinstaller",
            "com.baidu.searchbox",
            "com.baidu.searchbox.lite",
            "com.moan.launcher.epd305",
            "com.android.settings",
            "com.android.systemui"
    ));

    private ReadStatsHelper() {}

    public static String formatDuration(long totalSec) {
        long mins = totalSec / 60L;
        if (mins < 60L) {
            return mins + "分钟";
        }
        return (mins / 60L) + "小时" + (mins % 60L) + "分钟";
    }

    public static Set<String> loadReadApps(Context ctx) {
        Set<String> pkgs = new HashSet<String>(FALLBACK_READ_APPS);
        try {
            SharedPreferences sp = ctx.getSharedPreferences("ReadAppList", Context.MODE_PRIVATE);
            String raw = sp.getString("ReadAppList", "");
            if (raw != null && raw.length() > 0) {
                for (String item : raw.split(",")) {
                    String s = item.trim();
                    if (s.contains(".") && !EXCLUDED_APPS.contains(s)) {
                        pkgs.add(s);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return pkgs;
    }

    public static long getStartOfDayMillis(int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public static Map<String, Long> queryPerAppSeconds(Context ctx, long startMs, long endMs) {
        Map<String, Long> perAppMs = new HashMap<String, Long>();
        UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService("usagestats");
        if (usm == null) {
            return perAppMs;
        }
        Set<String> readApps = loadReadApps(ctx);
        long totalMs = 0L;

        try {
            UsageEvents events = usm.queryEvents(startMs, endMs);
            if (events != null) {
                Map<String, Long> fgStart = new HashMap<String, Long>();
                UsageEvents.Event ev = new UsageEvents.Event();
                while (events.hasNextEvent()) {
                    events.getNextEvent(ev);
                    int type = ev.getEventType();
                    long ts = ev.getTimeStamp();
                    if (type == 16) {
                        for (Map.Entry<String, Long> active : fgStart.entrySet()) {
                            long delta = ts - active.getValue().longValue();
                            if (delta > 0L && delta < 6L * 3600L * 1000L) {
                                addMs(perAppMs, active.getKey(), delta);
                                totalMs += delta;
                            }
                        }
                        fgStart.clear();
                        continue;
                    }
                    String pkg = ev.getPackageName();
                    if (pkg == null || !readApps.contains(pkg)) {
                        continue;
                    }
                    if (type == 1) {
                        fgStart.put(pkg, Long.valueOf(ts));
                    } else if (type == 2) {
                        Long st = fgStart.remove(pkg);
                        if (st != null && ts > st.longValue()) {
                            long delta = ts - st.longValue();
                            if (delta < 6L * 3600L * 1000L) {
                                addMs(perAppMs, pkg, delta);
                                totalMs += delta;
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        if (totalMs == 0L) {
            try {
                List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs);
                if (stats != null) {
                    for (UsageStats st : stats) {
                        String pkg = st.getPackageName();
                        long t = st.getTotalTimeInForeground();
                        long mid = (st.getFirstTimeStamp() + st.getLastTimeStamp()) / 2L;
                        if (readApps.contains(pkg) && t > 0L && mid >= startMs && mid < endMs) {
                            addMs(perAppMs, pkg, t);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        Map<String, Long> perAppSec = new HashMap<String, Long>();
        for (Map.Entry<String, Long> e : perAppMs.entrySet()) {
            perAppSec.put(e.getKey(), Long.valueOf(e.getValue().longValue() / 1000L));
        }
        return perAppSec;
    }

    private static void addMs(Map<String, Long> map, String pkg, long delta) {
        Long prev = map.get(pkg);
        map.put(pkg, Long.valueOf((prev == null ? 0L : prev.longValue()) + delta));
    }

    public static long queryTodayReadSeconds(Context ctx) {
        Map<String, Long> m = queryPerAppSeconds(ctx, getStartOfDayMillis(0), System.currentTimeMillis());
        long sum = 0L;
        for (Long v : m.values()) {
            sum += v.longValue();
        }
        return sum;
    }

    public static int queryFinishDays(Context ctx, long todaySec) {
        long todayStart = getStartOfDayMillis(0);
        if (cachedHistoryDayKey != todayStart) {
            cachedPastFinishDays = computePastFinishDays(ctx, todayStart);
            cachedHistoryDayKey = todayStart;
        }
        int todayCount = (todaySec >= TARGET_MINUTES * 60L) ? 1 : 0;
        return cachedPastFinishDays + todayCount;
    }

    private static int computePastFinishDays(Context ctx, long todayStart) {
        int days = 0;
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService("usagestats");
            if (usm == null) {
                return 0;
            }
            Set<String> readApps = loadReadApps(ctx);
            long rangeStart = todayStart - 29L * ONE_DAY_MS;
            List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, rangeStart, todayStart);
            if (stats == null) {
                return 0;
            }
            Map<Long, Long> perDayMs = new HashMap<Long, Long>();
            for (UsageStats st : stats) {
                if (!readApps.contains(st.getPackageName())) {
                    continue;
                }
                long t = st.getTotalTimeInForeground();
                long mid = (st.getFirstTimeStamp() + st.getLastTimeStamp()) / 2L;
                if (t <= 0L || mid < rangeStart || mid >= todayStart) {
                    continue;
                }
                long dayIdx = (mid - rangeStart) / ONE_DAY_MS;
                Long prev = perDayMs.get(Long.valueOf(dayIdx));
                perDayMs.put(Long.valueOf(dayIdx), Long.valueOf((prev == null ? 0L : prev.longValue()) + t));
            }
            long thresholdMs = TARGET_MINUTES * 60L * 1000L;
            for (Long v : perDayMs.values()) {
                if (v.longValue() >= thresholdMs) {
                    days++;
                }
            }
        } catch (Throwable ignored) {
        }
        return days;
    }
}
