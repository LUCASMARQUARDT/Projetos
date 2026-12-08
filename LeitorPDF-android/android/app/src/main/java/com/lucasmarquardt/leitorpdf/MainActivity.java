package com.lucasmarquardt.leitorpdf;

import android.content.Intent;
import android.os.Bundle;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(OpenPdfPlugin.class);
        super.onCreate(savedInstanceState);
        OpenPdfPlugin.handle(this, getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        OpenPdfPlugin.handle(this, intent);
    }
}
