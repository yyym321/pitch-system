package com.example.pitch.utils;

import com.example.pitch.pojo.RealTimeData;

public interface DataListener {
    void onDataReceived(RealTimeData data);
    void onConnectionStatusChanged(boolean connected);
    void onError(String errorMessage);
}