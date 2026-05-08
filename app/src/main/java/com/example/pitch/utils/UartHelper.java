package com.example.pitch.utils;

public class UartHelper {
    static {
        System.loadLibrary("byenergytool");
    }

    public native int uart_open(String portPath, int baudRate, int dataBits, int stopBits, int parity);
    public native int uart_close();
    public native int uart_send(String data);
    public native String uart_receive();
    public native String uart_receive_for_meter();
    public native int uart_send_bytes(byte[] data);
}
