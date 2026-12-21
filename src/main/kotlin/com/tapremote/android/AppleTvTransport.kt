package com.tapremote.android

/**
 * 底层传输连接结果。
 */
sealed class TransportConnectOutcome {
    data class Connected(val sessionId: String) : TransportConnectOutcome()
    object PinRequired : TransportConnectOutcome() {
        override fun toString(): String = "PinRequired"
    }

    data class Failed(val reason: DisconnectReason) : TransportConnectOutcome()
}

/**
 * 独立于 Android 的单台 Apple TV 底层传输抽象。
 * 真实协议实现将接入此接口；模拟实现仅用于测试代码。
 */
interface AppleTvTransport {
    /**
     * 注册底层连接意外断开的回调。
     */
    fun setDisconnectListener(listener: ((DisconnectReason) -> Unit)?)

    /**
     * 尝试连接到目标 Apple TV。
     */
    fun connect(endpoint: AppleTvEndpoint): TransportConnectOutcome

    /**
     * 在需要配对时提交一次性 PIN。
     * 契约：实现方不得持久化、缓存或以日志/异常形式记录 [pin] 内容。
     */
    fun submitPin(pin: CharArray): TransportConnectOutcome

    /**
     * 发送单个按键的按下或释放事件。
     * 返回 false 表示底层链路已失效。
     */
    fun sendKeyEvent(key: RemoteKey, action: KeyAction): Boolean

    /**
     * 断开底层传输连接。
     */
    fun disconnect()
}
