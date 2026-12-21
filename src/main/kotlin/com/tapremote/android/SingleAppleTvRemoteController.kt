package com.tapremote.android

/**
 * 单台 Apple TV 遥控状态机与控制器实现（纯 Kotlin，无 Android 依赖）。
 *
 * 关键不变量：
 * 1. 非 [ConnectionState.Connected] 状态下禁止发送任何按键事件。
 * 2. 主动断线前尽力释放所有处于按下状态的按键；被动断线立即清空已按下记录，防止重连后卡键。
 * 3. PIN 仅以临时 [CharArray] 透传给底层传输并在 finally 中立即清零，不保存也不记录。
 */
class SingleAppleTvRemoteController(
    override val endpoint: AppleTvEndpoint,
    private val transport: AppleTvTransport,
) : AppleTvRemote {

    private var currentState: ConnectionState = ConnectionState.Disconnected()
    private val activePressedKeys = linkedSetOf<RemoteKey>()
    private val stateListeners = linkedSetOf<(ConnectionState) -> Unit>()
    private var reconnectAttempt: Int = 0
    private var ignoringTransportDisconnect: Boolean = false

    override val state: ConnectionState
        get() = currentState

    override val pressedKeys: Set<RemoteKey>
        get() = activePressedKeys.toSet()

    init {
        transport.setDisconnectListener { reason ->
            handleUnexpectedDisconnect(reason)
        }
    }

    override fun addStateListener(listener: (ConnectionState) -> Unit) {
        stateListeners.add(listener)
    }

    override fun removeStateListener(listener: (ConnectionState) -> Unit) {
        stateListeners.remove(listener)
    }

    override fun connect(): ConnectionState {
        if (currentState is ConnectionState.Connected || currentState is ConnectionState.AwaitingPin) {
            return currentState
        }
        reconnectAttempt = 0
        activePressedKeys.clear()
        transitionTo(ConnectionState.Connecting(endpoint))
        return applyConnectOutcome(transport.connect(endpoint))
    }

    override fun submitPin(pin: CharArray): PinSubmitResult {
        val transientPin = pin.copyOf()
        try {
            if (currentState !is ConnectionState.AwaitingPin) {
                return PinSubmitResult.InvalidState
            }
            if (!isValidPinFormat(transientPin)) {
                return PinSubmitResult.InvalidFormat
            }
            return when (val outcome = transport.submitPin(transientPin)) {
                is TransportConnectOutcome.Connected -> {
                    reconnectAttempt = 0
                    activePressedKeys.clear()
                    transitionTo(ConnectionState.Connected(endpoint, outcome.sessionId))
                    PinSubmitResult.Verified
                }
                is TransportConnectOutcome.PinRequired -> {
                    transitionTo(ConnectionState.AwaitingPin(endpoint))
                    PinSubmitResult.Rejected
                }
                is TransportConnectOutcome.Failed -> {
                    activePressedKeys.clear()
                    transitionTo(ConnectionState.Disconnected(outcome.reason))
                    PinSubmitResult.Rejected
                }
            }
        } finally {
            transientPin.fill('\u0000')
            pin.fill('\u0000')
        }
    }

    override fun reconnect(): ConnectionState {
        val reason = when (val snapshot = currentState) {
            is ConnectionState.Disconnected -> snapshot.reason ?: DisconnectReason.CONNECTION_LOST
            is ConnectionState.Connected -> {
                releaseHeldKeysBeforeDisconnect()
                disconnectTransportSilently()
                DisconnectReason.USER_REQUESTED
            }
            is ConnectionState.AwaitingPin -> {
                disconnectTransportSilently()
                DisconnectReason.PAIRING_REJECTED
            }
            is ConnectionState.Connecting -> DisconnectReason.CONNECTION_LOST
            is ConnectionState.Reconnecting -> snapshot.reason
        }
        activePressedKeys.clear()
        reconnectAttempt += 1
        transitionTo(ConnectionState.Reconnecting(endpoint, reconnectAttempt, reason))
        return applyConnectOutcome(transport.connect(endpoint))
    }

    override fun disconnect(): ConnectionState {
        if (currentState is ConnectionState.Disconnected) {
            return currentState
        }
        if (currentState is ConnectionState.Connected) {
            releaseHeldKeysBeforeDisconnect()
        } else {
            activePressedKeys.clear()
        }
        disconnectTransportSilently()
        reconnectAttempt = 0
        transitionTo(ConnectionState.Disconnected(DisconnectReason.USER_REQUESTED))
        return currentState
    }

    override fun pressKey(key: RemoteKey): RemoteCommandResult {
        if (currentState !is ConnectionState.Connected) {
            return RemoteCommandResult.Rejected.NotConnected(currentState)
        }
        if (key in activePressedKeys) {
            return RemoteCommandResult.Rejected.KeyAlreadyPressed(key)
        }
        val sent = transport.sendKeyEvent(key, KeyAction.PRESS)
        if (!sent) {
            return handleTransportSendFailure()
        }
        activePressedKeys.add(key)
        return RemoteCommandResult.Accepted
    }

    override fun releaseKey(key: RemoteKey): RemoteCommandResult {
        if (currentState !is ConnectionState.Connected) {
            return RemoteCommandResult.Rejected.NotConnected(currentState)
        }
        if (key !in activePressedKeys) {
            return RemoteCommandResult.Rejected.KeyNotPressed(key)
        }
        val sent = transport.sendKeyEvent(key, KeyAction.RELEASE)
        if (!sent) {
            return handleTransportSendFailure()
        }
        activePressedKeys.remove(key)
        return RemoteCommandResult.Accepted
    }

    override fun tapKey(key: RemoteKey): RemoteCommandResult {
        val pressResult = pressKey(key)
        if (pressResult !is RemoteCommandResult.Accepted) {
            return pressResult
        }
        return releaseKey(key)
    }

    override fun releaseAllKeys(): Int {
        if (currentState !is ConnectionState.Connected || activePressedKeys.isEmpty()) {
            return 0
        }
        val snapshot = activePressedKeys.toList()
        var releasedCount = 0
        for (key in snapshot) {
            val sent = transport.sendKeyEvent(key, KeyAction.RELEASE)
            if (!sent) {
                handleTransportSendFailure()
                return releasedCount
            }
            activePressedKeys.remove(key)
            releasedCount += 1
        }
        return releasedCount
    }

    private fun applyConnectOutcome(outcome: TransportConnectOutcome): ConnectionState {
        when (outcome) {
            is TransportConnectOutcome.Connected -> {
                reconnectAttempt = 0
                activePressedKeys.clear()
                transitionTo(ConnectionState.Connected(endpoint, outcome.sessionId))
            }
            is TransportConnectOutcome.PinRequired -> {
                activePressedKeys.clear()
                transitionTo(ConnectionState.AwaitingPin(endpoint))
            }
            is TransportConnectOutcome.Failed -> {
                activePressedKeys.clear()
                transitionTo(ConnectionState.Disconnected(outcome.reason))
            }
        }
        return currentState
    }

    private fun handleUnexpectedDisconnect(reason: DisconnectReason) {
        if (ignoringTransportDisconnect || currentState is ConnectionState.Disconnected) {
            return
        }
        activePressedKeys.clear()
        transitionTo(ConnectionState.Disconnected(reason))
    }

    private fun handleTransportSendFailure(): RemoteCommandResult {
        activePressedKeys.clear()
        disconnectTransportSilently()
        transitionTo(ConnectionState.Disconnected(DisconnectReason.CONNECTION_LOST))
        return RemoteCommandResult.Rejected.TransportFailed(DisconnectReason.CONNECTION_LOST)
    }

    private fun releaseHeldKeysBeforeDisconnect() {
        val snapshot = activePressedKeys.toList()
        activePressedKeys.clear()
        for (key in snapshot) {
            val sent = transport.sendKeyEvent(key, KeyAction.RELEASE)
            if (!sent) {
                break
            }
        }
    }

    private fun disconnectTransportSilently() {
        ignoringTransportDisconnect = true
        try {
            transport.disconnect()
        } finally {
            ignoringTransportDisconnect = false
        }
    }

    private fun transitionTo(nextState: ConnectionState) {
        if (currentState == nextState) {
            return
        }
        currentState = nextState
        for (listener in stateListeners.toList()) {
            listener(nextState)
        }
    }

    private fun isValidPinFormat(pin: CharArray): Boolean {
        if (pin.size != PIN_LENGTH) {
            return false
        }
        for (ch in pin) {
            if (ch !in '0'..'9') {
                return false
            }
        }
        return true
    }

    private companion object {
        const val PIN_LENGTH = 4
    }
}
