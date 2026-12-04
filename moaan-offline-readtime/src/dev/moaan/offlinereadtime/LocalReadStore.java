package dev.moaan.offlinereadtime;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

public final class LocalReadStore {
    private static final String PREF_NAME = "moaan_offline_read_ledger";
    private static final String KEY_TARGET_MINUTES = "target_minutes";
    private static final String DAY_PREFIX = "day_";
    public static final int DEFAULT_TARGET_MINUTES = 30;

    private LocalReadStore() {}

    private static SharedPreferences getPrefs(Context ctx) {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static String toDateKey(long millis) {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(millis));
    }

    public static int getTargetMinutes(Context ctx) {
        try {
            int val = getPrefs(ctx).getInt(KEY_TARGET_MINUTES, DEFAULT_TARGET_MINUTES);
            return (val >= 5 && val <= 600) ? val : DEFAULT_TARGET_MINUTES;
        } catch (Throwable ignored) {
            return DEFAULT_TARGET_MINUTES;
        }
    }

    public static void setTargetMinutes(Context ctx, int minutes) {
        if (minutes < 5 || minutes > 600) {
            return;
        }
        try {
            getPrefs(ctx).edit().putInt(KEY_TARGET_MINUTES, minutes).apply();
        } catch (Throwable ignored) {
        }
    }

    public static long getDaySeconds(Context ctx, String dateKey) {
        try {
            return getPrefs(ctx).getLong(DAY_PREFIX + dateKey, 0L);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    public static long saveDaySecondsMax(Context ctx, String dateKey, long seconds) {
        if (seconds < 0L) {
            seconds = 0L;
        }
        try {
            SharedPreferences sp = getPrefs(ctx);
            String key = DAY_PREFIX + dateKey;
            long prev = sp.getLong(key, 0L);
            long best = (seconds > prev) ? seconds : prev;
            if (best != prev) {
                sp.edit().putLong(key, best).apply();
            }
            return best;
        } catch (Throwable ignored) {
            return seconds;
        }
    }

    public static int getTotalFinishDays(Context ctx, int targetMinutes) {
        int count = 0;
        long thresholdSec = targetMinutes * 60L;
        try {
            Map<String, ?> all = getPrefs(ctx).getAll();
            if (all != null) {
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    if (e.getKey() != null && e.getKey().startsWith(DAY_PREFIX) && e.getValue() instanceof Long) {
                        if (((Long) e.getValue()).longValue() >= thresholdSec) {
                            count++;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return count;
    }

    public static long getAllTimeTotalSeconds(Context ctx) {
        long sum = 0L;
        try {
            Map<String, ?> all = getPrefs(ctx).getAll();
            if (all != null) {
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    if (e.getKey() != null && e.getKey().startsWith(DAY_PREFIX) && e.getValue() instanceof Long) {
                        sum += ((Long) e.getValue()).longValue();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return sum;
    }
}
