package com.tapremote.android

import com.jrs8205.appletvremote.protocol.companion.*
import com.jrs8205.appletvremote.protocol.crypto.Ed25519KeyPair
import com.jrs8205.appletvremote.protocol.crypto.SecureRandomSource
import com.jrs8205.appletvremote.protocol.pairing.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

interface PairStore {
    fun load(name: String): Credentials?
    fun save(name: String, credentials: Credentials)
}

// All operations run on the remote's single worker thread.
open class CompanionLink(private val store: PairStore) : AppleTvTransport {
    @Volatile var playback: ((Boolean?) -> Unit)? = null
    @Volatile var lastPlayback:Boolean?=null
        private set
    @Volatile internal var mediaStatus:((Boolean,MediaCapabilities?)->Unit)?=null
    @Volatile internal var sleepStatus:((Boolean)->Unit)?=null
    private fun reportPower(status:SystemStatus?) {
        if(status!=null && status!=SystemStatus.UNKNOWN)sleepStatus?.invoke(status==SystemStatus.ASLEEP)
    }
    // A read-only request. Unsupported attention queries may return null on a live link.
    internal fun checkConnection()=runBlocking {
        val link=active()
        reportPower(link.fetchAttentionState())
        check(link.state.value==com.jrs8205.appletvremote.protocol.companion.ConnectionState.Ready)
    }
    @Volatile private var capability:MediaCapabilities?=null
    private var monitor:Job?=null
    private var allowSetup = true
    fun allowPairing(value:Boolean) { allowSetup=value }
    @Volatile var textFocus: ((Boolean) -> Unit)? = null
    private var events: Job? = null
    private var target: AppleTvEndpoint? = null
    private var channel: CompanionConnection? = null
    private var attempt: PairingSession? = null
    @Volatile private var client: CompanionClient? = null
    private var listener: ((DisconnectReason) -> Unit)? = null

    override fun setDisconnectListener(listener: ((DisconnectReason) -> Unit)?) {
        this.listener = listener
    }

    private fun establish(tv: AppleTvEndpoint, keys: Credentials): TransportConnectOutcome {
        val info = ClientInfo("TapRemote", "Android", keys.controller.pairingId)
        val link = CompanionClient(PlainSocketConnector, tv.host, tv.port, keys, info)
        client = link
        events = CoroutineScope(Dispatchers.IO).launch(start=CoroutineStart.UNDISPATCHED) {
            link.events.collect { event ->
                if(client!==link)return@collect
                when(event) {
                    is CompanionEvent.SystemStatusChanged -> if(client===link)reportPower(event.status)
                    is CompanionEvent.MediaCapabilitiesChanged -> {
                        lastPlayback=when(event.capabilities.playState) {
                            PlayState.PLAYING -> true
                            PlayState.PAUSED, PlayState.INACTIVE -> false
                            PlayState.UNKNOWN -> null
                        }
                        if(client===link){
                            capability=event.capabilities
                            playback?.invoke(lastPlayback)
                            mediaStatus?.invoke(true,capability)
                        }
                    }
                    is CompanionEvent.TextInputStarted -> textFocus?.invoke(true)
                    CompanionEvent.TextInputStopped -> textFocus?.invoke(false)
                    else -> Unit
                }
            }
        }
        runBlocking { link.ensureConnected() }
        monitor=CoroutineScope(Dispatchers.IO).launch(start=CoroutineStart.UNDISPATCHED){
            link.state.collect { state ->
                if(client===link){
                    val ready=state==com.jrs8205.appletvremote.protocol.companion.ConnectionState.Ready
                    if(!ready){capability=null;lastPlayback=null}
                    mediaStatus?.invoke(ready,capability)
                }
            }
        }
        return TransportConnectOutcome.Connected(UUID.randomUUID().toString())
    }

    override fun connect(endpoint: AppleTvEndpoint): TransportConnectOutcome {
        disconnect()
        target = endpoint
        return try {
            val saved = store.load(endpoint.name)
            if (saved != null) return establish(endpoint, saved)
            if(!allowSetup) return TransportConnectOutcome.Failed(DisconnectReason.PAIRING_REJECTED)
            val identity = ControllerIdentity(UUID.randomUUID().toString(),
                Ed25519KeyPair.generate(SecureRandomSource), "TapRemote")
            val socket = CompanionConnection(PlainSocketConnector, endpoint.host, endpoint.port)
            channel = socket
            val setup = PairingSession(socket, identity, SecureRandomSource)
            attempt = setup
            runBlocking { socket.open(); setup.start() }
            TransportConnectOutcome.PinRequired
        } catch (e: Exception) {
            disconnect()
            TransportConnectOutcome.Failed(if (e is PairingException) DisconnectReason.PAIRING_REJECTED
                else DisconnectReason.CONNECTION_LOST)
        }
    }

    override fun submitPin(pin: CharArray): TransportConnectOutcome {
        var paired = false
        return try {
            val tv = checkNotNull(target)
            val keys = runBlocking { checkNotNull(attempt).finish(String(pin)) }
            paired = true
            disconnect()
            store.save(tv.name, keys)
            establish(tv, keys)
        } catch (_: Exception) {
            disconnect()
            TransportConnectOutcome.Failed(if (paired) DisconnectReason.CONNECTION_LOST else DisconnectReason.PAIRING_REJECTED)
        } finally {
            pin.fill('\u0000')
        }
    }

    override fun sendKeyEvent(key: RemoteKey, action: KeyAction): Boolean {
        val link = client ?: return false
        return try {
            val button = HidButton.valueOf(key.name)
            runBlocking { link.hid(button, action == KeyAction.PRESS) }
            true
        } catch (_: Exception) {
            disconnect()
            listener?.invoke(DisconnectReason.CONNECTION_LOST)
            false
        }
    }

    private fun active() = checkNotNull(client)

    fun applications(): List<Pair<String,String>> = runBlocking {
        active().connected().request("FetchLaunchableApplicationsEvent").entries.mapNotNull {
            val id = it.key as? String ?: return@mapNotNull null
            val title = it.value as? String ?: return@mapNotNull null
            id to title
        }
    }

    fun launch(id:String,onAccepted:(String)->Unit={}){
        runBlocking{active().connected().request("_launchApp",mapOf("_bundleID" to id))}
        onAccepted(id)
    }

    fun type(text: String) = runBlocking { active().sendText(text, replace = false) }
    fun glide(phase: Int, x: Int, y: Int) = runBlocking {
        val step = when (phase) {
            1 -> TouchPhase.PRESS
            3 -> TouchPhase.HOLD
            else -> TouchPhase.RELEASE
        }
        active().touch(step, x, y)
    }
    fun play(start:Boolean) = runBlocking { active().media(if(start) MediaCommand.PLAY else MediaCommand.PAUSE) }
    internal fun changeItem(next:Boolean)=runBlocking {
        active().media(if(next)MediaCommand.NEXT else MediaCommand.PREVIOUS)
    }
    fun skip(seconds: Double) = runBlocking { active().skip(seconds) }
    // Check again after the network round trip. The user may have cancelled
    // or selected a different TV while the app was verifying its connection.
    internal fun timedCommand(pause:Boolean,claim:()->Boolean):Boolean = runBlocking {
        val link=active()
        val status=link.fetchAttentionState()
        if(status==SystemStatus.ASLEEP || !claim())return@runBlocking false
        if(pause)link.media(MediaCommand.PAUSE) else {
            link.pressButton(HidButton.SLEEP)
            reportPower(SystemStatus.ASLEEP)
        }
        true
    }
    fun sleepTv() = runBlocking { active().pressButton(HidButton.SLEEP);reportPower(SystemStatus.ASLEEP) }
    fun wakeTv() = runBlocking { active().pressButton(HidButton.WAKE) }
    fun mute() = runBlocking { active().pressButton(HidButton.MUTE) }

    override fun disconnect() {
        val previous=client
        client=null
        monitor?.cancel();monitor=null
        capability=null
        mediaStatus?.invoke(false,capability)
        events?.cancel();events=null;lastPlayback=null
        attempt = null
        target = null
        runBlocking {
            try { channel?.close() } catch (_: Exception) {} finally { channel = null }
            try { previous?.disconnect() } catch (_: Exception) {}
        }
    }
}
