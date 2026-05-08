package com.example.pitch.pojo;

import android.content.Context;
import android.util.Log;

import com.example.pitch.utils.DatabaseHelper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ErrorCodeInitializer {
    private DatabaseHelper dbHelper;

    public ErrorCodeInitializer(Context context) {
        dbHelper = new DatabaseHelper(context);
    }

    // 初始化错误代码数据（从PDF中提取的数据）
    public void initializeErrorCodes() {
        Log.d("ErrorCodeInitializer", "开始初始化错误代码数据...");

        // 先清空表
        dbHelper.clearErrorCodes();

        // 创建错误代码映射
        Map<String, String> errorCodeMap = new HashMap<>();

        // 添加所有错误代码（合并页面1和页面2的数据）
        addErrorCodesToMap(errorCodeMap);

        // 批量插入
        dbHelper.batchInsertErrorCodes(errorCodeMap);

        Log.d("ErrorCodeInitializer", "错误代码数据初始化完成，共插入 " + errorCodeMap.size() + " 条记录");
    }

    private void addErrorCodesToMap(Map<String, String> errorCodeMap) {
        // 页面1的错误代码
        errorCodeMap.put("0000h", "无错误");
        errorCodeMap.put("2210h", "24V 供给过流");
        errorCodeMap.put("2250h", "充电器短路（放大器输出端错误）");
        errorCodeMap.put("2260h", "调压器短路（放大器输出端错误）");
        errorCodeMap.put("3110h", "电网电压过压");
        errorCodeMap.put("3120h", "电网电压不足");
        errorCodeMap.put("3130h", "项错误");
        errorCodeMap.put("3211", "直流母线，PMM，调压器过压");
        errorCodeMap.put("3221h", "PMM 与 PMC 间直流母线中断");
        errorCodeMap.put("3280h", "电池电压过低");
        errorCodeMap.put("3280h", "电池关闭电压过低");
        errorCodeMap.put("4110h", "传感器 1 温度过高");
        errorCodeMap.put("4111h", "传感器 2 温度过高");
        errorCodeMap.put("4120h", "传感器 1 温度过低");
        errorCodeMap.put("4121h", "传感器 2 温度过低");
        errorCodeMap.put("4210h", "设备温度过高（散热片）");
        errorCodeMap.put("4220h", "设备温度过低（散热片）");
        errorCodeMap.put("4410h", "电池温度过高");
        errorCodeMap.put("4420h", "电池温度过低");
        errorCodeMap.put("5100h", "24V 供给过压");
        errorCodeMap.put("5112h", "24V 供给欠压");
        errorCodeMap.put("5120h", "充电器输出错误");
        errorCodeMap.put("5420h", "斩波器故障（放大器输出端错误）");
        errorCodeMap.put("5510", "硬件 RAM 错误");
        errorCodeMap.put("5530h", "EEPROM 程序错误");
        errorCodeMap.put("6010h", "看门狗复位");
        errorCodeMap.put("6181h", "模数转换器错误");
        errorCodeMap.put("7510h", "RS485 端口通讯错误");
        errorCodeMap.put("7520h", "电池端口通讯故障");
        errorCodeMap.put("8100h", "普通的 CAN 通讯");
        errorCodeMap.put("8110h", "CAN 溢出，信号丢失");
        errorCodeMap.put("8120h", "CAN 通讯处于 error passive");
        errorCodeMap.put("8130h", "脉冲或者节点监测失败");
        errorCodeMap.put("8140h", "CAN 通讯处于 bus off");
        errorCodeMap.put("8230h", "MPDO 目标对象不存在");
        errorCodeMap.put("FFFn h", "错误输入 n 被激活（例如：FFFn 雷击保护）");

        // 页面2的错误代码（注意：0000h在页面1已经存在）
        errorCodeMap.put("2310h", "控制器输出端过流");
        errorCodeMap.put("2320h", "短路,接地故障");
        errorCodeMap.put("3210h", "PMC 直流母线过压");
        errorCodeMap.put("3220h", "直流母线电压过低");
        errorCodeMap.put("4310h", "电机温度过高");
        errorCodeMap.put("5510h", "RAM 硬件故障");
        errorCodeMap.put("6080h", "软件缺陷,硬件");
        errorCodeMap.put("6320h", "参数错误");
        errorCodeMap.put("6380h", "放大器无法识别");
        errorCodeMap.put("7300h", "编码器故障（一般）");
        errorCodeMap.put("7305h", "编码器故障（电机）正弦/余弦");
        errorCodeMap.put("7320h", "编码器故障（电机）数据渠道");
        errorCodeMap.put("7321h", "第 2 编码器故障（叶片编码器）");
        errorCodeMap.put("8400h", "速度控制器，转速超过其最大额定转速");
        errorCodeMap.put("8611h", "拖动误差过大");
        errorCodeMap.put("8620h", "桨叶编码器与电机编码器区别过大");
    }

    // 检查数据库中是否有错误代码数据
    public boolean hasErrorCodeData() {
        List<String[]> errorCodes = dbHelper.getAllErrorCodes();
        return !errorCodes.isEmpty();
    }
}