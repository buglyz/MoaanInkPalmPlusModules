package dev.moaan.offlinereadtime;

import android.content.Context;
import android.content.Intent;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;

import java.util.List;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class HookEntry implements IXposedHookLoadPackage {
    private static final String TARGET_PKG = "com.moan.launcher.epd305";
    private static final String LAUNCHER_CLS = "com.moan.launcher.Launcher";
    private static final String LAUNCHER_TOUCH_CLS = "com.moan.launcher.Launcher$8";
    private static final String DETAIL_CLS = "com.moan.launcher.activity.ReadTimeDetailActivity";
    private static final String BEAN_CLS = "com.moan.launcher.response.MainViewReadTimeBean";

    private static final int ID_TODAY_FINISH_PER = 0x7f0902c6;
    private static final int ID_DETAIL_WEBVIEW = 0x7f0902f1;
    private static final int ID_DETAIL_SHARE = 0x7f09011d;
    private static final int COMPLEX_UNIT_PX = 0;
    private static final int GRAVITY_CENTER = 17;

    private static float origNumTextSizePx = -1f;
    private static float downX = 0f;
    private static float downY = 0f;

    @Override
    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PKG.equals(lpparam.packageName)) {
            return;
        }
        try {
            final ClassLoader cl = lpparam.classLoader;
            final Class<?> launcherCls = XposedHelpers.findClass(LAUNCHER_CLS, cl);
            final Class<?> beanCls = XposedHelpers.findClass(BEAN_CLS, cl);
            final Class<?> detailCls = XposedHelpers.findClass(DETAIL_CLS, cl);

            XposedHelpers.findAndHookMethod(launcherCls, "getMainViewReadTime", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object launcher = param.thisObject;
                        Context ctx = (Context) XposedHelpers.callMethod(launcher, "getApplicationContext");
                        ReadStatsHelper.syncRecentHistoryIfNeeded(ctx, false);
                        int targetMin = LocalReadStore.getTargetMinutes(ctx);
                        long todaySec = ReadStatsHelper.queryAndPersistTodaySeconds(ctx);
                        int finishDays = LocalReadStore.getTotalFinishDays(ctx, targetMin);

                        Object bean = beanCls.newInstance();
                        XposedHelpers.callMethod(bean, "setTargetTime", targetMin);
                        XposedHelpers.callMethod(bean, "setReadTimeToday", todaySec);
                        XposedHelpers.callMethod(bean, "setFinishDays", finishDays);

                        final Object finalLauncher = launcher;
                        final Object finalBean = bean;
                        XposedHelpers.callMethod(finalLauncher, "runOnUiThread", new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    if (XposedHelpers.getObjectField(finalLauncher, "viewPagerAdapter") != null) {
                                        XposedHelpers.callMethod(finalLauncher, "setReadTimeView", finalBean);
                                    }
                                } catch (Throwable t) {
                                    XposedBridge.log("MoanOfflineReadTime ui setReadTimeView err: " + t);
                                }
                            }
                        });
                        param.setResult(null);
                    } catch (Throwable t) {
                        XposedBridge.log("MoanOfflineReadTime getMainViewReadTime err: " + t);
                    }
                }
            });

            XposedHelpers.findAndHookMethod(launcherCls, "setReadTimeView", beanCls, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object bean = param.args[0];
                        long todaySec = 0L;
                        if (bean != null) {
                            todaySec = ((Long) XposedHelpers.callMethod(bean, "getReadTimeToday")).longValue();
                        }
                        updatePercentageToDuration(param.thisObject, todaySec);
                    } catch (Throwable t) {
                        XposedBridge.log("MoanOfflineReadTime setReadTimeView err: " + t);
                    }
                }
            });

            XposedHelpers.findAndHookMethod(launcherCls, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        XposedHelpers.callMethod(param.thisObject, "getMainViewReadTime");
                    } catch (Throwable t) {
                        XposedBridge.log("MoanOfflineReadTime onResume err: " + t);
                    }
                }
            });

            Class<?> touchCls = XposedHelpers.findClass(LAUNCHER_TOUCH_CLS, cl);
            XposedHelpers.findAndHookMethod(touchCls, "onTouch", View.class, MotionEvent.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        MotionEvent ev = (MotionEvent) param.args[1];
                        if (ev == null) return;
                        int action = ev.getAction();
                        if (action == MotionEvent.ACTION_DOWN) {
                            downX = ev.getX();
                            downY = ev.getY();
                        } else if (action == MotionEvent.ACTION_UP) {
                            if (Math.abs(ev.getX() - downX) < 30f && Math.abs(ev.getY() - downY) < 30f) {
                                Object launcher = XposedHelpers.getObjectField(param.thisObject, "this$0");
                                Context ctx = (Context) XposedHelpers.callMethod(launcher, "getApplicationContext");
                                Intent intent = new Intent(ctx, detailCls);
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                XposedHelpers.callMethod(launcher, "startActivity", intent);
                            }
                            param.setResult(Boolean.TRUE);
                        }
                    } catch (Throwable t) {
                        XposedBridge.log("MoanOfflineReadTime onTouch err: " + t);
                    }
                }
            });

            XposedHelpers.findAndHookMethod(detailCls, "init", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        final Object activity = param.thisObject;
                        final Context ctx = (Context) XposedHelpers.callMethod(activity, "getApplicationContext");
                        XposedHelpers.callMethod(activity, "setTitle", "阅读数据");
                        View share = (View) XposedHelpers.callMethod(activity, "findViewById", ID_DETAIL_SHARE);
                        if (share != null) share.setVisibility(View.GONE);
                        final WebView wv = (WebView) XposedHelpers.callMethod(activity, "findViewById", ID_DETAIL_WEBVIEW);
                        if (wv != null) {
                            XposedHelpers.setObjectField(activity, "webView", wv);
                            WebSettings ws = wv.getSettings();
                            if (ws != null) {
                                ws.setJavaScriptEnabled(false);
                                ws.setDefaultTextEncodingName("UTF-8");
                            }
                            wv.setWebViewClient(new WebViewClient() {
                                @Override
                                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                                    if (url != null && url.startsWith("moaan://setTarget?min=")) {
                                        try {
                                            int m = Integer.parseInt(url.substring("moaan://setTarget?min=".length()));
                                            LocalReadStore.setTargetMinutes(ctx, m);
                                            view.loadDataWithBaseURL(null, OfflineReportHtml.build(ctx), "text/html", "UTF-8", null);
                                        } catch (Throwable ignored) {}
                                        return true;
                                    }
                                    return false;
                                }
                            });
                            wv.loadDataWithBaseURL(null, OfflineReportHtml.build(ctx), "text/html", "UTF-8", null);
                        }
                        param.setResult(null);
                    } catch (Throwable t) {
                        XposedBridge.log("MoanOfflineReadTime detail init err: " + t);
                    }
                }
            });

            XposedBridge.log("MoanOfflineReadTime v2.0 hooked successfully.");
        } catch (Throwable t) {
            XposedBridge.log("MoanOfflineReadTime init err: " + t);
        }
    }

    private static void updatePercentageToDuration(Object launcher, long todaySec) {
        Object adapter = XposedHelpers.getObjectField(launcher, "viewPagerAdapter");
        if (adapter == null) return;
        List<?> views = (List<?>) XposedHelpers.callMethod(adapter, "getSubViewList");
        if (views == null || views.isEmpty()) return;
        View mainView = (View) views.get(0);
        if (mainView == null) return;
        View target = mainView.findViewById(ID_TODAY_FINISH_PER);
        if (!(target instanceof TextView)) return;
        TextView numTv = (TextView) target;
        if (origNumTextSizePx <= 0f) origNumTextSizePx = numTv.getTextSize();
        long mins = todaySec / 60L;
        hideTodayFinishLabel(numTv);
        Object parentObj = numTv.getParent();
        if (parentObj instanceof View) ((View) parentObj).setTranslationY(mins >= 60L ? -42f : -14f);

        TextView unitTv = findPercentSibling(numTv);
        if (mins < 60L) {
            numTv.setSingleLine(true);
            numTv.setMaxLines(1);
            numTv.setLineSpacing(0f, 1.0f);
            if (origNumTextSizePx > 0f) {
                numTv.setTextSize(COMPLEX_UNIT_PX, origNumTextSizePx);
            }
            numTv.setText(String.valueOf(mins));
            if (unitTv != null) {
                unitTv.setText("分钟");
                unitTv.setVisibility(View.VISIBLE);
            } else {
                numTv.setText(mins + "分钟");
            }
        } else {
            long hours = mins / 60L;
            long remMins = mins % 60L;
            float basePx = (origNumTextSizePx > 0f) ? origNumTextSizePx : 96f;
            numTv.setSingleLine(false);
            numTv.setMaxLines(2);
            numTv.setGravity(GRAVITY_CENTER);
            numTv.setIncludeFontPadding(false);
            numTv.setLineSpacing(0f, 0.82f);
            numTv.setTextSize(COMPLEX_UNIT_PX, basePx * 0.78f);
            numTv.setText(buildHourSpan(hours, remMins));
            if (unitTv != null) {
                unitTv.setVisibility(View.GONE);
            }
        }
    }

    private static CharSequence buildHourSpan(long hours, long remMins) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(String.valueOf(hours));
        int u1 = sb.length();
        sb.append("小时");
        sb.setSpan(new RelativeSizeSpan(0.46f), u1, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("\n");
        sb.append(String.valueOf(remMins));
        int u2 = sb.length();
        sb.append("分钟");
        sb.setSpan(new RelativeSizeSpan(0.46f), u2, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private static void hideTodayFinishLabel(TextView numTv) {
        Object p = numTv.getParent();
        if (!(p instanceof ViewGroup)) return;
        Object gp = ((ViewGroup) p).getParent();
        if (!(gp instanceof ViewGroup)) return;
        ViewGroup circleGroup = (ViewGroup) gp;
        int count = circleGroup.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = circleGroup.getChildAt(i);
            if (child instanceof TextView) {
                CharSequence cs = ((TextView) child).getText();
                if (cs != null && "今日完成".equals(cs.toString().trim())) {
                    child.setVisibility(View.GONE);
                }
            }
        }
    }

    private static TextView findPercentSibling(TextView numTv) {
        Object p = numTv.getParent();
        if (!(p instanceof ViewGroup)) return null;
        TextView found = searchPercentInGroup((ViewGroup) p, numTv);
        if (found != null) return found;
        Object gp = ((ViewGroup) p).getParent();
        return (gp instanceof ViewGroup) ? searchPercentInGroup((ViewGroup) gp, numTv) : null;
    }

    private static TextView searchPercentInGroup(ViewGroup group, TextView exclude) {
        int count = group.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = group.getChildAt(i);
            if (child == exclude) continue;
            if (child instanceof TextView) {
                CharSequence cs = ((TextView) child).getText();
                if (cs != null) {
                    String s = cs.toString().trim();
                    if ("%".equals(s) || "分".equals(s) || "时".equals(s) || "m".equals(s) || "分钟".equals(s)) {
                        return (TextView) child;
                    }
                }
            } else if (child instanceof ViewGroup) {
                TextView nested = searchPercentInGroup((ViewGroup) child, exclude);
                if (nested != null) return nested;
            }
        }
        return null;
    }
}
