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
    private static final long ONE_DAY_MS = 24L * 3600L * 1000L;
    private static final long LOOKBACK_MS = 12L * 3600L * 1000L;
    private static final long MAX_SESSION_MS = 6L * 3600L * 1000L;

    private static volatile long lastSyncedDayKey = -1L;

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

    /**
     * 精确计算 [startMs, endMs] 窗口内各阅读器前台秒数。
     * 向前追溯 12 小时事件流，精准切分跨午夜连续阅读会话，不漏算也不重复。
     */
    public static Map<String, Long> queryPerAppSeconds(Context ctx, long startMs, long endMs) {
        Map<String, Long> perAppMs = new HashMap<String, Long>();
        UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService("usagestats");
        if (usm == null) {
            return perAppMs;
        }
        Set<String> readApps = loadReadApps(ctx);
        long totalMs = 0L;

        try {
            long queryStart = (startMs > LOOKBACK_MS) ? (startMs - LOOKBACK_MS) : 0L;
            UsageEvents events = usm.queryEvents(queryStart, endMs);
            if (events != null) {
                Map<String, Long> fgStart = new HashMap<String, Long>();
                UsageEvents.Event ev = new UsageEvents.Event();
                while (events.hasNextEvent()) {
                    events.getNextEvent(ev);
                    int type = ev.getEventType();
                    long ts = ev.getTimeStamp();
                    if (type == 16) { // SCREEN_NON_INTERACTIVE
                        for (Map.Entry<String, Long> active : fgStart.entrySet()) {
                            totalMs += addOverlap(perAppMs, active.getKey(), active.getValue().longValue(), ts, startMs, endMs);
                        }
                        fgStart.clear();
                        continue;
                    }
                    String pkg = ev.getPackageName();
                    if (pkg == null || !readApps.contains(pkg)) {
                        continue;
                    }
                    if (type == 1) { // ACTIVITY_RESUMED
                        fgStart.put(pkg, Long.valueOf(ts));
                    } else if (type == 2) { // ACTIVITY_PAUSED
                        Long st = fgStart.remove(pkg);
                        if (st != null) {
                            totalMs += addOverlap(perAppMs, pkg, st.longValue(), ts, startMs, endMs);
                        }
                    }
                }
                // 若截止 endMs（如当天午夜或当前时刻）仍有阅读器在前台，结算至 endMs
                for (Map.Entry<String, Long> active : fgStart.entrySet()) {
                    totalMs += addOverlap(perAppMs, active.getKey(), active.getValue().longValue(), endMs, startMs, endMs);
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

    private static long addOverlap(Map<String, Long> map, String pkg, long segStart, long segEnd, long winStart, long winEnd) {
        if (segEnd <= segStart || (segEnd - segStart) >= MAX_SESSION_MS) {
            return 0L;
        }
        long s = (segStart > winStart) ? segStart : winStart;
        long e = (segEnd < winEnd) ? segEnd : winEnd;
        if (e > s) {
            long delta = e - s;
            addMs(map, pkg, delta);
            return delta;
        }
        return 0L;
    }

    private static void addMs(Map<String, Long> map, String pkg, long delta) {
        Long prev = map.get(pkg);
        map.put(pkg, Long.valueOf((prev == null ? 0L : prev.longValue()) + delta));
    }

    public static long sumValues(Map<String, Long> map) {
        long sum = 0L;
        for (Long v : map.values()) {
            sum += v.longValue();
        }
        return sum;
    }

    public static long queryAndPersistTodaySeconds(Context ctx) {
        long todayStart = getStartOfDayMillis(0);
        long now = System.currentTimeMillis();
        long measured = sumValues(queryPerAppSeconds(ctx, todayStart, now));
        return LocalReadStore.saveDaySecondsMax(ctx, LocalReadStore.toDateKey(todayStart), measured);
    }

    /** 每天自动把过去 10 天内系统 UsageStats 数据同步补齐进永久本地账本（单调不减） */
    public static void syncRecentHistoryIfNeeded(Context ctx, boolean force) {
        long todayStart = getStartOfDayMillis(0);
        if (!force && lastSyncedDayKey == todayStart) {
            return;
        }
        lastSyncedDayKey = todayStart;
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService("usagestats");
            if (usm == null) {
                return;
            }
            Set<String> readApps = loadReadApps(ctx);
            long rangeStart = todayStart - 10L * ONE_DAY_MS;
            List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, rangeStart, todayStart);
            if (stats != null) {
                Map<String, Long> perDayMs = new HashMap<String, Long>();
                for (UsageStats st : stats) {
                    if (!readApps.contains(st.getPackageName())) {
                        continue;
                    }
                    long t = st.getTotalTimeInForeground();
                    long mid = (st.getFirstTimeStamp() + st.getLastTimeStamp()) / 2L;
                    if (t <= 0L || mid < rangeStart || mid >= todayStart) {
                        continue;
                    }
                    String key = LocalReadStore.toDateKey(mid);
                    Long prev = perDayMs.get(key);
                    perDayMs.put(key, Long.valueOf((prev == null ? 0L : prev.longValue()) + t));
                }
                for (Map.Entry<String, Long> e : perDayMs.entrySet()) {
                    LocalReadStore.saveDaySecondsMax(ctx, e.getKey(), e.getValue().longValue() / 1000L);
                }
            }
            // 昨天额外用跨午夜事件流精准补录一次
            long yStart = getStartOfDayMillis(1);
            long ySec = sumValues(queryPerAppSeconds(ctx, yStart, todayStart));
            if (ySec > 0L) {
                LocalReadStore.saveDaySecondsMax(ctx, LocalReadStore.toDateKey(yStart), ySec);
            }
        } catch (Throwable ignored) {
        }
    }
}
