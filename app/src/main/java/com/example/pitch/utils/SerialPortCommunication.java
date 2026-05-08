package com.example.pitch.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.example.pitch.pojo.RealTimeData;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

public class SerialPortCommunication implements DataCommunication {
    private DataListener dataListener;
    private Handler handler;
    private boolean isConnected = false;
    private UartHelper myUart;
    private Context context;
    private int slaveAddress = 1;  // Modbus从站地址
    private static final int RESPONSE_TIMEOUT = 1000; // 响应超时时间
    private boolean hasShownReadError = false;  // 是否已经显示过读取数据失败的错误
    private static final long ERROR_RESET_TIME = 5000; // 5秒后重置错误标志，允许再次提示
    public SerialPortCommunication(Context context) {
        this.context = context;
        this.handler = new Handler(Looper.getMainLooper());
        this.myUart = new UartHelper();
    }
    @Override
    public void connect(String deviceAddress) {
        // 解析设备地址"/dev/ttyS1:115200:8:1:0"
        String[] params = deviceAddress.split(":");
        if (params.length < 5) {
            notifyError("设备地址格式错误");
            return;
        }
        new Thread(() -> {
            try {
                String portPath = params[0];
                int baudRate = Integer.parseInt(params[1]);
                int dataBits = Integer.parseInt(params[2]);
                int stopBits = Integer.parseInt(params[3]);
                int parity = Integer.parseInt(params[4]);
                // 打开串口
                int result = myUart.uart_open(portPath, baudRate, dataBits, stopBits, parity);
                if (result == 0) {
                    isConnected = true;
                    hasShownReadError = false;
                    handler.post(() -> {
                        if (dataListener != null) {
                            dataListener.onConnectionStatusChanged(true);
                        }
                    });
                    // 开始定时读取数据
                    startDataPolling();
                } else {
                    notifyError("串口打开失败");
                }
            } catch (Exception e) {
                notifyError("连接失败: " + e.getMessage());
            }
        }).start();
    }

    @Override
    public void disconnect() {
        if (myUart != null) {
            myUart.uart_close();
        }
        hasShownReadError = false;
        isConnected = false;
        handler.post(() -> {
            if (dataListener != null) {
                dataListener.onConnectionStatusChanged(false);
            }
        });
    }

    @Override
    public void readRealTimeData() {
        if (!isConnected || dataListener == null) return;
        new Thread(() -> {
            try {
                //读取电压
                float voltage = readRegisterFloat(0x1000, "voltage");
                //读取温度
                float temperature = readRegisterFloat(0x1002, "temperature");
                //读取CAN状态
                boolean canConnected = readCoil(0x2000);
                //读取桨叶数据
                List<RealTimeData.BladeData> blades = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    RealTimeData.BladeData blade = new RealTimeData.BladeData();
                    int angle = readRegister(0x3000 + i * 10);  // 角度
                    int statusReg = readRegister(0x3002 + i * 10);  // 状态
                    blade.setAngle(angle);
                    blade.setBladeStatus((statusReg & 0x01) == 1 ? "正常" : "故障");
                    blade.setSensorStatus((statusReg & 0x02) == 2 ? "正常" : "故障");
                    blades.add(blade);
                }
                //读取安全状态
                int safetyReg = readRegister(0x4000);
                String safetyWarning = (safetyReg & 0x01) == 1 ? "互锁激活中，禁止多桨叶0°操作！" : "系统正常";
                // 创建RealTimeData对象
                RealTimeData data = new RealTimeData();
                data.setBackupVoltage(voltage);
                data.setTemperature(temperature);
                data.setCanConnected(canConnected);
                data.setBlades(blades);
                data.setSafetyWarning(safetyWarning);
                data.setInterlockActive((safetyReg & 0x01) == 1);
                hasShownReadError = false;
                // 回调数据
                handler.post(() -> {
                    if (dataListener != null) {
                        dataListener.onDataReceived(data);
                    }
                });
            } catch (Exception e) {
                if (!hasShownReadError) {
                    hasShownReadError = true;
                    notifyError("读取数据失败: " + e.getMessage());
                } else {
                    // 已经显示过错误，这次不显示，只打印日志
                    android.util.Log.d("SerialPortComm", "读取数据失败（已抑制重复提示）: " + e.getMessage());
                }
            }
        }).start();
    }

    // 读取单个寄存器
    private int readRegister(int registerAddress) throws Exception {
        byte[] request = createModbusRequest(0x03, registerAddress, 1);
        byte[] response = sendModbusRequest(request);
        if (response != null && response.length >= 5) {
            // 解析响应：slave addr + func code + byte count + data + CRC
            int byteCount = response[2] & 0xFF;
            if (byteCount >= 2) {
                return ((response[3] & 0xFF) << 8) | (response[4] & 0xFF);
            }
        }
        throw new Exception("读取寄存器失败");
    }

    // 读取浮点数（两个寄存器）
    private float readRegisterFloat(int registerAddress, String description) throws Exception {
        byte[] request = createModbusRequest(0x03, registerAddress, 2);
        byte[] response = sendModbusRequest(request);
        if (response != null && response.length >= 7) {
            // 解析为浮点数
            byte[] floatBytes = new byte[4];
            System.arraycopy(response, 3, floatBytes, 0, 4);
            // 假设是大端字节序
            ByteBuffer buffer = ByteBuffer.wrap(floatBytes);
            buffer.order(ByteOrder.BIG_ENDIAN);
            return buffer.getFloat();
        }
        throw new Exception("读取" + description + "失败");
    }

    // 读取线圈状态
    private boolean readCoil(int coilAddress) throws Exception {
        byte[] request = createModbusRequest(0x01, coilAddress, 1);
        byte[] response = sendModbusRequest(request);
        if (response != null && response.length >= 4) {
            int byteCount = response[2] & 0xFF;
            if (byteCount >= 1) {
                return (response[3] & 0x01) == 1;
            }
        }
        throw new Exception("读取线圈失败");
    }

    // 创建Modbus请求帧
    private byte[] createModbusRequest(int functionCode, int address, int count) {
        ByteBuffer buffer = ByteBuffer.allocate(8);
        buffer.put((byte) slaveAddress);  // 从站地址
        buffer.put((byte) functionCode);  // 功能码
        buffer.putShort((short) address); // 寄存器地址
        buffer.putShort((short) count);   // 寄存器数量
        // 计算CRC
        byte[] data = new byte[6];
        buffer.rewind();
        buffer.get(data, 0, 6);
        int crc = calculateCRC16(data);
        buffer.put((byte) (crc & 0xFF));      // CRC低字节
        buffer.put((byte) ((crc >> 8) & 0xFF)); // CRC高字节
        return buffer.array();
    }

    // 发送Modbus请求并等待响应
    private byte[] sendModbusRequest(byte[] request) throws Exception {
        if (myUart == null) return null;
        // 清空接收缓冲区
        myUart.uart_receive();
        // 发送请求
        String hexRequest = bytesToHex(request);
        int sendResult = myUart.uart_send(new String(request));
        if (sendResult != 0) {
            throw new Exception("发送请求失败");
        }
        // 等待并读取响应
        long startTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - startTime < RESPONSE_TIMEOUT) {
            String responseStr = myUart.uart_receive();
            if (responseStr != null && !responseStr.isEmpty()) {
                return responseStr.getBytes();
            }
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        throw new Exception("响应超时");
    }

    // CRC16计算
    private int calculateCRC16(byte[] buffer) {
        int crc = 0xFFFF;
        for (byte b : buffer) {
            crc ^= (b & 0xFF);
            for (int i = 0; i < 8; i++) {
                if ((crc & 0x0001) != 0) {
                    crc >>= 1;
                    crc ^= 0xA001;
                } else {
                    crc >>= 1;
                }
            }
        }
        return crc;
    }

    // 字节数组转十六进制字符串
    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X ", b));
        }
        return sb.toString().trim();
    }

    private void startDataPolling() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isConnected) {
                    readRealTimeData();
                    handler.postDelayed(this, 1000); // 每秒读取一次
                }
            }
        }, 1000);
    }

    private void notifyError(String message) {
        handler.post(() -> {
            if (dataListener != null) {
                dataListener.onError(message);
            }
        });
    }

    @Override
    public void sendCommand(String command) {
        // 实现发送控制指令
        if (!isConnected || myUart == null) return;
        new Thread(() -> {
            try {
                // 这里可以实现具体的控制命令
                byte[] cmdBytes = command.getBytes();
                myUart.uart_send(new String(cmdBytes));
            } catch (Exception e) {
                notifyError("发送命令失败: " + e.getMessage());
            }
        }).start();
    }

    @Override
    public void setDataListener(DataListener listener) {
        this.dataListener = listener;
    }

    @Override
    public boolean isConnected() {
        return isConnected;
    }
}