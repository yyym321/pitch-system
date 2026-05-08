package com.example.pitch;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.pitch.pojo.ErrorCodeInitializer;
import com.example.pitch.utils.DataCommunication;
import com.example.pitch.utils.DataListener;
import com.example.pitch.utils.DatabaseHelper;
import com.example.pitch.pojo.RealTimeData;
import com.example.pitch.utils.SerialPortCommunication;
import com.example.pitch.utils.UartHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private TextView tvPower;
    private TextView tvTemp;
    private TextView tvTime;
    private TextView tvSafetyStatus;
    private TextView tvSafetyDetail;
    private LinearLayout safetyDetailPanel;
    private Button btnSearch;
    private EditText editText2;
    private Spinner spinnerBrand;
    private TextView tvBlade1Status, tvBlade2Status, tvBlade3Status;
    private TextView tvSensor1Status, tvSensor2Status, tvSensor3Status;
    private TextView tvBlade1Angle, tvBlade2Angle, tvBlade3Angle;
    private TextView tvCanStatus;
    private TextView tvCause, tvSolution;
    private Handler timeHandler;
    private Runnable timeRunnable;
    private SimpleDateFormat timeFormat;
    private List<String> brandList;
    // 安全状态详情是否展开
    private boolean isSafetyDetailExpanded = true;
    // 当前选中的品牌
    private String selectedBrand = "";
    private DataCommunication dataCommunication;
    private Handler dataHandler;
    private static final int DATA_UPDATE_INTERVAL = 1000; // 1秒更新一次
    private RealTimeData currentData;

    private UartHelper uartHelper;

    // 固定串口参数
    private static final String FIXED_PORT_PATH = "/dev/ttyS4";      // 固定串口路径
    private static final int FIXED_BAUD_RATE = 115200;               // 固定波特率
    private static final int FIXED_DATA_BITS = 8;                    // 固定数据位
    private static final int FIXED_STOP_BITS = 1;                    // 固定停止位
    private static final int FIXED_PARITY = 0;                       // 固定校验位 0=无校验

    // 使用固定参数
    private String portPath = FIXED_PORT_PATH;
    private int baudRate = FIXED_BAUD_RATE;
    private int dataBits = FIXED_DATA_BITS;
    private int stopBits = FIXED_STOP_BITS;
    private int parity = FIXED_PARITY;
    private boolean isTTYS = true;        // 默认使用系统串口
    private boolean isUSB = false;         // 默认不是USB
    private String usbDeviceName = "";

    private DatabaseHelper dbHelper;
    private ErrorCodeInitializer errorCodeInitializer;
    private androidx.core.widget.NestedScrollView rightPanelScroll;
    private View rootLayout;

    // 状态标志
    private boolean isSerialPortOpen = false;

    // 串口信息显示
    private TextView tvSerialInfo;

    // 重连相关
    private int retryCount = 0;
    private static final int MAX_RETRY_COUNT = 5; // 最大重试次数
    private static final int RETRY_DELAY = 3000; // 重试延迟时间（毫秒）

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_pitch_system2);
        uartHelper = new UartHelper();

        // 立即打开串口
        openSerialPort();

        // 初始化数据库
        dbHelper = new DatabaseHelper(this);
        errorCodeInitializer = new ErrorCodeInitializer(this);
        initViews();
        initData();
        initDataCommunication();
        // 初始化错误代码数据
        initializeErrorCodesIfNeeded();
        // 初始化时间更新
        initTimeUpdater();
        setupButtonListeners();
        setupSafetyStatusToggle();
        setupBrandSpinner();
        // 设置边缘插入处理
        setupEdgeToEdge();

        // 启动数据通信
        startConnection();
    }
    private void openSerialPort() {
        // 使用系统串口（ttyS）
        int result = uartHelper.uart_open(portPath, baudRate, dataBits, stopBits, parity);
        if (result == 0) {
            isSerialPortOpen = true;
            Toast.makeText(this, "串口打开成功: " + portPath, Toast.LENGTH_SHORT).show();
        } else {
            isSerialPortOpen = false;
            Toast.makeText(this, "串口打开失败，错误码: " + result, Toast.LENGTH_SHORT).show();
        }
    }

    private String getParityText(int parity) {
        switch (parity) {
            case 0: return "无";
            case 1: return "奇校验";
            case 2: return "偶校验";
            default: return "无";
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 确保时间更新在Activity恢复时继续
        if (timeHandler != null && timeRunnable != null) {
            timeHandler.post(timeRunnable);
        }
        // 恢复数据通信
        startConnection();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 暂停时移除时间更新回调
        if (timeHandler != null && timeRunnable != null) {
            timeHandler.removeCallbacks(timeRunnable);
        }
        // 暂停数据轮询
        stopDataPolling();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // 清理资源
        if (timeHandler != null) {
            timeHandler.removeCallbacksAndMessages(null);
        }
        // 停止数据轮询
        stopDataPolling();
        // 断开连接
        if (dataCommunication != null) {
            dataCommunication.disconnect();
        }

        // 关闭串口
        if (uartHelper != null && isSerialPortOpen) {
            uartHelper.uart_close();
            isSerialPortOpen = false;
            android.util.Log.d("PitchSystem", "串口已关闭");
        }
    }

    private void initViews() {
        tvPower = findViewById(R.id.tv_power);
        tvTemp = findViewById(R.id.tv_temp);
        tvTime = findViewById(R.id.tv_time);

        tvSafetyStatus = findViewById(R.id.tv_safety_status);
        tvSafetyDetail = findViewById(R.id.tv_safety_detail);
        safetyDetailPanel = findViewById(R.id.safety_detail);

        spinnerBrand = findViewById(R.id.spinner_brand);
        editText2 = findViewById(R.id.edit_text2);
        btnSearch = findViewById(R.id.btn_search);
        tvCause = findViewById(R.id.tv_cause);
        tvSolution = findViewById(R.id.tv_solution);

        rightPanelScroll = findViewById(R.id.right_panel_scroll);
        rootLayout = findViewById(android.R.id.content);

        tvBlade1Status = findViewById(R.id.tv_blade1_status);
        tvBlade2Status = findViewById(R.id.tv_blade2_status);
        tvBlade3Status = findViewById(R.id.tv_blade3_status);
        tvSensor1Status = findViewById(R.id.tv_sensor1_status);
        tvSensor2Status = findViewById(R.id.tv_sensor2_status);
        tvSensor3Status = findViewById(R.id.tv_sensor3_status);
        tvBlade1Angle = findViewById(R.id.tv_blade1_angle);
        tvBlade2Angle = findViewById(R.id.tv_blade2_angle);
        tvBlade3Angle = findViewById(R.id.tv_blade3_angle);

        tvCanStatus = findViewById(R.id.tv_can_status);
        setInitialData();
        setupKeyboardListener();
    }

    private void initData() {
        // 初始化品牌列表
        brandList = new ArrayList<>();
        brandList.add("请选择品牌");
        brandList.add("ATECH变桨系统");
        brandList.add("DEIF丹控变桨系统");
        brandList.add("Lenze变桨系统");
        brandList.add("MITA变桨系统");
        brandList.add("MOOG变桨系统");
        brandList.add("OAT变桨系统");
        brandList.add("SSB变桨系统");
        brandList.add("VACON伟肯");
        brandList.add("VENSYS");
        brandList.add("Windurance变桨系统");
        brandList.add("ZAPI变桨系统");
        brandList.add("华电天仁变桨系统");
    }

    private void initDataCommunication() {
        dataCommunication = new SerialPortCommunication(this);
        dataHandler = new Handler();
        dataCommunication.setDataListener(new DataListener() {
            @Override
            public void onDataReceived(RealTimeData data) {
                // 保存当前数据
                currentData = data;
                // 在主线程中更新UI
                runOnUiThread(() -> updateUIWithRealTimeData(data));
                // 数据接收成功，重置重试计数
                retryCount = 0;
            }

            @Override
            public void onConnectionStatusChanged(boolean connected) {
                runOnUiThread(() -> {
                    updateConnectionStatus(connected);
                    if (connected) {
                        // 连接成功后开始数据轮询
                        startDataPolling();
                        // 连接成功，重置重试计数
                        retryCount = 0;
//                        Toast.makeText(PitchSystemActivity.this, "变桨系统设备连接成功", Toast.LENGTH_SHORT).show();
                    } else {
                        // 断开连接后停止数据轮询
                        stopDataPolling();
                        // 重置数据显示
                        setInitialData();

                        // 尝试自动重连
                        if (retryCount < MAX_RETRY_COUNT) {
                            retryCount++;
//                            Toast.makeText(PitchSystemActivity.this, "变桨系统连接断开，正在重试 (" + retryCount + "/" + MAX_RETRY_COUNT + ")", Toast.LENGTH_SHORT).show();
                            // 延迟后重试
                            dataHandler.postDelayed(() -> startConnection(), RETRY_DELAY);
                        } else {
//                            Toast.makeText(PitchSystemActivity.this, "变桨系统设备连接失败，请检查串口配置", Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }

            @Override
            public void onError(String errorMessage) {
                runOnUiThread(() -> showError(errorMessage));
            }
        });
    }

    private void initializeErrorCodesIfNeeded() {
        new Thread(() -> {
            // 检查是否有数据，如果没有则初始化
            if (!errorCodeInitializer.hasErrorCodeData()) {
                errorCodeInitializer.initializeErrorCodes();
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "错误代码数据库初始化完成", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void startConnection() {
        // 检查串口是否已打开
        if (!isSerialPortOpen) {
            Toast.makeText(this, "串口未打开，无法连接设备", Toast.LENGTH_SHORT).show();
            tvCanStatus.setText("● 串口未打开");
            tvCanStatus.setTextColor(Color.RED);
            return;
        }

        // 如果已经在连接中，则不重复连接
        if (dataCommunication != null && dataCommunication.isConnected()) {
            return;
        }

        // 系统串口设备地址格式（串口路径:波特率:数据位:停止位:校验位）
        String deviceAddress = String.format(Locale.getDefault(),
                "%s:%d:%d:%d:%d", portPath, baudRate, dataBits, stopBits, parity);

        // 显示连接中状态
        tvCanStatus.setText("● 连接中...");
        tvCanStatus.setTextColor(Color.YELLOW);

        // 更新串口信息显示
        if (tvSerialInfo != null) {
            String statusInfo = String.format(Locale.getDefault(),
                    "端口: %s\n速率: %d\n状态: 连接中...", portPath, baudRate);
            tvSerialInfo.setText(statusInfo);
        }

        // 开始连接设备
        dataCommunication.connect(deviceAddress);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupKeyboardListener() {
        // 点击时直接滚动
        editText2.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                new Handler().postDelayed(() -> {
                    rightPanelScroll.smoothScrollTo(0, editText2.getBottom() + 50);
                }, 50);
            }
            return false;
        });
    }

    private void disconnect() {
        if (dataCommunication != null) {
            dataCommunication.disconnect();
        }
        stopDataPolling();
        updateConnectionStatus(false);
        setInitialData();
    }

    private void setInitialData() {
        // 初始化显示"等待数据..."
        tvPower.setText("--.- V");
        tvTemp.setText("--.- ℃");
        tvBlade1Angle.setText("--");
        tvBlade2Angle.setText("--");
        tvBlade3Angle.setText("--");
        tvBlade1Status.setText("[● 等待数据]");
        tvBlade2Status.setText("[● 等待数据]");
        tvBlade3Status.setText("[● 等待数据]");
        tvSensor1Status.setText("[● 等待数据]");
        tvSensor2Status.setText("[● 等待数据]");
        tvSensor3Status.setText("[● 等待数据]");
        tvCause.setText("请先连接设备，然后选择品牌并输入故障代码");
        tvSolution.setText("");
    }

    private void setupBrandSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this,
                R.layout.spinner_item_white,
                brandList
        ) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView textView = (TextView) view.findViewById(android.R.id.text1);
                textView.setTextColor(Color.WHITE);
                return view;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                View view = super.getDropDownView(position, convertView, parent);
                TextView textView = (TextView) view.findViewById(android.R.id.text1);
                textView.setTextColor(Color.BLACK);
                return view;
            }
        };
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item_white);
        spinnerBrand.setAdapter(adapter);
        spinnerBrand.setSelection(1);
        selectedBrand = "ATECH变桨系统";
        // 设置选中事件监听器
        spinnerBrand.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (view != null) {
                    TextView selectedTextView = (TextView) view.findViewById(android.R.id.text1);
                    if (selectedTextView != null) {
                        selectedTextView.setTextColor(Color.WHITE);
                    }
                }
                if (position > 0) {
                    selectedBrand = brandList.get(position);
                    // 清空故障信息显示
                    editText2.setText("");
                    tvCause.setText("请先输入故障代码并点击读取");
                    tvSolution.setText("");
                } else {
                    selectedBrand = "";
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedBrand = "";
            }
        });
    }

    private void initTimeUpdater() {
        timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        timeHandler = new Handler();
        timeRunnable = new Runnable() {
            @Override
            public void run() {
                String currentTime = timeFormat.format(new Date());
                tvTime.setText(currentTime);
                timeHandler.postDelayed(this, 1000);
            }
        };
        // 启动时间更新
        timeHandler.post(timeRunnable);
    }

    private void setupButtonListeners() {
        // 搜索按钮监听
        btnSearch.setOnClickListener(v -> {
            String inputValue = editText2.getText().toString().trim();
            if (inputValue.isEmpty()) {
                tvCause.setText("请输入故障代码");
                tvSolution.setText("");
                return;
            }
            if (selectedBrand == null || selectedBrand.isEmpty()) {
                tvCause.setText("请先选择品牌");
                tvSolution.setText("");
                return;
            }
            updateFaultInfo(selectedBrand, inputValue);
        });
    }

    private void setupSafetyStatusToggle() {
        tvSafetyStatus.setOnClickListener(v -> {
            // 切换安全状态提示的展开/收起状态
            if (isSafetyDetailExpanded) {
                // 收起
                tvSafetyStatus.setText("▶ 安全状态提示");
                safetyDetailPanel.setVisibility(View.GONE);
                isSafetyDetailExpanded = false;
            } else {
                // 展开
                tvSafetyStatus.setText("▼ 安全状态提示");
                safetyDetailPanel.setVisibility(View.VISIBLE);
                isSafetyDetailExpanded = true;
            }
        });
    }

    //从数据库查询
    private void updateFaultInfo(String brand, String deviceCode) {
        if (brand == null || brand.isEmpty() || deviceCode.isEmpty()) {
            tvCause.setText("请选择品牌并输入故障代码");
            tvSolution.setText("");
            return;
        }

        // 在新的线程中查询数据库
        new Thread(() -> {
            // 从数据库查询错误代码
            String meaning = dbHelper.getErrorMeaning(deviceCode.trim());

            // 在主线程中更新UI
            runOnUiThread(() -> {
                if (meaning != null && !meaning.isEmpty()) {
                    tvCause.setText(meaning);
                    tvSolution.setText(generateSolution(deviceCode, meaning, brand));
                } else {
                    // 数据库中没有找到，显示提示信息
                    tvCause.setText("未找到故障代码：" + deviceCode + " 的信息");
                    tvSolution.setText("请检查故障代码是否正确，或联系管理员添加该故障信息");
                }
            });
        }).start();
    }

    // 根据错误代码和含义生成解决方案建议
    private String generateSolution(String errorCode, String meaning, String brand) {
        String errorCodee = errorCode + "h";
        StringBuilder solution = new StringBuilder();
        solution.append("品牌: ").append(brand).append("\n");
        solution.append("故障代码: ").append(errorCodee).append("\n\n");
        solution.append("建议解决方案：\n");

        // 根据错误类型给出通用建议
        if (meaning.contains("温度")) {
            solution.append("1. 检查散热系统是否正常\n");
            solution.append("2. 检查环境温度是否过高\n");
            solution.append("3. 检查风扇或冷却系统是否工作正常\n");
        } else if (meaning.contains("电压") || meaning.contains("电流")) {
            solution.append("1. 检查电源供应是否稳定\n");
            solution.append("2. 检查电缆连接是否牢固\n");
            solution.append("3. 检查是否有短路或过载情况\n");
        } else if (meaning.contains("通讯") || meaning.contains("通信") || meaning.contains("CAN")) {
            solution.append("1. 检查通信线路连接\n");
            solution.append("2. 检查通信参数设置\n");
            solution.append("3. 重启通信模块\n");
        } else if (meaning.contains("编码器")) {
            solution.append("1. 检查编码器连接线\n");
            solution.append("2. 检查编码器供电\n");
            solution.append("3. 校准编码器参数\n");
        } else if (meaning.contains("短路")) {
            solution.append("1. 检查线路绝缘\n");
            solution.append("2. 检查设备接地\n");
            solution.append("3. 断开负载逐一排查\n");
        } else if (meaning.contains("过载") || meaning.contains("过流")) {
            solution.append("1. 检查负载是否过大\n");
            solution.append("2. 检查电机是否堵转\n");
            solution.append("3. 检查机械传动系统\n");
        } else {
            solution.append("1. 参考设备手册相关章节\n");
            solution.append("2. 联系设备制造商技术支持\n");
            solution.append("3. 记录详细故障现象以便排查\n");
        }

        solution.append("\n故障详情：").append(meaning);

        return solution.toString();
    }


    private void setupEdgeToEdge() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.top_bar), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });
    }

    // 更新UI数据的方法
    private void updateUIWithRealTimeData(RealTimeData data) {
        if (data == null) return;
        // 更新电源和温度
        String voltageText = String.format(Locale.getDefault(), "%.1fV", data.getBackupVoltage());
        String temperatureText = String.format(Locale.getDefault(), "%.1f℃", data.getTemperature());
        updatePowerAndTemp(voltageText, temperatureText);
        // 更新CAN状态
        updateCANStatus(data.isCanConnected());
        // 更新桨叶状态
        List<RealTimeData.BladeData> blades = data.getBlades();
        for (int i = 0; i < blades.size() && i < 3; i++) {
            RealTimeData.BladeData blade = blades.get(i);
            if (blade != null) {
                String bladeStatus = blade.getBladeStatus();
                String sensorStatus = blade.getSensorStatus();
                int angle = blade.getAngle();
                updateBladeStatus(i + 1, bladeStatus, sensorStatus, angle);
            }
        }
        // 更新安全状态
        String safetyStatus = data.getSafetyWarning();
        if (safetyStatus != null && !safetyStatus.isEmpty()) {
            updateSafetyStatus(safetyStatus);
        }
    }

    private void updateConnectionStatus(boolean connected) {
        if (connected) {
            // 连接成功
            tvCanStatus.setText("● 已连接");
            tvCanStatus.setTextColor(0xFF00FF88);
            // 更新串口信息显示
            if (tvSerialInfo != null) {
                String statusInfo = String.format(Locale.getDefault(), "端口: %s\n速率: %d\n状态: 已连接", portPath, baudRate);
                tvSerialInfo.setText(statusInfo);
            }
        } else {
            // 连接断开
            tvCanStatus.setText("● 未连接");
            tvCanStatus.setTextColor(0xFFFF0000);
            // 更新串口信息显示
            if (tvSerialInfo != null) {
                String statusInfo = String.format(Locale.getDefault(),
                        "端口: %s\n速率: %d\n状态: 未连接",
                        portPath, baudRate);
                tvSerialInfo.setText(statusInfo);
            }
        }
    }

    private void showError(String errorMessage) {
        tvCanStatus.setText("● 通信错误");
        tvCanStatus.setTextColor(Color.YELLOW);
        // 更新串口信息显示
        if (tvSerialInfo != null) {
            String statusInfo = String.format(Locale.getDefault(),
                    "端口: %s\n速率: %d\n状态: 错误",
                    portPath, baudRate);
            tvSerialInfo.setText(statusInfo);
        }
        // 可以添加Toast显示详细错误信息
        Toast.makeText(this, "串口错误: " + errorMessage, Toast.LENGTH_SHORT).show();
    }

    // 数据轮询控制
    private void startDataPolling() {
        stopDataPolling(); // 先停止之前的
        dataHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (dataCommunication != null && dataCommunication.isConnected()) {
                    dataCommunication.readRealTimeData();
                }
                // 继续下一次轮询
                if (dataHandler != null) {
                    dataHandler.postDelayed(this, DATA_UPDATE_INTERVAL);
                }
            }
        }, DATA_UPDATE_INTERVAL);
    }

    private void stopDataPolling() {
        if (dataHandler != null) {
            dataHandler.removeCallbacksAndMessages(null);
        }
    }

    // 更新桨叶状态
    public void updateBladeStatus(int bladeNumber, String status, String sensorStatus, int angle) {
        runOnUiThread(() -> {
            String statusText = "[● " + status + "]";
            String sensorText = "[● " + sensorStatus + "]";
            // 根据状态设置颜色
            int bladeColor = status.equals("正常") ? 0xFF00FF88 : 0xFFFF0000;
            int sensorColor = sensorStatus.equals("正常") ? 0xFF00FF88 : 0xFFFF0000;
            switch (bladeNumber) {
                case 1:
                    tvBlade1Status.setText(statusText);
                    tvBlade1Status.setTextColor(bladeColor);
                    tvSensor1Status.setText(sensorText);
                    tvSensor1Status.setTextColor(sensorColor);
                    tvBlade1Angle.setText(String.valueOf(angle));
                    break;
                case 2:
                    tvBlade2Status.setText(statusText);
                    tvBlade2Status.setTextColor(bladeColor);
                    tvSensor2Status.setText(sensorText);
                    tvSensor2Status.setTextColor(sensorColor);
                    tvBlade2Angle.setText(String.valueOf(angle));
                    break;
                case 3:
                    tvBlade3Status.setText(statusText);
                    tvBlade3Status.setTextColor(bladeColor);
                    tvSensor3Status.setText(sensorText);
                    tvSensor3Status.setTextColor(sensorColor);
                    tvBlade3Angle.setText(String.valueOf(angle));
                    break;
            }
        });
    }

    // 更新电源和温度信息
    public void updatePowerAndTemp(String power, String temp) {
        runOnUiThread(() -> {
            tvPower.setText(power);
            tvTemp.setText(temp);
        });
    }

    // 更新CAN状态
    public void updateCANStatus(boolean connected) {
        runOnUiThread(() -> {
            if (connected) {
                tvCanStatus.setText("● 正常");
                tvCanStatus.setTextColor(0xFF00FF88);
            } else {
                tvCanStatus.setText("● 异常");
                tvCanStatus.setTextColor(0xFFFF0000);
            }
        });
    }

    // 更新安全状态提示
    public void updateSafetyStatus(String status) {
        runOnUiThread(() -> {
            tvSafetyDetail.setText(status);
        });
    }
}