package com.njexz.agent;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.webkit.DownloadListener;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int STORAGE_PERMISSION = 1001;
    private static final String ASSET_URL = "file:///android_asset/index.html";
    private static final String REPORT_NAME = "crash-latest.txt";

    private WebView webView;
    private String pendingUrl;
    private String pendingFileName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        installCrashLogger();
        try {
            File previous = reportFile();
            if (previous.exists()) {
                String old = readFile(previous);
                previous.delete();
                showMessage("Laporan error sebelumnya",
                        old + "\n\nTutup aplikasi ini lalu buka lagi.");
                return;
            }
            startWebView();
        } catch (Throwable t) {
            showError("onCreate", t);
        }
    }

    private void installCrashLogger() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable ex) {
                saveReport("thread " + thread.getName(), ex);
                if (previous != null) previous.uncaughtException(thread, ex);
            }
        });
    }

    private void startWebView() {
        webView = new WebView(this);
        webView.setBackgroundColor(0xFF07060D);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimeType, long contentLength) {
                try {
                    handleDownload(url, contentDisposition);
                } catch (Throwable t) {
                    saveReport("unduhan", t);
                    toast("Gagal memulai unduhan.");
                }
            }
        });

        setContentView(webView);
        webView.loadUrl(ASSET_URL);
    }

    private void handleDownload(String url, String contentDisposition) {
        String fileName = "NJEXZ_" + System.currentTimeMillis();
        if (contentDisposition != null && contentDisposition.contains("filename=")) {
            String part = contentDisposition.substring(contentDisposition.indexOf("filename=") + 9);
            part = part.replace("\"", "").replace(";", "").trim();
            if (!part.isEmpty()) fileName = part;
        } else {
            String last = Uri.parse(url).getLastPathSegment();
            if (last != null && !last.isEmpty()) fileName = last;
        }
        pendingUrl = url;
        pendingFileName = fileName;
        saveFile();
    }

    private void saveFile() {
        // Android 10 ke atas tidak memerlukan izin ini untuk folder Download.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE_PERMISSION);
            return;
        }
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(pendingUrl));
            request.setTitle(pendingFileName);
            request.setDescription("Diunduh lewat NJEXZ AGENT");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS + "/NJEXZ", pendingFileName);
            DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            manager.enqueue(request);
            toast("File disimpan ke Download/NJEXZ");
        } catch (Throwable t) {
            saveReport("simpan file", t);
            toast("Gagal menyimpan file.");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == STORAGE_PERMISSION && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            saveFile();
        } else if (requestCode == STORAGE_PERMISSION) {
            toast("Izin penyimpanan diperlukan untuk menyimpan file.");
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) webView.destroy();
        super.onDestroy();
    }

    // ---------- Penangkap error ----------

    private File reportFile() {
        File dir = getExternalFilesDir(null);
        if (dir == null) dir = getFilesDir();
        return new File(dir, REPORT_NAME);
    }

    private String saveReport(String where, Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        String report = "Waktu: " + time + "\nLokasi: " + where
                + "\nPerangkat: " + Build.MANUFACTURER + " " + Build.MODEL
                + "\nAndroid: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n\n"
                + sw.toString();
        try {
            FileOutputStream out = new FileOutputStream(reportFile());
            out.write(report.getBytes("UTF-8"));
            out.close();
        } catch (Throwable ignored) {
            // Tidak ada yang bisa dilakukan jika penulisan gagal.
        }
        return report;
    }

    private void showError(String where, Throwable t) {
        String report = saveReport(where, t);
        showMessage("NJEXZ AGENT gagal dibuka", report);
    }

    private void showMessage(String title, String text) {
        try {
            ScrollView scroll = new ScrollView(this);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(0xFF07060D);
            int pad = dp(20);
            box.setPadding(pad, dp(48), pad, pad);

            TextView titleView = new TextView(this);
            titleView.setText(title);
            titleView.setTextColor(0xFFFFFFFF);
            titleView.setTextSize(20);
            titleView.setGravity(Gravity.START);

            TextView body = new TextView(this);
            body.setText(text);
            body.setTextColor(0xFFFFC2CF);
            body.setTextSize(12);
            body.setTextIsSelectable(true);
            body.setPadding(0, dp(16), 0, 0);

            box.addView(titleView);
            box.addView(body);
            scroll.addView(box);
            setContentView(scroll);
        } catch (Throwable inner) {
            toast("Error: " + inner);
        }
    }

    private String readFile(File f) {
        try {
            InputStream in = new FileInputStream(f);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            in.close();
            return out.toString("UTF-8");
        } catch (Throwable t) {
            return "Gagal membaca laporan: " + t;
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void toast(String msg) {
        try {
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
            // Abaikan jika Toast gagal tampil.
        }
    }
}
