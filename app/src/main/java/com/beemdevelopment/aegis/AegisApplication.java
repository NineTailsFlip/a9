package com.beemdevelopment.aegis;

import com.beemdevelopment.aegis.nine.A9;

import dagger.hilt.android.HiltAndroidApp;
import io.github.ninetailsflip.update.SetupChoices;
import life.furrer.nine.core.Nine;

@HiltAndroidApp
public class AegisApplication extends AegisApplicationBase {
    @Override
    public void onCreate() {
        super.onCreate();
        // A9: the Nine suite's look, and the font and hint bar chosen in the phone's setup.
        Nine.INSTANCE.init(A9.INSTANCE.getApp());
        SetupChoices.INSTANCE.adopt(this);
    }
}
