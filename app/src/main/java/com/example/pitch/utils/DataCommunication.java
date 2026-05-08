package com.example.pitch.utils;

public interface DataCommunication {
    // 连接设备
    void connect(String deviceAddress);
    // 断开连接
    void disconnect();
    // 读取实时数据
    void readRealTimeData();
    // 发送控制指令
    void sendCommand(String command);
    // 注册数据监听器
    void setDataListener(DataListener listener);
    // 获取连接状态
    boolean isConnected();
}