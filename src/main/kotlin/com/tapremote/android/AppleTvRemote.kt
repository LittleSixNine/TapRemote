package com.tapremote.android

/**
 * 单台 Apple TV 遥控接口（纯 Kotlin，独立于 Android）。
 */
interface AppleTvRemote {
    val endpoint: AppleTvEndpoint
    val state: ConnectionState

    /**
     * 当前处于按下尚未释放状态的按键集合快照。
     */
    val pressedKeys: Set<RemoteKey>

    fun addStateListener(listener: (ConnectionState) -> Unit)
    fun removeStateListener(listener: (ConnectionState) -> Unit)

    fun connect(): ConnectionState

    /**
     * 提交一次性配对 PIN。调用结束后会立即擦除传入的字符数组，绝不保存或记录 PIN。
     */
    fun submitPin(pin: CharArray): PinSubmitResult

    fun reconnect(): ConnectionState
    fun disconnect(): ConnectionState

    fun pressKey(key: RemoteKey): RemoteCommandResult
    fun releaseKey(key: RemoteKey): RemoteCommandResult
    fun tapKey(key: RemoteKey): RemoteCommandResult
    fun releaseAllKeys(): Int
}
