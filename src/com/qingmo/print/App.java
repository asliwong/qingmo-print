package com.qingmo.print;

import android.app.Application;
import java.io.File;

public class App extends Application {
    private static App sInstance;

    public static App get() { return sInstance; }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
    }

    public File docsDir() {
        File d = new File(getFilesDir(), "docs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public File cacheDir2() {
        File d = new File(getCacheDir(), "work");
        if (!d.exists()) d.mkdirs();
        return d;
    }
}
