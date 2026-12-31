package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.content.Intent;
import android.app.SearchManager;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.Bundle;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;

public class SplashActivity extends MotherActivity implements SplashView {
    private static final String TAG = SplashActivity.class.getSimpleName();
    private Intent mNewIntent;
    private SplashPresenter mPresenter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tv.updates.Updates.start(this);


        mNewIntent = normalizeVoice(getIntent());

        mPresenter = SplashPresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();

        //finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        mNewIntent = normalizeVoice(intent);

        mPresenter.onViewInitialized();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mPresenter.onViewDestroyed();
    }

    private static Intent normalizeVoice(Intent intent) {
        if (intent == null) return null;
        boolean central = "com.firetv.central.OPEN".equals(intent.getAction());
        boolean play = MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH.equals(intent.getAction())
                || (central && "play".equals(intent.getStringExtra("com.firetv.central.VERB")));
        if (!central && !play && !Intent.ACTION_SEARCH.equals(intent.getAction())) return intent;
        String query = intent.getStringExtra(SearchManager.QUERY);
        if (query == null) query = intent.getStringExtra(Intent.EXTRA_TEXT);
        if (query == null || query.trim().isEmpty()) {
            if (intent.getData() != null) return new Intent(intent).setAction(Intent.ACTION_VIEW);
            return new Intent(intent).setAction(Intent.ACTION_MAIN);
        }
        if (query.length() > 240) return new Intent(intent).setAction(Intent.ACTION_MAIN).setData(null);
        Uri target = new Uri.Builder().scheme("youtube").authority("search")
                .appendQueryParameter("query", query.trim())
                .appendQueryParameter("method", play ? "play" : "search")
                .appendQueryParameter("isVoice", "true").build();
        return new Intent(intent).setAction(Intent.ACTION_VIEW).setData(target);
    }

    @Override
    public Intent getNewIntent() {
        return mNewIntent;
    }

    @Override
    public void finishView() {
        try {
            finish();
        } catch (NullPointerException e) {
            // NullPointerException: Attempt to invoke virtual method 'void com.android.server.wm.DisplayContent.moveStack(com.android.server.wm.TaskStack, boolean)'
            e.printStackTrace();
        }
    }
}

