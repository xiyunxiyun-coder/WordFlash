package com.xiyun.wordflash;

import android.webkit.JavascriptInterface;

/** 网页里 window.Android.finish() 就是「退出这个 app」。 */
public class WebBridge {

    private final MainActivity host;

    public WebBridge(MainActivity host) {
        this.host = host;
    }

    @JavascriptInterface
    public void finish() {
        host.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                host.finish();
            }
        });
    }
}
