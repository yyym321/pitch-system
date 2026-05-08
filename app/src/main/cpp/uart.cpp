#include <jni.h>
#include <string>
#include <android/log.h>
#include <fcntl.h>
#include <unistd.h>
#include <errno.h>
#include <stdio.h>
#include <termios.h>
#include <string.h>
#include <sys/ioctl.h>

// 日志宏定义
#define LOG_TAG "UART_NATIVE"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// 缓冲区大小
#define RECV_BUFFER_SIZE 16400
static int fd = -1; // 串口文件描述符
static char recv_buffer[RECV_BUFFER_SIZE] = {0}; // 接收缓冲区
static int recv_len = 0; // 接收缓冲区数据长度


/**
 * 波特率映射：将Java层传入的波特率数值转换为termios需要的常量
 */
static speed_t get_baudrate(int baudrate) {
    switch (baudrate) {
        case 2400:    return B2400;
        case 4800:    return B4800;
        case 9600:    return B9600;
        case 19200:   return B19200;
        case 38400:   return B38400;
        case 57600:   return B57600;
        case 115200:  return B115200;
        case 460800:  return B460800;
        case 1500000: return B1500000;
        default:      return -1;
    }
}


/**
 * 打开串口并配置参数
 * JNI方法：com.example.pitch.utils.UartHelper.uart_open
 * 参数：
 *   portPath: 串口路径（如"/dev/ttyS1"）
 *   baudRate: 波特率
 *   dataBits: 数据位（5/6/7/8）
 *   stopBits: 停止位（1/2）
 *   parity: 校验位（0=无校验，1=奇校验，2=偶校验）
 * 返回值：0=成功，-1=失败
 */
extern "C"
JNIEXPORT jint JNICALL
Java_com_example_pitch_utils_UartHelper_uart_1open(
        JNIEnv *env,          // 第一个参数：JNI环境指针
        jobject thiz,         // 第二个参数：调用该方法的Java对象
        jstring portPath,     // 第三个参数：串口路径（字符串）
        jint baudRate,        // 第四个参数：波特率（整数）
        jint dataBits,        // 第五个参数：数据位（整数）
        jint stopBits,        // 第六个参数：停止位（整数）
        jint parity           // 第七个参数：校验位（整数），最后一个参数后无逗号
) {

    // 关闭已打开的串口
    if (fd > 0) {
        close(fd);
        fd = -1;
    }

    // 转换串口路径字符串
    const char *port = env->GetStringUTFChars(portPath, nullptr);
    if (!port) {
        LOGE("Failed to get port path string");
        return -1;
    }

    // 1. 打开串口设备
    fd = open(port, O_RDWR | O_NOCTTY | O_NONBLOCK);
    env->ReleaseStringUTFChars(portPath, port); // 释放字符串资源

    if (fd < 0) {
        LOGE("Failed to open port %s: %s", port, strerror(errno));
        return -1;
    }

    // 2. 获取当前串口配置
    struct termios tty;
    memset(&tty, 0, sizeof(tty));
    if (tcgetattr(fd, &tty) != 0) {
        LOGE("Failed to get port attributes: %s", strerror(errno));
        close(fd);
        fd = -1;
        return -1;
    }

    // 3. 配置波特率
    speed_t speed = get_baudrate(baudRate);
    if (speed == -1) {
        LOGE("Unsupported baud rate: %d", baudRate);
        close(fd);
        fd = -1;
        return -1;
    }
    cfsetospeed(&tty, speed); // 设置输出波特率
    cfsetispeed(&tty, speed); // 设置输入波特率

    // 4. 配置数据位
    tty.c_cflag &= ~CSIZE; // 清除数据位掩码
    switch (dataBits) {
        case 5: tty.c_cflag |= CS5; break;
        case 6: tty.c_cflag |= CS6; break;
        case 7: tty.c_cflag |= CS7; break;
        case 8: tty.c_cflag |= CS8; break;
        default:
            LOGE("Unsupported data bits: %d", dataBits);
            close(fd);
            fd = -1;
            return -1;
    }

    // 5. 配置校验位
    switch (parity) {
        case 0: // 无校验
            tty.c_cflag &= ~PARENB; // 禁用奇偶校验
            tty.c_iflag &= ~INPCK;  // 禁用输入奇偶校验
            break;
        case 1: // 奇校验
            tty.c_cflag |= (PARENB | PARODD); // 启用奇偶校验 + 奇校验
            tty.c_iflag |= INPCK;             // 启用输入奇偶校验
            break;
        case 2: // 偶校验
            tty.c_cflag |= PARENB;  // 启用奇偶校验
            tty.c_cflag &= ~PARODD; // 禁用奇校验（即偶校验）
            tty.c_iflag |= INPCK;   // 启用输入奇偶校验
            break;
        default:
            LOGE("Unsupported parity: %d", parity);
            close(fd);
            fd = -1;
            return -1;
    }

    // 6. 配置停止位
    if (stopBits == 1) {
        tty.c_cflag &= ~CSTOPB; // 1个停止位
    } else if (stopBits == 2) {
        tty.c_cflag |= CSTOPB;  // 2个停止位
    } else {
        LOGE("Unsupported stop bits: %d", stopBits);
        close(fd);
        fd = -1;
        return -1;
    }

    // 7. 其他配置（原始模式、禁用软件流控）
    tty.c_cflag |= (CLOCAL | CREAD);    // 启用接收、忽略调制解调器控制线
    tty.c_lflag &= ~(ICANON | ECHO | ECHOE | ISIG); // 原始模式（非规范模式）
    tty.c_oflag &= ~OPOST;              // 禁用输出处理
    tty.c_iflag &= ~(IXON | IXOFF | IXANY); // 禁用软件流控

    // 8. 设置读取超时（100ms）
    tty.c_cc[VTIME] = 1; // 超时时间（10*10ms=100ms）
    tty.c_cc[VMIN] = 0;  // 最小读取字节数

    // 9. 刷新串口缓冲区并应用配置
    tcflush(fd, TCIFLUSH);
    if (tcsetattr(fd, TCSANOW, &tty) != 0) {
        LOGE("Failed to set port attributes: %s", strerror(errno));
        close(fd);
        fd = -1;
        return -1;
    }

    LOGI("UART opened successfully: %s, baud=%d, data=%d, stop=%d, parity=%d",
         port, baudRate, dataBits, stopBits, parity);
    return 0;
}


/**
 * 关闭串口
 * JNI方法：com.example.pitch.utils.UartHelper.uart_close
 * 返回值：0=成功
 */
extern "C"
JNIEXPORT jint JNICALL
Java_com_example_pitch_utils_UartHelper_uart_1close(
        JNIEnv *env, jobject thiz) {

    if (fd > 0) {
        close(fd);
        fd = -1;
        LOGI("UART closed");
    }
    return 0;
}


/**
 * 发送数据
 * JNI方法：com.example.pitch.utils.UartHelper.uart_send
 * 参数：data=要发送的数据
 * 返回值：0=成功，-1=失败
 */
// uart_send 方法，发送字符串
extern "C"
JNIEXPORT jint JNICALL
Java_com_example_pitch_utils_UartHelper_uart_1send(
        JNIEnv *env, jobject thiz, jstring data) {

    if (fd < 0) {
        LOGE("UART not opened");
        return -1;
    }

    if (!data) {
        LOGE("Send data is null");
        return -1;
    }

    // 转换Java字符串为C字符串
    const char *sendData = env->GetStringUTFChars(data, nullptr);
    if (!sendData) {
        LOGE("Failed to get send data string");
        return -1;
    }

    // 发送数据
    ssize_t bytesWritten = write(fd, sendData, strlen(sendData));
    env->ReleaseStringUTFChars(data, sendData); // 释放字符串资源

    if (bytesWritten < 0) {
        LOGE("Failed to send data: %s", strerror(errno));
        return -1;
    }

    LOGI("Sent %zd bytes", bytesWritten);
    return 0;
}

/**
 * 万用表专用接收方法 - 过滤非ASCII字符
 * JNI方法：com.example.pitch.utils.UartHelper.uart_1receive_1for_1meter
 * 返回值：接收到的字符串（过滤非ASCII字符），无数据则返回null
 */
extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_pitch_utils_UartHelper_uart_1receive_1for_1meter(
        JNIEnv *env, jobject thiz) {

    if (fd < 0) {
        LOGE("UART not opened");
        return nullptr;
    }

    char raw_buffer[1024];
    char clean_buffer[1024];
    ssize_t bytesRead = read(fd, raw_buffer, sizeof(raw_buffer) - 1);

    if (bytesRead > 0) {
        int clean_index = 0;

        // 过滤只保留ASCII可打印字符和必要的控制字符
        for (int i = 0; i < bytesRead && clean_index < sizeof(clean_buffer) - 1; i++) {
            unsigned char c = raw_buffer[i];

            // 保留ASCII可打印字符（32-126）、换行、回车、制表符
            if ((c >= 32 && c <= 126) || c == '\n' || c == '\r' || c == '\t') {
                clean_buffer[clean_index++] = c;
            }
            // 忽略其他所有字符（包括0xF0等）
        }

        if (clean_index > 0) {
            clean_buffer[clean_index] = '\0';
            return env->NewStringUTF(clean_buffer);
        } else {
            LOGI("万用表接收 %zd 字节，但无有效ASCII字符", bytesRead);
            return nullptr;
        }
    } else if (bytesRead < 0) {
        if (errno != EAGAIN) {
            LOGE("万用表读取错误: %s", strerror(errno));
        }
    }

    return nullptr;
}

/**
 * 通用串口接收方法 - 保持原始数据（用于串口通信页面）
 * JNI方法：com.example.pitch.utils.UartHelper.uart_receive
 * 返回值：接收到的原始字符串，无数据则返回null
 */
extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_pitch_utils_UartHelper_uart_1receive(
        JNIEnv *env, jobject thiz) {

    if (fd < 0) {
        LOGE("UART not opened");
        return nullptr;
    }

    char buffer[1024];
    ssize_t bytesRead = read(fd, buffer, sizeof(buffer) - 1);

    if (bytesRead > 0) {
        buffer[bytesRead] = '\0'; // 确保字符串结束

        // 记录调试信息
        LOGI("通用串口接收 %zd 字节", bytesRead);

        return env->NewStringUTF(buffer);
    } else if (bytesRead < 0 && errno != EAGAIN) {
        LOGE("通用串口读取错误: %s", strerror(errno));
    }

    return nullptr;
}

/**
 * 发送字节数组数据
 * JNI方法：com.example.pitch.utils.UartHelper.uart_1send_1bytes
 * 参数：data=要发送的字节数组
 * 返回值：0=成功，-1=失败
 */
extern "C"
JNIEXPORT jint JNICALL
Java_com_example_pitch_utils_UartHelper_uart_1send_1bytes(
        JNIEnv *env, jobject thiz, jbyteArray data) {
    if (fd < 0) {
        LOGE("UART not opened");
        return -1;
    }

    if (!data) {
        LOGE("Send data is null");
        return -1;
    }

    jbyte *byteData = env->GetByteArrayElements(data, nullptr);
    jsize length = env->GetArrayLength(data);

    if (byteData == nullptr) {
        LOGE("Failed to get byte array elements");
        return -1;
    }

    // 发送数据
    ssize_t bytesWritten = write(fd, byteData, length);
    env->ReleaseByteArrayElements(data, byteData, 0);

    if (bytesWritten < 0) {
        LOGE("Failed to send bytes: %s", strerror(errno));
        return -1;
    }

    // 记录日志
    char hexBuffer[128];
    char *ptr = hexBuffer;
    for (int i = 0; i < (length < 16 ? length : 16); i++) {
        if (i > 0) ptr += sprintf(ptr, " ");
        ptr += sprintf(ptr, "%02X", (unsigned char)byteData[i]);
    }
    if (length > 16) {
        ptr += sprintf(ptr, " ...");
    }
    LOGI("Sent %zd bytes: %s", bytesWritten, hexBuffer);

    return 0;
}