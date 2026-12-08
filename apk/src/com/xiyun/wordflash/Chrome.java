package com.xiyun.wordflash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebView;

/** 让网页里的 alert / confirm 能在 app 里弹出来（默认 WebView 会吞掉）。 */
public class Chrome extends WebChromeClient {

    private final Activity host;

    public Chrome(Activity host) {
        this.host = host;
    }

    private AlertDialog.Builder box() {
        return new AlertDialog.Builder(host).setPositiveButton("好", null);
    }

    @Override
    public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
        box().setTitle("汐匀背单词").setMessage(message)
             .setOnDismissListener(new DialogInterface.OnDismissListener() {
                 @Override public void onDismiss(DialogInterface d) { result.confirm(); }
             })
             .show();
        return true;
    }

    @Override
    public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
        new AlertDialog.Builder(host)
            .setTitle("汐匀背单词").setMessage(message)
            .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { result.confirm(); }
            })
            .setNegativeButton("取消", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { result.cancel(); }
            })
            .setOnCancelListener(new DialogInterface.OnCancelListener() {
                @Override public void onCancel(DialogInterface d) { result.cancel(); }
            })
            .show();
        return true;
    }
}
