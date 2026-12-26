package com.adqa.probe;

import android.app.Activity;
import android.util.Log;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class AdQaHook implements IXposedHookLoadPackage {

    private static final String TARGET_PKG = "com.fame.plus.follow";
    private static final String TAG = "AdQA";
    private static final Set<String> HOOKED_KEYS = ConcurrentHashMap.newKeySet();

    private static void emit(String event, String sdk) {
        Log.i(TAG, "event=" + event + " sdk=" + sdk);
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PKG.equals(lpparam.packageName)) {
            return;
        }
        ClassLoader cl = lpparam.classLoader;
        emit("probe_loaded", "xposed");

        hookLevelPlayNew(cl);
        hookIronSourceLegacy(cl);
        hookUnityAds(cl);
        hookAppLovin(cl);
        hookAdMob(cl);
        hookAdActivities(cl);
    }

    // 1. IronSource LevelPlay 8.x 新版 API: LevelPlayRewardedAd.setListener(...)
    private void hookLevelPlayNew(ClassLoader cl) {
        Class<?> cls = XposedHelpers.findClassIfExists(
                "com.unity3d.mediation.rewarded.LevelPlayRewardedAd", cl);
        if (cls == null) return;
        try {
            XposedBridge.hookAllMethods(cls, "setListener", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                        hookRewardListenerClass(param.args[0].getClass(), "levelplay");
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    // 2. IronSource 经典聚合 API: IronSource.setLevelPlayRewardedVideoListener / setRewardedVideoListener
    private void hookIronSourceLegacy(ClassLoader cl) {
        Class<?> isCls = XposedHelpers.findClassIfExists(
                "com.ironsource.mediationsdk.IronSource", cl);
        if (isCls == null) return;
        for (String method : new String[]{
                "setLevelPlayRewardedVideoListener",
                "setRewardedVideoListener",
                "setLevelPlayInterstitialListener",
                "setInterstitialListener"
        }) {
            try {
                XposedBridge.hookAllMethods(isCls, method, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                            hookRewardListenerClass(param.args[0].getClass(), "ironsource");
                        }
                    }
                });
            } catch (Throwable ignored) {
            }
        }
    }

    // 3. UnityAds 4.x: UnityAds.show(..., IUnityAdsShowListener)
    private void hookUnityAds(ClassLoader cl) {
        Class<?> unityCls = XposedHelpers.findClassIfExists("com.unity3d.ads.UnityAds", cl);
        Class<?> listenerIf = XposedHelpers.findClassIfExists("com.unity3d.ads.IUnityAdsShowListener", cl);
        if (unityCls == null || listenerIf == null) return;
        try {
            XposedBridge.hookAllMethods(unityCls, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args == null) return;
                    for (Object arg : param.args) {
                        if (arg != null && listenerIf.isInstance(arg)) {
                            hookUnityListenerClass(arg.getClass());
                        }
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void hookUnityListenerClass(Class<?> listenerCls) {
        String key = "unity:" + listenerCls.getName();
        if (!HOOKED_KEYS.add(key)) return;

        safeHookAll(listenerCls, "onUnityAdsShowStart", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                emit("ad_shown", "unity");
            }
        });
        safeHookAll(listenerCls, "onUnityAdsShowFailure", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                emit("ad_failed", "unity");
            }
        });
        safeHookAll(listenerCls, "onUnityAdsShowComplete", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object stateObj = (param.args != null && param.args.length > 1) ? param.args[1] : null;
                String state = stateObj != null ? stateObj.toString() : "";
                if ("COMPLETED".equalsIgnoreCase(state)) {
                    emit("ad_rewarded", "unity");
                } else {
                    emit("ad_skipped", "unity");
                }
                emit("ad_closed", "unity");
            }
        });
    }

    // 4. AppLovin MAX 13.x: MaxRewardedAd.setListener / MaxInterstitialAd.setListener
    private void hookAppLovin(ClassLoader cl) {
        for (String clsName : new String[]{
                "com.applovin.mediation.ads.MaxRewardedAd",
                "com.applovin.mediation.ads.MaxInterstitialAd"
        }) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            try {
                XposedBridge.hookAllMethods(cls, "setListener", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                            hookRewardListenerClass(param.args[0].getClass(), "applovin");
                        }
                    }
                });
            } catch (Throwable ignored) {
            }
        }
    }

    // 5. AdMob 兜底
    private void hookAdMob(ClassLoader cl) {
        Class<?> rwCls = XposedHelpers.findClassIfExists("com.google.android.gms.ads.rewarded.RewardedAd", cl);
        Class<?> earnedIf = XposedHelpers.findClassIfExists("com.google.android.gms.ads.OnUserEarnedRewardListener", cl);
        if (rwCls != null) {
            try {
                XposedBridge.hookAllMethods(rwCls, "show", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args == null || earnedIf == null) return;
                        for (Object arg : param.args) {
                            if (arg != null && earnedIf.isInstance(arg)) {
                                hookAdMobEarnedClass(arg.getClass());
                            }
                        }
                    }
                });
                XposedBridge.hookAllMethods(rwCls, "setFullScreenContentCallback", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                            hookRewardListenerClass(param.args[0].getClass(), "admob");
                        }
                    }
                });
            } catch (Throwable ignored) {
            }
        }
    }

    private void hookAdMobEarnedClass(Class<?> cls) {
        String key = "admob_earn:" + cls.getName();
        if (!HOOKED_KEYS.add(key)) return;
        safeHookAll(cls, "onUserEarnedReward", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                emit("ad_rewarded", "admob");
            }
        });
    }

    // 通用回调方法映射（覆盖 LevelPlay / IronSource / AppLovin / AdMob）
    private void hookRewardListenerClass(Class<?> cls, String sdk) {
        String key = sdk + ":" + cls.getName();
        if (!HOOKED_KEYS.add(key)) return;

        for (String m : new String[]{
                "onAdDisplayed", "onAdOpened", "onRewardedVideoAdOpened",
                "onInterstitialAdOpened", "onAdShowedFullScreenContent"
        }) {
            safeHookAll(cls, m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    emit("ad_shown", sdk);
                }
            });
        }

        for (String m : new String[]{
                "onAdRewarded", "onRewardedVideoAdRewarded", "onUserRewarded"
        }) {
            safeHookAll(cls, m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    emit("ad_rewarded", sdk);
                }
            });
        }

        for (String m : new String[]{
                "onAdClosed", "onAdHidden", "onRewardedVideoAdClosed",
                "onInterstitialAdClosed", "onAdDismissedFullScreenContent"
        }) {
            safeHookAll(cls, m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    emit("ad_closed", sdk);
                }
            });
        }

        for (String m : new String[]{
                "onAdDisplayFailed", "onAdShowFailed", "onRewardedVideoAdShowFailed",
                "onInterstitialAdShowFailed", "onAdFailedToShowFullScreenContent"
        }) {
            safeHookAll(cls, m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    emit("ad_failed", sdk);
                }
            });
        }
    }

    // 6. 兜底监听已知广告 Activity 的打开与销毁
    private void hookAdActivities(ClassLoader cl) {
        for (String actName : new String[]{
                "com.ironsource.sdk.controller.ControllerActivity",
                "com.unity3d.ads.adplayer.FullScreenWebViewDisplay"
        }) {
            Class<?> actCls = XposedHelpers.findClassIfExists(actName, cl);
            if (actCls == null) continue;
            safeHookAll(actCls, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    emit("ad_shown", actCls.getSimpleName());
                }
            });
            safeHookAll(actCls, "onDestroy", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.thisObject instanceof Activity && ((Activity) param.thisObject).isFinishing()) {
                        emit("ad_closed", actCls.getSimpleName());
                    }
                }
            });
        }
    }

    private static void safeHookAll(Class<?> cls, String methodName, XC_MethodHook hook) {
        try {
            XposedBridge.hookAllMethods(cls, methodName, hook);
        } catch (Throwable ignored) {
        }
    }
}