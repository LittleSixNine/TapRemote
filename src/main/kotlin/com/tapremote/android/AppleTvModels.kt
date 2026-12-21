package com.tapremote.android

/**
 * 单台 Apple TV 的目标端点描述（独立于 Android 平台）。
 */
data class AppleTvEndpoint(
    val deviceId: String,
    val name: String,
    val host: String,
    val port: Int,
) {
    init {
        require(deviceId.isNotBlank()) { "deviceId must not be blank" }
        require(name.isNotBlank()) { "name must not be blank" }
        require(host.isNotBlank()) { "host must not be blank" }
        require(port in 1..65535) { "port must be within 1..65535" }
    }
}

/**
 * Apple TV 遥控按键定义。
 */
enum class RemoteKey {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    SELECT,
    MENU,
    HOME,
    PLAY_PAUSE,
    VOLUME_UP,
    VOLUME_DOWN,
    SIRI,
    POWER,
}

/**
 * 按键动作：按下与释放必须成对管理，避免断线或异常导致卡键。
 */
enum class KeyAction {
    PRESS,
    RELEASE,
}

/**
 * 断线或连接失败原因。
 */
enum class DisconnectReason {
    USER_REQUESTED,
    CONNECTION_LOST,
    PAIRING_REJECTED,
    PROTOCOL_ERROR,
}

/**
 * 单台 Apple TV 的连接状态机状态。
 * 约束：任何状态均不保存 PIN。
 */
sealed class ConnectionState {
    data class Disconnected(
        val reason: DisconnectReason? = null,
    ) : ConnectionState()

    data class Connecting(
        val endpoint: AppleTvEndpoint,
    ) : ConnectionState()

    data class AwaitingPin(
        val endpoint: AppleTvEndpoint,
    ) : ConnectionState()

    data class Connected(
        val endpoint: AppleTvEndpoint,
        val sessionId: String,
    ) : ConnectionState()

    data class Reconnecting(
        val endpoint: AppleTvEndpoint,
        val attempt: Int,
        val reason: DisconnectReason,
    ) : ConnectionState()
}

/**
 * 按键控制命令执行结果。
 */
sealed class RemoteCommandResult {
    object Accepted : RemoteCommandResult() {
        override fun toString(): String = "Accepted"
    }

    sealed class Rejected : RemoteCommandResult() {
        data class NotConnected(val state: ConnectionState) : Rejected()
        data class KeyAlreadyPressed(val key: RemoteKey) : Rejected()
        data class KeyNotPressed(val key: RemoteKey) : Rejected()
        data class TransportFailed(val reason: DisconnectReason) : Rejected()
    }
}

/**
 * 配对 PIN 提交结果。
 * 约束：结果中不包含也不回显 PIN 内容。
 */
sealed class PinSubmitResult {
    object Verified : PinSubmitResult() {
        override fun toString(): String = "Verified"
    }

    object InvalidState : PinSubmitResult() {
        override fun toString(): String = "InvalidState"
    }

    object InvalidFormat : PinSubmitResult() {
        override fun toString(): String = "InvalidFormat"
    }

    object Rejected : PinSubmitResult() {
        override fun toString(): String = "Rejected"
    }
}
