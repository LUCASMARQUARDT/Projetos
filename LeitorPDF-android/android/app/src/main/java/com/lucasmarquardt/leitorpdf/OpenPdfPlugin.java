package com.lucasmarquardt.leitorpdf;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Recebe o PDF enviado pelo Android (abrir com / compartilhar), copia para o cache do app
 * e avisa a página web, que carrega o arquivo pelo caminho devolvido.
 */
@CapacitorPlugin(name = "OpenPdf")
public class OpenPdfPlugin extends Plugin {
    private static OpenPdfPlugin instance;
    private static JSObject pending;
    private static long counter = 0;

    @Override
    public void load() {
        instance = this;
    }

    @PluginMethod
    public void getPending(PluginCall call) {
        JSObject r = pending != null ? pending : new JSObject();
        pending = null;
        call.resolve(r);
    }

    /** Chamado pela MainActivity com a intent que abriu o app. */
    public static void handle(final Context ctx, final Intent intent) {
        if (intent == null) return;
        Uri uri = null;
        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action)) {
            uri = intent.getData();
        } else if (Intent.ACTION_SEND.equals(action)) {
            uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        }
        if (uri == null) return;
        final Uri src = uri;
        intent.setAction(Intent.ACTION_MAIN); // não reprocessar ao girar a tela
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    long id = ++counter;
                    String mime = intent.getType();
                    if (mime == null || mime.equals("*/*")) mime = ctx.getContentResolver().getType(src);
                    if (mime == null) mime = "application/pdf";
                    String name = displayName(ctx, src, mime);
                    File dir = new File(ctx.getCacheDir(), "incoming");
                    if (dir.exists()) {
                        File[] old = dir.listFiles();
                        if (old != null) for (File f : old) f.delete();
                    }
                    dir.mkdirs();
                    File out = new File(dir, "pdf-" + System.currentTimeMillis() + "-" + id + ".pdf");
                    InputStream in = ctx.getContentResolver().openInputStream(src);
                    if (in == null) return;
                    OutputStream os = new FileOutputStream(out);
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    os.close();
                    in.close();
                    JSObject r = new JSObject();
                    r.put("path", out.getAbsolutePath());
                    r.put("name", name);
                    r.put("type", mime);
                    r.put("id", id);
                    pending = r;
                    if (instance != null) instance.notifyListeners("pdfOpened", r, true);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }

    private static String displayName(Context ctx, Uri uri, String mime) {
        String name = null;
        if ("content".equals(uri.getScheme())) {
            Cursor c = null;
            try {
                c = ctx.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
                if (c != null && c.moveToFirst()) name = c.getString(0);
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.close();
            }
        }
        if (name == null) name = uri.getLastPathSegment();
        if (name == null || name.isEmpty()) name = "documento";
        if (!name.contains(".")) {
            if (mime.startsWith("image/")) {
                String sub = mime.substring(6);
                name = name + "." + (sub.equals("jpeg") ? "jpg" : sub);
            } else {
                name = name + ".pdf";
            }
        }
        return name;
    }
}
