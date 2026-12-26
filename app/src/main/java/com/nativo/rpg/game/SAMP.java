package com.nativo.rpg.game;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Toast;

import com.joom.paranoid.Obfuscate;
import com.rockstargames.gtasa.GTASA;

import java.io.File;
import java.util.Objects;

import com.nativo.rpg.game.ui.UI;
import com.nativo.rpg.br.utils.SignatureChecker;

@Obfuscate
public class SAMP extends GTASA {
    private static final String TAG = "SAMP";

    public UI ui;

    private native void initializeSAMP(UI ui, String gameDir, boolean isOffline);

    // Manda o AssetManager pro C++, uma vez, pra ele conseguir ler os
    // icones do HUD que ficam dentro do proprio APK (nao baixados).
    private native void setAssetManager(android.content.res.AssetManager assetManager);

    private native boolean multiTouchEvent4Ex(int action, int count, int x0, int y0, int x1, int y1, int x2, int y2, int x3, int y3);

    private void loadLibraries() {
        Log.i(TAG, "**** Loading libraries");

        // check if arch is arm32 and load ImmEmulatorJ
        String abi = Build.CPU_ABI;
        boolean is_64 = abi.equals("arm64-v8a");
        Log.i(TAG, "ABI: " + abi);

        if (!is_64) {
            System.loadLibrary("ImmEmulatorJ");
        }

        System.loadLibrary("GTASA");
        Log.i(TAG, "Native library GTASA loaded");
        System.loadLibrary("Alyn_SAMPMOBILE");
        Log.i(TAG, "Native library Alyn_SAMPMOBILE loaded");

/*
        // new version
        if (getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getInt("game_version", 0) == 0) {
            System.loadLibrary("GTASA");
            System.loadLibrary("Alyn_SAMPMOBILE");
        }
        // old version
        else if (getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getInt("game_version", 0) == 1 && !is_64) {
            System.loadLibrary("GTASA");
            System.loadLibrary("Alyn_SAMPMOBILE");

            if (getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getBoolean("cleo_scripts", false)) {
                try {
                    System.loadLibrary("CLEO");
                } catch (ExceptionInInitializerError | UnsatisfiedLinkError e) {
                    Log.e(TAG, Objects.requireNonNull(e.getMessage()));
                }
            }

            if (getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getBoolean("aml_scripts", false)) {
                try {
                    System.loadLibrary("AML");
                } catch (ExceptionInInitializerError | UnsatisfiedLinkError e) {
                    Log.e(TAG, Objects.requireNonNull(e.getMessage()));
                }
            }

            if (getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getBoolean("monet_scripts", false)) {
                try {
                    System.loadLibrary("monetloader");
                } catch (ExceptionInInitializerError | UnsatisfiedLinkError e) {
                    Log.e(TAG, Objects.requireNonNull(e.getMessage()));
                }
            }
        }
        */
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Log.i(TAG, "**** onCreate");

        if (!Objects.equals(getIntent().getStringExtra("extra_check"), "nativorpg1337")) {
            Log.e(TAG, "Not joined from launcher!");
            finish();
            return;
        }

        Log.i(TAG, "Stage 1: validating launcher intent");
        try {
            loadLibraries();
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "Stage 2 FAILED: native library loading", e);
            Toast.makeText(this, "Falha ao carregar os arquivos do jogo. Envie o registro de erro ao suporte.", Toast.LENGTH_LONG).show();
            finish();
            return;
        } catch (RuntimeException e) {
            Log.e(TAG, "Stage 2 FAILED: unexpected library initialization error", e);
            Toast.makeText(this, "Erro ao iniciar o jogo. Envie o registro de erro ao suporte.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        Log.i(TAG, "Stage 2 complete: native libraries loaded");
        super.onCreate(savedInstanceState);
        Log.i(TAG, "Stage 3 complete: GTASA activity created");
        Toast.makeText(this, "SA-MP Mobile Started", Toast.LENGTH_LONG).show();

        // delete MINFO.BIN and CINFO.BIN if they exist
        File externalDir = getExternalFilesDir(null);
        if (externalDir == null) {
            Log.e(TAG, "Stage 4 FAILED: app external files directory is unavailable");
            Toast.makeText(this, "Não foi possível acessar os arquivos do jogo.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        File minfo = new File(externalDir, "MINFO.BIN");
        File cinfo = new File(externalDir, "CINFO.BIN");

        if (minfo.exists()) {
            Log.i(TAG, "Deleting MINFO.BIN");
            minfo.delete();
        }

        if (cinfo.exists()) {
            Log.i(TAG, "Deleting CINFO.BIN");
            cinfo.delete();
        }

        Log.i(TAG, "Stage 4: creating game interface");
        ui = new UI(this);
        ui.initializeUI();
        Log.i(TAG, "Stage 4 complete: game interface initialized");

        /*
         * Do not abort the game when the APK is signed with a different key.
         * Every locally rebuilt APK has a different certificate from the
         * original release, which used to make the activity finish immediately
         * after the native libraries were loaded.
         */
        if (!SignatureChecker.isSignatureValid(this, getPackageName())) {
            Log.w(TAG, "APK signature differs from the original release; continuing with this build.");
        } else {
            Log.i(TAG, "Original release signature detected.");
        }

        String gameDir = externalDir.getAbsolutePath().concat("/");
        Log.i(TAG, "Stage 5: preparing native game initialization");
        Log.i(TAG, "Game directory is available");
        try {
            setAssetManager(getAssets());
            Log.i(TAG, "Stage 5a complete: AssetManager passed to native code");
            initializeSAMP(ui, gameDir, getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getBoolean("offline_mode", false));
            Log.i(TAG, "Stage 5b complete: initializeSAMP returned");
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "Stage 5 FAILED: missing native method/library", e);
            Toast.makeText(this, "Falha na inicialização do motor do jogo. Envie o registro de erro ao suporte.", Toast.LENGTH_LONG).show();
            finish();
            return;
        } catch (RuntimeException e) {
            Log.e(TAG, "Stage 5 FAILED: Java error during game initialization", e);
            Toast.makeText(this, "Erro durante a inicialização do jogo. Envie o registro de erro ao suporte.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // fullscreen
        if (getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getBoolean("fullscreen", false)) {
            if (Build.VERSION.SDK_INT >= 30) {
                getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            } else if (Build.VERSION.SDK_INT >= 28) {
                getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (ui != null) {
            ui.onBackPressed();
        }
        super.onBackPressed();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (ui != null) {
            ui.onTouchEvent(event);
        }

        int x1 = 0, y1 = 0, x2 = 0, y2 = 0, x3 = 0, y3 = 0, x4 = 0, y4 = 0;
        int numEvents = event.getPointerCount();

        for (int i = 0; i < numEvents; i++) {
            int pointerId = event.getPointerId(i);

            if (pointerId == 0) {
                x1 = (int) event.getX(i);
                y1 = (int) event.getY(i);
            } else if (pointerId == 1) {
                x2 = (int) event.getX(i);
                y2 = (int) event.getY(i);
            } else if (pointerId == 2) {
                x3 = (int) event.getX(i);
                y3 = (int) event.getY(i);
            } else if (pointerId == 3) {
                x4 = (int) event.getX(i);
                y4 = (int) event.getY(i);
            }
        }

        int pointerId = event.getPointerId(event.getActionIndex());
        int action = event.getActionMasked();

        try {
            multiTouchEvent4Ex(action, pointerId, x1, y1, x2, y2, x3, y3, x4, y4);
        } catch (UnsatisfiedLinkError e) {
            e.printStackTrace();
        }
        return super.onTouchEvent(event);
    }

/*
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (getSharedPreferences("samp_settings", Context.MODE_PRIVATE).getInt("game_version", 0) == 0) {
            if (ui != null) {
                ui.onTouchEvent(event);
            }

            int x1 = 0, y1 = 0, x2 = 0, y2 = 0, x3 = 0, y3 = 0, x4 = 0, y4 = 0;
            int numEvents = event.getPointerCount();

            for (int i = 0; i < numEvents; i++) {
                int pointerId = event.getPointerId(i);

                if (pointerId == 0) {
                    x1 = (int) event.getX(i);
                    y1 = (int) event.getY(i);
                } else if (pointerId == 1) {
                    x2 = (int) event.getX(i);
                    y2 = (int) event.getY(i);
                } else if (pointerId == 2) {
                    x3 = (int) event.getX(i);
                    y3 = (int) event.getY(i);
                } else if (pointerId == 3) {
                    x4 = (int) event.getX(i);
                    y4 = (int) event.getY(i);
                }
            }

            int pointerId = event.getPointerId(event.getActionIndex());
            int action = event.getActionMasked();

            try {
                multiTouchEvent4Ex(action, pointerId, x1, y1, x2, y2, x3, y3, x4, y4);
            } catch (UnsatisfiedLinkError e) {
                e.printStackTrace();
            }
            return super.onTouchEvent(event);
        }
        // arz version
        else {
            int pointerCount = event.getPointerCount();
            int i = 0;
            int i2 = 0;
            int i3 = 0;
            int i4 = 0;
            int i5 = 0;
            int i6 = 0;
            int i7 = 0;
            int i8 = 0;
            for (int i9 = 0; i9 < pointerCount; i9++) {
                int pointerId = event.getPointerId(i9);
                if (pointerId == 0) {
                    i = (int) event.getX(i9);
                    i2 = (int) event.getY(i9);
                } else if (pointerId == 1) {
                    i3 = (int) event.getX(i9);
                    i4 = (int) event.getY(i9);
                } else if (pointerId == 2) {
                    i5 = (int) event.getX(i9);
                    i6 = (int) event.getY(i9);
                } else if (pointerId == 3) {
                    i7 = (int) event.getX(i9);
                    i8 = (int) event.getY(i9);
                }
            }
            multiTouchEvent4(event.getActionMasked(), event.getPointerId(event.getActionIndex()), i, i2, i3, i4, i5, i6, i7, i8, event);
            return true;
        }
    }
*/

    @Override
    public void onStart() {
        Log.i(TAG, "**** onStart");
        super.onStart();
    }

    @Override
    public void onRestart() {
        Log.i(TAG, "**** onRestart");
        super.onRestart();
    }

    @Override
    public void onResume() {
        Log.i(TAG, "**** onResume");
        super.onResume();

        if (ui != null) {
            ui.onResumeEvent();
        }
    }

    @Override
    public void onPause() {
        Log.i(TAG, "**** onPause");
        super.onPause();
    }

    @Override
    public void onStop() {
        Log.i(TAG, "**** onStop");
        super.onStop();
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "**** onDestroy");
        super.onDestroy();
    }
}
