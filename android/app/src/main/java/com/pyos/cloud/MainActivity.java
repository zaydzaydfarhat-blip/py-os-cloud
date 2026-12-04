package com.pyos.cloud;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.DocumentsContract;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import android.util.Base64;

public class MainActivity extends Activity {
    private static final int REQUEST_BACKUP_FOLDER = 2101;
    private static final int REQUEST_IMPORT_BACKUP = 2102;
    private static final String EXPORT_FOLDER_NAME = "exports for py os cloud";
    private static final String BACKUP_MIME = "application/json";
    private WebView webView;
    private String pendingBackupJson;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(12, 20, 34));
        getWindow().setNavigationBarColor(Color.rgb(10, 19, 34));

        if (!Python.isStarted()) Python.start(new AndroidPlatform(this));
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(16, 24, 39));
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);

        webView.addJavascriptInterface(new PyOSPythonBridge(), "PyOSNative");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    public class PyOSPythonBridge {
        @JavascriptInterface
        public String ask(String message) {
            try {
                return Python.getInstance().getModule("offline_ai").callAttr("reply", message).toString();
            } catch (Exception error) {
                return "PY-OS AI Python error: " + error.getMessage();
            }
        }

        @JavascriptInterface
        public void saveBackup(String json) {
            if (json == null || json.isEmpty()) {
                showBackupError("There is no backup data to export.");
                return;
            }
            pendingBackupJson = json;
            runOnUiThread(() -> {
                try {
                    // Always let the user choose the destination for every export.
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                    startActivityForResult(intent, REQUEST_BACKUP_FOLDER);
                } catch (Exception error) {
                    pendingBackupJson = null;
                    showBackupError(error.getMessage());
                }
            });
        }

        @JavascriptInterface
        public void pickBackup() {
            runOnUiThread(() -> {
                try {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivityForResult(intent, REQUEST_IMPORT_BACKUP);
                } catch (Exception error) {
                    showBackupError(error.getMessage());
                }
            });
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            pendingBackupJson = null;
            if (requestCode == REQUEST_BACKUP_FOLDER) {
                showBackupError("Export cancelled. You can press Export again.");
            }
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQUEST_BACKUP_FOLDER) {
            try {
                int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                getContentResolver().takePersistableUriPermission(uri, flags);
                // A newly selected destination may be different, so discard the old subfolder URI.
                getPreferences(MODE_PRIVATE).edit()
                        .putString("backup_tree_uri", uri.toString())
                        .remove("backup_folder_uri")
                        .apply();
                saveBackupToFolder(uri);
            } catch (Exception error) {
                showBackupError(error.getMessage());
            }
        } else if (requestCode == REQUEST_IMPORT_BACKUP) {
            try {
                // The selected document is read immediately, so a persistent grant is unnecessary.
                importBackupFromUri(uri);
            } catch (Exception error) {
                showBackupError(error.getMessage());
            }
        }
    }

    private void saveBackupToFolder(Uri treeUri) {
        String json = pendingBackupJson;
        pendingBackupJson = null;
        if (json == null) return;
        try {
            String rootId = DocumentsContract.getTreeDocumentId(treeUri);
            Uri rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId);
            String cachedFolder = getPreferences(MODE_PRIVATE).getString("backup_folder_uri", null);
            Uri folderUri = cachedFolder == null ? null : Uri.parse(cachedFolder);

            // Reuse the exact folder URI after the first export instead of relying on
            // a provider's child-folder search behaving consistently on every tap.
            if (folderUri == null) {
                folderUri = findChildFolder(treeUri, rootId, EXPORT_FOLDER_NAME);
            }
            if (folderUri == null) {
                folderUri = DocumentsContract.createDocument(
                        getContentResolver(), rootUri, DocumentsContract.Document.MIME_TYPE_DIR,
                        EXPORT_FOLDER_NAME);
            }
            if (folderUri == null) throw new IllegalStateException("Could not create the export folder.");
            getPreferences(MODE_PRIVATE).edit().putString("backup_folder_uri", folderUri.toString()).apply();

            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(new Date());
            String uniqueName = "py-os-backup-" + stamp + "-" +
                    UUID.randomUUID().toString().substring(0, 8) + ".pyos";
            Uri fileUri = DocumentsContract.createDocument(
                    getContentResolver(), folderUri, BACKUP_MIME, uniqueName);
            if (fileUri == null) throw new IllegalStateException("Could not create the backup file.");
            try (OutputStream output = getContentResolver().openOutputStream(fileUri, "w")) {
                if (output == null) throw new IllegalStateException("Could not open the backup file.");
                output.write(json.getBytes(StandardCharsets.UTF_8));
                output.flush();
            }
            runOnUiThread(() -> {
                if (webView != null) webView.evaluateJavascript(
                        "window.onNativeBackupSaved && window.onNativeBackupSaved()", null);
            });
        } catch (Exception error) {
            // If Android's folder permission or cached folder URI became invalid,
            // forget it so the next Export tap can ask the user to choose a folder again.
            getPreferences(MODE_PRIVATE).edit()
                    .remove("backup_folder_uri")
                    .remove("backup_tree_uri")
                    .apply();
            showBackupError("Export failed: " + error.getMessage()
                    + ". Tap Export again and choose the folder.");
        }
    }

    private Uri findChildFolder(Uri treeUri, String parentId, String folderName) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
        String[] columns = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };
        try (Cursor cursor = getContentResolver().query(children, columns, null, null, null)) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String name = cursor.getString(1);
                    String mime = cursor.getString(2);
                    if (folderName.equals(name)
                            && DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                        return DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0));
                    }
                }
            }
        }
        return null;
    }

    private void importBackupFromUri(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Could not open the selected backup.");
            byte[] buffer = new byte[8192];
            int count;
            int total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > 20 * 1024 * 1024) throw new IllegalStateException("Backup is larger than 20 MB.");
                output.write(buffer, 0, count);
            }
            String encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
            String script = "window.onNativeBackupImported && window.onNativeBackupImported("
                    + JSONObject.quote(encoded) + ")";
            runOnUiThread(() -> {
                if (webView != null) webView.evaluateJavascript(script, null);
            });
        } catch (Exception error) {
            showBackupError(error.getMessage());
        }
    }

    private void showBackupError(String message) {
        String safe = JSONObject.quote(message == null ? "Unknown storage error" : message);
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(
                    "window.onNativeBackupError && window.onNativeBackupError(" + safe + ")", null);
        });
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (webView != null) {
            webView.loadUrl("about:blank");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
