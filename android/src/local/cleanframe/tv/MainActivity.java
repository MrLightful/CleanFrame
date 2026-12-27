package local.cleanframe.tv;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLConnection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final String ALTIBOX_PACKAGE = "no.altibox.stb";
    private static final String ASSET_HOST = "appassets.androidplatform.net";
    private static final String APP_URL = "https://" + ASSET_HOST + "/index.html";
    private static final String CSP = "default-src 'none'; script-src 'self'; "
        + "style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'";
    private WebView view;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        view = new WebView(this);
        view.setBackgroundColor(Color.rgb(22, 25, 29));
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.getSettings().setUseWideViewPort(true);
        view.getSettings().setTextZoom(100);
        view.setWebViewClient(new LocalAssets());
        view.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    Log.e("CleanFrame", message.sourceId() + ":" + message.lineNumber()
                        + " " + message.message());
                }
                return true;
            }
        });
        view.addJavascriptInterface(new TvBridge(), "CleanFrameAndroid");
        setContentView(view);
        view.requestFocus();
        view.loadUrl(APP_URL);
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = browserKey(event.getKeyCode());
        if (view == null || code == 0) return super.dispatchKeyEvent(event);
        if (event.getAction() == KeyEvent.ACTION_DOWN || event.getAction() == KeyEvent.ACTION_UP) {
            String type = event.getAction() == KeyEvent.ACTION_DOWN ? "keydown" : "keyup";
            view.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('" + type
                + "', {keyCode:" + code + ",repeat:" + (event.getRepeatCount() > 0) + "}))", null);
        }
        return true;
    }

    private static int browserKey(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return 37;
            case KeyEvent.KEYCODE_DPAD_UP: return 38;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return 39;
            case KeyEvent.KEYCODE_DPAD_DOWN: return 40;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER: return 13;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE: return 27;
            default: return 0;
        }
    }

    @Override
    protected void onDestroy() {
        view.removeJavascriptInterface("CleanFrameAndroid");
        setContentView(new View(this));
        view.destroy();
        super.onDestroy();
    }

    private static Intent tvLauncherIntent() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
    }

    private boolean isDefaultHome() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            ResolveInfo home = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
            return home != null && getPackageName().equals(home.activityInfo.packageName);
        }
        RoleManager roles = getSystemService(RoleManager.class);
        return roles != null && roles.isRoleHeld(RoleManager.ROLE_HOME);
    }

    private Intent altiboxIntent() {
        return getPackageManager().getLeanbackLaunchIntentForPackage(ALTIBOX_PACKAGE);
    }

    public final class TvBridge {
        @JavascriptInterface
        public String apps() {
            PackageManager manager = getPackageManager();
            Set<String> seen = new HashSet<>();
            seen.add(getPackageName());
            JSONArray result = new JSONArray();
            for (ResolveInfo info : manager.queryIntentActivities(tvLauncherIntent(), 0)) {
                String id = info.activityInfo.packageName;
                if (!seen.add(id)) continue;
                JSONObject entry = new JSONObject();
                try {
                    entry.put("appId", id);
                    entry.put("name", manager.getApplicationLabel(info.activityInfo.applicationInfo).toString());
                } catch (org.json.JSONException error) {
                    throw new IllegalStateException("Could not encode app", error);
                }
                result.put(entry);
            }
            return result.toString();
        }

        @JavascriptInterface
        public String launch(String id) {
            if (getPackageName().equals(id)) return "This app cannot be opened from CleanFrame.";
            Intent intent = getPackageManager().getLeanbackLaunchIntentForPackage(id);
            if (intent == null) return "This app is not installed on the Altibox.";
            try {
                startActivity(intent);
                return "";
            } catch (ActivityNotFoundException | SecurityException error) {
                return "The Altibox could not open this app.";
            }
        }

        @JavascriptInterface
        public String homeLabel() {
            if (!isDefaultHome()) return "Close CleanFrame";
            return altiboxIntent() == null ? "Home app settings" : "Open Altibox";
        }

        @JavascriptInterface
        public String leave() {
            if (!isDefaultHome()) {
                runOnUiThread(MainActivity.this::finish);
                return "";
            }
            Intent altibox = altiboxIntent();
            try {
                startActivity(altibox != null ? altibox : new Intent(Settings.ACTION_HOME_SETTINGS));
                return "";
            } catch (ActivityNotFoundException | SecurityException error) {
                return "The other Home screen could not open.";
            }
        }
    }

    private final class LocalAssets extends WebViewClient {
        private final CatalogArtwork artwork = new CatalogArtwork(getPackageManager());

        @Override
        public boolean shouldOverrideUrlLoading(WebView webView, WebResourceRequest request) {
            return true;
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView webView, WebResourceRequest request) {
            Uri url = request.getUrl();
            String path = url.getPath();
            if (!"GET".equals(request.getMethod()) || !"https".equals(url.getScheme())
                || !ASSET_HOST.equals(url.getEncodedAuthority()) || path == null
                || !path.matches("/[A-Za-z0-9_./-]+") || path.contains("..")) {
                return missing();
            }
            String prefix = "/android-app-artwork/";
            if (path.startsWith(prefix) && path.endsWith(".png")) {
                String id = path.substring(prefix.length(), path.length() - 4);
                if (!id.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+") || id.equals(getPackageName())) return missing();
                byte[] png = artwork.forPackage(id);
                return png == null ? missing() : new WebResourceResponse("image/png", null, 200, "OK",
                    Collections.singletonMap("Cache-Control", "no-store"), new ByteArrayInputStream(png));
            }
            String file = path.substring(1);
            String mime = URLConnection.guessContentTypeFromName(file);
            if (file.endsWith(".js")) mime = "text/javascript";
            if (file.endsWith(".woff2")) mime = "font/woff2";
            if (file.endsWith(".ttf")) mime = "font/ttf";
            if (file.endsWith(".svg")) mime = "image/svg+xml";
            try {
                return new WebResourceResponse(mime, null, 200, "OK",
                    Collections.singletonMap("Content-Security-Policy", CSP),
                    getAssets().open("web/" + file));
            } catch (IOException error) {
                return missing();
            }
        }

        private WebResourceResponse missing() {
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
        }
    }
}
