package com.misho.bubblematch.android;

import android.os.Bundle;
import android.view.View;
import android.widget.RelativeLayout;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;
import com.misho.bubblematch.AdsController;
import com.misho.bubblematch.BubbleMatchGame;

public class AndroidLauncher extends AndroidApplication {
    private AdView adView;
    private GameAdsManager adsManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AndroidApplicationConfiguration configuration = new AndroidApplicationConfiguration();
        configuration.useImmersiveMode = true;

        MobileAds.initialize(this, initializationStatus -> {});

        adsManager = new GameAdsManager(
                this,
                GameAdsManager.TEST_INTERSTITIAL_ID,
                GameAdsManager.TEST_REWARDED_ID
        );

        RelativeLayout layout = new RelativeLayout(this);

        BubbleMatchGame game = new BubbleMatchGame();
        game.setAdsController(new AdsController() {
            @Override
            public void showInterstitialAfterLevel() {
                runOnUiThread(() -> {
                    if (adsManager != null) {
                        adsManager.showInterstitial();
                    }
                });
            }

            @Override
            public void showRewardedForExtraMoves(Runnable onRewardEarned) {
                runOnUiThread(() -> {
                    if (adsManager != null) {
                        adsManager.showRewarded(rewardItem -> {
                            if (onRewardEarned != null) {
                                Gdx.app.postRunnable(onRewardEarned);
                            }
                        });
                    }
                });
            }
        });

        View gameView = initializeForView(game, configuration);
        layout.addView(gameView);

        adView = new AdView(this);
        adView.setAdSize(AdSize.BANNER);
        adView.setAdUnitId("ca-app-pub-3940256099942544/6300978111");

        RelativeLayout.LayoutParams adParams = new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
        );
        adParams.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        adParams.addRule(RelativeLayout.CENTER_HORIZONTAL);

        layout.addView(adView, adParams);

        AdRequest adRequest = new AdRequest.Builder().build();
        adView.loadAd(adRequest);

        setContentView(layout);
    }

    public GameAdsManager getAdsManager() {
        return adsManager;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adView != null) adView.resume();
    }

    @Override
    protected void onPause() {
        if (adView != null) adView.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (adView != null) adView.destroy();
        super.onDestroy();
    }
}
