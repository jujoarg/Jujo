package es.jujo.studio;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

// Jujo Studio: la app muestra el editor (carpeta assets/www) en pantalla completa
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final int ELEGIR = 1;
    private WebView web;
    private ValueCallback<Uri[]> respuesta;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!HOST.equals(u.getHost())) return null;
                String ruta = u.getPath() == null ? "" : u.getPath().replaceFirst("^/", "");
                if (ruta.isEmpty()) ruta = "index.html";
                try {
                    InputStream in = getAssets().open("www/" + ruta);
                    Map<String, String> cab = new HashMap<>();
                    cab.put("Access-Control-Allow-Origin", "*");
                    cab.put("Cache-Control", "no-cache");
                    return new WebResourceResponse(tipo(ruta), null, 200, "OK", cab, in);
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) { }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (respuesta != null) respuesta.onReceiveValue(null);
                respuesta = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
                if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(Intent.createChooser(i, "Elige fotos"), ELEGIR);
                } catch (Exception e) {
                    respuesta = null;
                    return false;
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Puente(), "JujoApp");
        if (b != null) web.restoreState(b);
        else web.loadUrl("https://" + HOST + "/index.html");
    }

    private static String tipo(String r) {
        if (r.endsWith(".html")) return "text/html";
        if (r.endsWith(".js") || r.endsWith(".mjs")) return "text/javascript";
        if (r.endsWith(".wasm")) return "application/wasm";
        if (r.endsWith(".json")) return "application/json";
        if (r.endsWith(".css")) return "text/css";
        if (r.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != ELEGIR || respuesta == null) return;
        Uri[] uris = null;
        if (res == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                int n = data.getClipData().getItemCount();
                uris = new Uri[n];
                for (int i = 0; i < n; i++) uris[i] = data.getClipData().getItemAt(i).getUri();
            } else if (data.getData() != null) {
                uris = new Uri[]{data.getData()};
            }
        }
        respuesta.onReceiveValue(uris);
        respuesta = null;
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        web.saveState(b);
    }

    // guarda la imagen terminada en la Galería (Imágenes/Jujo) o el zip en Descargas/Jujo
    private class Puente {
        @JavascriptInterface
        public String guardar(String base64, String nombre, String mime) {
            try {
                byte[] datos = Base64.decode(base64, Base64.DEFAULT);
                boolean zip = nombre.endsWith(".zip");
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, nombre);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, zip ? "Download/Jujo" : "Pictures/Jujo");
                Uri col = zip ? MediaStore.Downloads.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                Uri u = getContentResolver().insert(col, cv);
                if (u == null) return "error";
                try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(datos); }
                return "ok";
            } catch (Exception e) {
                return "error";
            }
        }
    }
}
