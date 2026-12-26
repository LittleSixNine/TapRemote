package com.tapremote.android

import com.jrs8205.appletvremote.protocol.companion.FakeAppleTv
import com.jrs8205.appletvremote.protocol.pairing.Credentials

object LoopbackTest {
    @JvmStatic fun main(args: Array<String>) {
        val saved = object : PairStore {
            val data = mutableMapOf<String,Credentials>()
            override fun load(name: String) = data[name]
            override fun save(name: String, credentials: Credentials) { data[name] = credentials }
        }
        FakeAppleTv().use { tv ->
            val endpoint = AppleTvEndpoint("test", "Test", "127.0.0.1", tv.port)
            fun remote() = SingleAppleTvRemoteController(endpoint, CompanionLink(saved))
            val background=CompanionLink(saved)
            background.allowPairing(false)
            check(background.connect(endpoint) is TransportConnectOutcome.Failed)
            val first = remote()
            check(first.connect() is ConnectionState.AwaitingPin)
            check(first.submitPin("3939".toCharArray()) is PinSubmitResult.Verified)
            check(first.tapKey(RemoteKey.SELECT) is RemoteCommandResult.Accepted)
            check(tv.awaitMessage("_hidC").content["_hBtS"] == 1L)
            check(tv.awaitMessage("_hidC", skip=1).content["_hBtS"] == 2L)
            first.disconnect()
            val second = remote()
            check(second.connect() is ConnectionState.Connected)
            check(second.tapKey(RemoteKey.MENU) is RemoteCommandResult.Accepted)
            check(tv.awaitMessage("_hidC", skip=3).content["_hidC"] == 5L)
            second.disconnect()
            tv.responder = { cmd, _ -> if (cmd == "FetchLaunchableApplicationsEvent")
                linkedMapOf("org.example.demo" to "Demo","org.example.a" to "Alpha","org.example.z" to "Zulu") else tv.defaultReply(cmd) }
            val link = CompanionLink(saved)
            check(link.connect(endpoint) is TransportConnectOutcome.Connected)
            link.checkConnection()
            val events = java.util.concurrent.LinkedBlockingQueue<Boolean>()
            link.playback={if(it!=null)events.offer(it)}
            for ((flags,expected) in listOf(2L to true,1L to false)) {
                tv.sendEvent("_iMC",mapOf("_mcF" to flags))
                check(events.poll(3,java.util.concurrent.TimeUnit.SECONDS)==expected)
                check(link.lastPlayback==expected)
            }
            println("PASS encrypted playing and paused events")
            val apps=link.applications()
            check(apps.map{it.second}==listOf("Demo","Alpha","Zulu"))
            val order=AppOrder.moved(apps,2,0)
            check(order==listOf(apps[2],apps[0],apps[1]))
            val keys=order.map{it.first}
            val installed=listOf("new" to "New",apps[1],apps[2])
            check(AppOrder.arrange(installed,AppOrder.DEFAULT,keys)==listOf(apps[2],apps[1],installed[0]))
            check(AppOrder.arrange(apps,AppOrder.DEFAULT,listOf(keys[0]))==listOf(apps[2],apps[1],apps[0]))
            check(AppOrder.moved(order,0,2)==apps)
            check(AppOrder.orderKey("A")!=AppOrder.orderKey("B"))
            val apple="com.apple.TVWatchList" to "TV"
            val all=apps+apple
            check(AppOrder.arrange(all,AppOrder.DEFAULT,emptyList())==listOf(apple,apps[1],apps[0],apps[2]))
            check(AppOrder.arrange(all,AppOrder.DEFAULT,keys)==order+apple)
            val original=AppOrder.Sections(all.map{it.first},emptyList())
            val hidden=original.drop(apple.first,true,0).drop(keys[0],true,0)
            check(hidden.hidden==listOf(keys[0],apple.first))
            for(mode in listOf(AppOrder.DEFAULT,AppOrder.FREQUENCY)){
                val visible=AppOrder.arrange(all,mode,keys,hidden.hidden.toSet())
                check(visible.map{it.first}.toSet()==hidden.shown.toSet())
                check(AppOrder.arrange(all,mode,keys,original.shown.toSet()).isEmpty())
            }
            val restored=hidden.drop(keys[0],false,2).drop(apple.first,false,999)
            check(restored==original)
            check(hidden.drop("unknown",false,0)==hidden)
            check(AppOrder.hiddenKey("A")!=AppOrder.hiddenKey("B"))
            println("PASS Apple TV first, hide in every mode, restore, and independent TV keys")
            println("PASS TV wire order, alphabetical and saved modes, moves, old pins, install and removal")
            val app = apps.first()
            check(app.second == "Demo")
            val accepted=mutableListOf<String>()
            link.launch(app.first){accepted.add(it)}
            check(accepted==listOf(app.first))
            check(tv.awaitMessage("_launchApp").content["_bundleID"] == "org.example.demo")
            link.skip(-10.0)
            check(tv.awaitMessage("_mcc").content["_skpS"] == -10.0)
            link.skip(30.0)
            check(tv.awaitMessage("_mcc",skip=1).content["_skpS"] == 30.0)
            link.play(true)
            link.play(false)
            check(tv.awaitMessage("_mcc",skip=2).content["_mcc"] == 1L)
            check(tv.awaitMessage("_mcc",skip=3).content["_mcc"] == 2L)
            link.changeItem(false)
            link.changeItem(true)
            check(tv.awaitMessage("_mcc",skip=4).content["_mcc"]==4L)
            check(tv.awaitMessage("_mcc",skip=5).content["_mcc"]==3L)
            println("PASS distinct previous and next track commands")
            check(runCatching { link.type("test") }.isFailure)
            link.glide(1,100,200)
            link.glide(3,270,320)
            link.glide(4,270,320)
            for ((index,phase) in listOf(1L,3L,4L).withIndex()) {
                check(tv.awaitMessage("_hidT",skip=index).content["_tPh"]==phase)
            }
            println("PASS touch press, movement and release")
            link.disconnect()
            check(runCatching{link.launch(app.first){accepted.add(it)}}.isFailure)
            check(accepted==listOf(app.first))
            println("PASS only accepted launches contribute to usage")
            AppOrderTest.run()
            FakeAppleTv().use { other ->
                val b = SingleAppleTvRemoteController(AppleTvEndpoint("B","Second","127.0.0.1",other.port), CompanionLink(saved))
                check(b.connect() is ConnectionState.AwaitingPin)
                check(b.submitPin("3939".toCharArray()) is PinSubmitResult.Verified)
                for((index,key) in listOf(RemoteKey.VOLUME_DOWN,RemoteKey.VOLUME_UP).withIndex()){
                    check(b.tapKey(key) is RemoteCommandResult.Accepted)
                    for(phase in 0..1){
                        val event=other.awaitMessage("_hidC",skip=index*2+phase).content
                        check(event["_hidC"]==if(index==0)9L else 8L)
                        check(event["_hBtS"]==phase+1L)
                    }
                }
                println("PASS volume down and up each send one press and release after pairing")
                b.disconnect()
                check(background.connect(endpoint) is TransportConnectOutcome.Connected)
                background.skip(-5.0)
                check(tv.awaitMessage("_mcc",skip=6).content["_skpS"] == -5.0)
                check(other.messages.none {it.name=="_mcc"})
                check(!background.timedCommand(false){false})
                tv.responder={name,_->if(name=="FetchAttentionState")mapOf("state" to 1L) else tv.defaultReply(name)}
                check(!background.timedCommand(false){error("already asleep")})
                tv.responder={name,_->tv.defaultReply(name)}
                check(background.timedCommand(true){true})
                check(tv.awaitMessage("_mcc",skip=7).content["_mcc"]==2L)
                check(background.timedCommand(false){true})
                check(tv.awaitMessage("_hidC",skip=4).content["_hidC"]==12L)
                check(tv.awaitMessage("_hidC",skip=5).content["_hBtS"]==2L)
                check(tv.messages.count{it.name=="_hidC"}==6)
                println("PASS timer cancellation, already asleep guard, explicit pause and single sleep after verified reconnect")
                background.disconnect()
                check(b.connect() is ConnectionState.Connected)
                b.disconnect()
            }
            println("PASS separate TV credentials, verified-only reconnect, isolated controls, play/pause and signed skips")
            println("PASS launch, skip and no text focus")
            println("PASS local Companion pairing, encrypted HID down/up, saved-session verification")
        }
    }
}
