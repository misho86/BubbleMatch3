package com.misho.bubblematch.android;

import android.app.Activity;
import androidx.annotation.NonNull;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.OnUserEarnedRewardListener;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

public class GameAdsManager {
    public static final String TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712";
    public static final String TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917";

    private final Activity activity;
    private final String interstitialAdUnitId;
    private final String rewardedAdUnitId;

    private InterstitialAd interstitialAd;
    private RewardedAd rewardedAd;

    public GameAdsManager(Activity activity, String interstitialAdUnitId, String rewardedAdUnitId) {
        this.activity = activity;
        this.interstitialAdUnitId = interstitialAdUnitId;
        this.rewardedAdUnitId = rewardedAdUnitId;
        loadInterstitial();
        loadRewarded();
    }

    public void loadInterstitial() {
        AdRequest request = new AdRequest.Builder().build();
        InterstitialAd.load(activity, interstitialAdUnitId, request, new InterstitialAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull InterstitialAd ad) {
                interstitialAd = ad;
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError error) {
                interstitialAd = null;
            }
        });
    }

    public void loadRewarded() {
        AdRequest request = new AdRequest.Builder().build();
        RewardedAd.load(activity, rewardedAdUnitId, request, new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                rewardedAd = ad;
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError error) {
                rewardedAd = null;
            }
        });
    }

    public void showInterstitial() {
        if (interstitialAd != null) {
            interstitialAd.show(activity);
            interstitialAd = null;
            loadInterstitial();
        }
    }

    public void showRewarded(OnUserEarnedRewardListener listener) {
        if (rewardedAd != null) {
            rewardedAd.show(activity, listener);
            rewardedAd = null;
            loadRewarded();
        }
    }
}
