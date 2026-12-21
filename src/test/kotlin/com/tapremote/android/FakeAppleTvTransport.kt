package com.tapremote.android

/**
 * 仅用于测试的按键事件记录。
 */
internal data class RecordedKeyEvent(
    val key: RemoteKey,
    val action: KeyAction,
)

/**
 * 仅用于测试的可复现模拟传输实现（不联网、不保存或记录 PIN）。
 */
internal class FakeAppleTvTransport(
    initialConnectOutcomes: List<TransportConnectOutcome> = emptyList(),
    initialPinOutcomes: List<TransportConnectOutcome> = emptyList(),
) : AppleTvTransport {

    private val connectOutcomes = ArrayDeque(initialConnectOutcomes)
    private val pinOutcomes = ArrayDeque(initialPinOutcomes)
    private var disconnectListener: ((DisconnectReason) -> Unit)? = null

    val sentEvents: MutableList<RecordedKeyEvent> = mutableListOf()
    var connectCallCount: Int = 0
        private set
    var disconnectCallCount: Int = 0
        private set
    var pinSubmitCallCount: Int = 0
        private set
    var isTransportConnected: Boolean = false
        private set

    /**
     * 用于模拟单次按键发送时底层链路断开。
     */
    var failNextKeySend: Boolean = false

    /**
     * 若为 true，调用 disconnect() 时同步回调断线监听，用于验证状态机重入防护。
     */
    var emitDisconnectCallbackOnDisconnect: Boolean = false

    fun enqueueConnectOutcome(outcome: TransportConnectOutcome) {
        connectOutcomes.addLast(outcome)
    }

    fun enqueuePinOutcome(outcome: TransportConnectOutcome) {
        pinOutcomes.addLast(outcome)
    }

    override fun setDisconnectListener(listener: ((DisconnectReason) -> Unit)?) {
        disconnectListener = listener
    }

    override fun connect(endpoint: AppleTvEndpoint): TransportConnectOutcome {
        connectCallCount += 1
        val outcome = connectOutcomes.removeFirstOrNull()
            ?: TransportConnectOutcome.Failed(DisconnectReason.CONNECTION_LOST)
        isTransportConnected = outcome is TransportConnectOutcome.Connected
        return outcome
    }

    override fun submitPin(pin: CharArray): TransportConnectOutcome {
        pinSubmitCallCount += 1
        val outcome = pinOutcomes.removeFirstOrNull()
            ?: TransportConnectOutcome.Failed(DisconnectReason.PAIRING_REJECTED)
        isTransportConnected = outcome is TransportConnectOutcome.Connected
        return outcome
    }

    override fun sendKeyEvent(key: RemoteKey, action: KeyAction): Boolean {
        if (!isTransportConnected || failNextKeySend) {
            failNextKeySend = false
            isTransportConnected = false
            return false
        }
        sentEvents.add(RecordedKeyEvent(key, action))
        return true
    }

    override fun disconnect() {
        disconnectCallCount += 1
        val wasConnected = isTransportConnected
        isTransportConnected = false
        if (wasConnected && emitDisconnectCallbackOnDisconnect) {
            disconnectListener?.invoke(DisconnectReason.CONNECTION_LOST)
        }
    }

    fun simulateUnexpectedDisconnect(reason: DisconnectReason = DisconnectReason.CONNECTION_LOST) {
        isTransportConnected = false
        disconnectListener?.invoke(reason)
    }
}
