package com.example.pitch.pojo;

import java.util.ArrayList;
import java.util.List;

public class RealTimeData {
    private float backupVoltage;     // 后备电源电压
    private float temperature;       // 温度
    private boolean canConnected;    // CAN连接状态
    // 桨叶数据
    private List<BladeData> blades = new ArrayList<>();
    // 安全状态
    private String safetyWarning;
    private boolean interlockActive;
    // BladeData内部类
    public static class BladeData {
        private int angle = 0;                    // 当前角度（0-90度）
        private String bladeStatus = "正常";      // 桨叶状态
        private String sensorStatus = "正常";     // 传感器状态
        private int motorCurrent = 0;             // 电机电流
        private int speed = 0;                    // 转速
        public BladeData() {}
        public BladeData(int angle, String bladeStatus, String sensorStatus) {
            this.angle = angle;
            this.bladeStatus = bladeStatus;
            this.sensorStatus = sensorStatus;
        }
        public int getAngle() { return angle; }
        public void setAngle(int angle) { this.angle = angle; }
        public String getBladeStatus() { return bladeStatus; }
        public void setBladeStatus(String bladeStatus) { this.bladeStatus = bladeStatus; }
        public String getSensorStatus() { return sensorStatus; }
        public void setSensorStatus(String sensorStatus) { this.sensorStatus = sensorStatus; }
        public int getMotorCurrent() { return motorCurrent; }
        public void setMotorCurrent(int motorCurrent) { this.motorCurrent = motorCurrent; }
        public int getSpeed() { return speed; }
        public void setSpeed(int speed) { this.speed = speed; }
    }

    // 构造函数
    public RealTimeData() {
        // 初始化3个桨叶数据
        for (int i = 0; i < 3; i++) {
            blades.add(new BladeData());
        }
    }
    // Getter和Setter
    public float getBackupVoltage() { return backupVoltage; }
    public void setBackupVoltage(float backupVoltage) { this.backupVoltage = backupVoltage; }

    public float getTemperature() { return temperature; }
    public void setTemperature(float temperature) { this.temperature = temperature; }

    public boolean isCanConnected() { return canConnected; }
    public void setCanConnected(boolean canConnected) { this.canConnected = canConnected; }

    public List<BladeData> getBlades() { return blades; }
    public void setBlades(List<BladeData> blades) { this.blades = blades; }

    public String getSafetyWarning() { return safetyWarning; }
    public void setSafetyWarning(String safetyWarning) { this.safetyWarning = safetyWarning; }

    public boolean isInterlockActive() { return interlockActive; }
    public void setInterlockActive(boolean interlockActive) { this.interlockActive = interlockActive; }
}