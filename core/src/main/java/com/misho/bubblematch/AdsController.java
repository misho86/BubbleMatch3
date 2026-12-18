package com.misho.bubblematch;

public interface AdsController {
    void showInterstitialAfterLevel();
    void showRewardedForExtraMoves(Runnable onRewardEarned);
}
