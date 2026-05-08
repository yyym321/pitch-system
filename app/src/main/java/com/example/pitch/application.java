package com.example.pitch;

import android.app.Application;
import android.content.Context;

import cn.wch.uartlib.WCHUARTManager;
import cn.wch.uartlib.chip.type.ChipType2;

public class application extends Application {
    private static Application application;
    @Override
    public void onCreate() {
        super.onCreate();
        application = this;
        WCHUARTManager.getInstance().init(this);
        WCHUARTManager.setDebug(true);

        WCHUARTManager.addNewHardwareAndChipType(0x1a89, 0x55D8, ChipType2.CHIP_CH9101UH);
    }

    public static Context getContext() {
        return application;
    }
}
