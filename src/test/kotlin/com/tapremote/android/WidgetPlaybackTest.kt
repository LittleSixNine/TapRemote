package com.tapremote.android

import com.jrs8205.appletvremote.protocol.pairing.FakeAccessory
import com.jrs8205.appletvremote.protocol.pairing.SessionKeys
import java.io.*
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.FutureTask
import kotlin.concurrent.thread

internal fun testWidgetPlayback(){
    val out=ByteArrayOutputStream()
    val keys=SessionKeys(ByteArray(32){1},ByteArray(32){2})
    val writer=AirStream(ByteArrayInputStream(ByteArray(0)),out)
    writer.secure(keys)
    val payload=ByteArray(3075){it.toByte()}
    writer.write(payload)
    fun read(bytes:ByteArray):ByteArray {
        val stream=AirStream(ByteArrayInputStream(bytes),ByteArrayOutputStream())
        stream.secure(SessionKeys(keys.decryptKey,keys.encryptKey))
        return ByteArray(payload.size).also { stream.source.readFully(it) }
    }
    // JDK implementation independent of the app. Check both directions beyond counter zero.
    val expected=ByteArrayOutputStream()
    for(index in 0..3){
        val offset=index*1024
        val length=minOf(1024,payload.size-offset)
        val aad=byteArrayOf(length.toByte(),(length shr 8).toByte())
        val nonce=ByteArray(12).apply{this[4]=index.toByte()}
        val cipher=javax.crypto.Cipher.getInstance("ChaCha20-Poly1305")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,javax.crypto.spec.SecretKeySpec(keys.encryptKey,"ChaCha20"),
            javax.crypto.spec.IvParameterSpec(nonce))
        cipher.updateAAD(aad)
        expected.write(aad)
        expected.write(cipher.doFinal(payload,offset,length))
    }
    check(out.toByteArray().contentEquals(expected.toByteArray()))
    check(read(expected.toByteArray()).contentEquals(payload))
    // A real AirPlay sender need not split records at our 1024-byte transmit boundary.
    val records=ByteArrayOutputStream()
    val content=ByteArrayOutputStream()
    for((index,n) in listOf(0,31,1025,0,16384,65535,19).withIndex()){
        val plain=ByteArray(n){(it+index).toByte()}
        content.write(plain)
        val aad=byteArrayOf(n.toByte(),(n ushr 8).toByte())
        val nonce=ByteArray(12).apply{this[4]=index.toByte()}
        val cipher=javax.crypto.Cipher.getInstance("ChaCha20-Poly1305")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,javax.crypto.spec.SecretKeySpec(keys.encryptKey,"ChaCha20"),
            javax.crypto.spec.IvParameterSpec(nonce))
        cipher.updateAAD(aad)
        records.write(aad)
        records.write(cipher.doFinal(plain))
    }
    val wire=records.toByteArray()
    val fragmented=object:ByteArrayInputStream(wire){
        override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,17))
    }
    val incoming=AirStream(fragmented,out)
    incoming.secure(SessionKeys(keys.decryptKey,keys.encryptKey))
    val received=ByteArray(content.size())
    incoming.source.readFully(received,0,32)
    incoming.source.readFully(received,32,received.size-32)
    check(received.contentEquals(content.toByteArray()))
    check(runCatching{read(wire.copyOf(100))}.exceptionOrNull() is EOFException)
    for(pos in listOf(2,80)){
        val corrupted=wire.copyOf().apply{this[pos]=(this[pos].toInt() xor 1).toByte()}
        check(runCatching{read(corrupted)}.exceptionOrNull() is com.jrs8205.appletvremote.protocol.crypto.AuthenticationFailedException)
    }
    println("PASS AirPlay incoming records 0..65535, split header, truncated data and invalid tags")
    val hold=PlaybackHold()
    val tv=AppleTvEndpoint("A","TV","192.0.2.1",1234)
    val live=NowPlaying("Film",art=byteArrayOf(1),duration=300.0,elapsed=15.0,playing=true)
    hold.begin(tv,live,100)
    val cached=checkNotNull(hold.read(tv.copy(deviceId="TV"),101))
    check(cached.title=="Film" && cached.art===live.art && cached.playing==true)
    check(cached.position(cached.anchor+20000000000)==cached.elapsed)
    hold.begin(tv,null,29900)
    check(hold.read(tv,30099)===cached && hold.read(tv,30100)==null && hold.expired(tv,30100))
    hold.clear()
    hold.begin(tv,live,40000)
    check(hold.read(tv.copy(host="192.0.2.2"),40001)==null && hold.read(tv,40002)==null)
    hold.begin(tv,live,50000)
    hold.clear()
    check(hold.read(tv,50001)==null && !hold.expired(tv,90000))
    val retry=DetailRetry()
    check(retry.failed(EOFException())==2L && retry.wake() && !retry.wake())
    retry.reset()
    for(seconds in listOf(2L,4L,8L,16L,32L,60L,60L)){
        check(!retry.waiting)
        check(retry.failed(EOFException())==seconds && retry.waiting)
        retry.resume()
    }
    retry.reset()
    check(retry.failed(java.net.SocketTimeoutException())==2L)
    retry.reset()
    check(retry.failed(AirResponse(403))==null && retry.waiting && !retry.wake())
    retry.reset()
    check(!retry.waiting && retry.failed(AirResponse(503))==2L)
    val denied="RTSP/1.0 401 Unauthorized\r\nContent-Length: 0\r\n\r\n"
    val error=runCatching { AirStream(denied.byteInputStream(),out).readPacket() }.exceptionOrNull()
    check(error is AirResponse && error.code==401)
    check(runCatching { read(out.toByteArray().apply{this[4]=(this[4].toInt() xor 1).toByte()}) }.isFailure)

    val sent=mutableListOf<ByteArray>()
    var snapshot:NowPlaying?=null
    val updates=MediaUpdates({sent.add(it)},{snapshot=it})
    fun push(type:Int,field:Int,body:ByteArray)=updates.receive(frameMessage(proto(1 to type,field to body)))
    updates.start("test")
    push(15,20,proto(2 to "TV"))
    check(sent.size==3 && updates.subscribed)
    val client=proto(2 to "id",7 to "App")
    val path=proto(2 to client,3 to proto(1 to "player"))
    push(46,50,proto(1 to client))
    val metadata=proto(1 to "Episode",14 to 120.0,35 to 21.0)
    val art=byteArrayOf(1,2,3)
    val item=proto(1 to "first",2 to metadata,3 to art)
    push(4,9,proto(9 to path,6 to 1,3 to proto(1 to 0,2 to item)))
    val start=checkNotNull(snapshot)
    check(start.title=="Episode" && start.source=="App" && start.art.contentEquals(art))
    check(start.position(start.anchor+5_000_000_000L)==26.0)
    push(4,9,proto(9 to path,6 to 2))
    val pause=checkNotNull(snapshot)
    check(pause.playing==false && pause.position()==pause.position(pause.anchor+10_000_000_000L))
    push(56,60,proto(2 to path,1 to proto(1 to "first",2 to proto(35 to 80.0))))
    check(snapshot?.title=="Episode" && snapshot?.position()==80.0)
    val paused=checkNotNull(snapshot)
    check(runCatching{updates.seek(paused,Double.NaN)}.isFailure)
    check(runCatching{updates.seek(paused,121.0)}.isFailure)
    check(runCatching{updates.seek(paused.copy(itemId="other"),42.5)}.isFailure)
    fun commandReply(error:Int){
        val command=sent.last()
        val token=command.copyOfRange(4,40).decodeToString()
        check(command.take(4)==listOf<Byte>(8,1,18,36))
        updates.receive(frameMessage(proto(1 to 2,2 to token,7 to proto(1 to error))))
    }
    val expired=java.util.concurrent.CompletableFuture.completedFuture(false)
    check(!updates.seek(paused,42.5,expired).getNow(true) && sent.size==3)
    val seek=updates.seek(paused,42.5)
    // Extension 6, command 45, options field 9, little-endian double 42.5.
    check(sent.last().takeLast(15)==listOf<Byte>(50,13,8,45,18,9,73,0,0,0,0,0,64,69,64))
    commandReply(0)
    check(!seek.isDone && snapshot?.position()==80.0)
    push(56,60,proto(2 to path,1 to proto(1 to "first",2 to proto(35 to 80.0))))
    check(!seek.isDone)
    push(56,60,proto(2 to path,1 to proto(1 to "first",2 to proto(35 to 42.5))))
    check(seek.getNow(false) && snapshot?.position()==42.5)
    val rejected=updates.seek(paused,90.0)
    commandReply(10)
    check(!rejected.getNow(true) && snapshot?.position()==42.5)
    val superseded=updates.seek(paused,100.0)
    push(4,9,proto(9 to path,6 to 1,3 to proto(1 to 0,2 to proto(1 to "live",2 to proto(1 to "News")))))
    check(snapshot?.title=="News" && snapshot?.position()==null && snapshot?.art==null && sent.size==7 && !superseded.getNow(true))
    push(46,50,proto(1 to proto(2 to "other")))
    check(snapshot==null)
    check(updates.receive(byteArrayOf(127,8,1))==1)
    val legacy=proto(1 to 4,9 to proto(9 to path,6 to 1,1 to proto(9 to "Movie",3 to 180.0,4 to 22.0)))
    push(46,50,proto(1 to client))
    val extension=proto(1 to 99,400000000 to 1)
    val bad=frameMessage(byteArrayOf(0,0,0))
    check(updates.receive(frameMessage(extension)+bad+frameMessage(legacy))==1)
    check(snapshot?.title=="Movie" && snapshot?.duration==180.0 && snapshot?.art==null)
    check(updates.receive(legacy)==0)
    check(updates.receive(frameMessage(proto(1 to 4,9 to byteArrayOf(0)))+frameMessage(legacy))==1)
    check(snapshot?.title=="Movie")

    // Inactive clients can publish first. A later selection must surface the cached item.
    val otherClient=proto(2 to "other",7 to "Film app")
    fun pathFor(name:String)=proto(2 to otherClient,3 to proto(1 to name))
    val mainPath=pathFor("MediaRemote-DefaultPlayer")
    val adPath=pathFor("preview")
    fun record(id:String,title:String)=proto(1 to id,2 to proto(1 to title,7 to "Artist",6 to "Album",
        14 to 3601.0,35 to 80.0,80 to id))
    fun queueState(route:ByteArray,location:Int,vararg items:ByteArray){
        val fields=items.map{2 to it}.toTypedArray()
        push(4,9,proto(9 to route,6 to 2,3 to proto(1 to location,*fields)))
    }
    queueState(mainPath,1,record("a","First"),record("b","Second"))
    queueState(adPath,0,record("ad","Trailer"))
    check(snapshot?.title=="Movie")
    push(46,50,proto(1 to otherClient))
    check(snapshot?.title=="Second" && snapshot?.artist=="Artist" && snapshot?.album=="Album")
    check(snapshot?.clock()=="01:20 / 1:00:01" && snapshot?.provider=="Film app")
    fun requestId()=Regex("[A-F0-9-]{36}").find(sent.last().decodeToString())!!.value
    val oldId=requestId()
    push(56,60,proto(2 to mainPath,1 to proto(1 to "b",2 to proto(35 to 99.0))))
    check(snapshot?.title=="Second" && snapshot?.position()==99.0)
    push(47,51,proto(1 to adPath))
    check(snapshot?.title=="Trailer")
    push(47,51,proto(1 to mainPath))
    check(snapshot?.title=="Second")
    queueState(mainPath,2,record("c","Third"))
    val newId=requestId()
    check(newId!=oldId && snapshot?.title=="Third")
    fun coverReply(token:String){
        val q=proto(2 to proto(3 to art))
        updates.receive(frameMessage(proto(1 to 4,2 to token,9 to proto(3 to q))))
    }
    coverReply(oldId)
    check(snapshot?.art==null)
    coverReply(newId)
    check(snapshot?.art.contentEquals(art))
    push(57,61,proto(2 to mainPath,1 to proto(1 to "c",3 to byteArrayOf(9))))
    check(snapshot?.art.contentEquals(byteArrayOf(9)) && snapshot?.title=="Third")
    push(55,59,proto(1 to proto(2 to "other",7 to "Updated app")))
    check(snapshot?.source=="Updated app")
    push(54,58,proto(1 to mainPath))
    check(snapshot?.title=="Trailer")
    push(53,57,proto(1 to otherClient))
    check(snapshot==null)
    val partial=NowPlaying(source="TV app",elapsed=20.0,duration=100.0)
    val source=partial.copy(source="MVision",appId="example.player",itemId="one",artist="Author")
    check(source.headline=="MVision" && source.copy(title="Film").headline=="Film")
    check(listOf(68,92,130,164,196).map{showTimeline(widgetRows(it),source.position())}==
        listOf(false,true,true,true,true))
    check(!showTimeline(2,source.copy(duration=null).position()))
    check(!source.sameItem(source.copy(itemId="two")))
    check(!source.sameItem(source.copy(appId="other.player")))
    check(!source.sameItem(source.copy(title="Next")))
    println("PASS widget seek, media identity and source fallback")
    check(partial.secondary(false)=="00:20 / 01:40")
    check(partial.copy(title="Film").secondary(false)=="00:20 / 01:40 · TV app")
    check(partial.copy(title="Film").secondary(true)=="TV app")
    check(partial.hasDetails && partial.headline=="TV app" && partial.clock()=="00:20 / 01:40")
    check(!NowPlaying(playing=true).hasDetails)
    check(listOf(48,92,110,164,200,0).map(::widgetRows)==listOf(1,2,2,3,3,2))
    push(46,50,proto(1 to otherClient))
    queueState(mainPath,0,record("one","Episode 1"),record("two","Episode 2"))
    push(56,60,proto(2 to mainPath,1 to proto(1 to "two",2 to proto(1 to "Updated episode"))))
    check(snapshot?.title=="Episode 1")
    push(4,9,proto(9 to mainPath,3 to proto(1 to 1)))
    check(snapshot?.title=="Updated episode" && snapshot?.artist=="Artist")
    push(4,9,proto(9 to mainPath,6 to 3))
    check(snapshot==null)
    for(side in listOf(160,320)){
        for((w,h) in listOf(1920 to 1080,600 to 900,512 to 512,1001 to 333,333 to 1001)){
            val fit=CoverFit(w,h,side)
            val width=side-2*fit.left
            val height=side-2*fit.top
            check(fit.left>=0 && fit.top>=0 && maxOf(width,height)==side.toFloat())
            check(kotlin.math.abs(width-w*fit.scale)<0.001f && kotlin.math.abs(height-h*fit.scale)<0.001f)
            check(fit.radius>0f && fit.radius<minOf(width,height)*0.1f)
        }
    }
    println("PASS centered landscape, portrait and square covers, bounded corners in widget and preview")
    println("PASS active player, partial updates, cover correlation, removal, clocks and widget sizes")

    // Exercise the four HTTP exchanges, including the Apple TV accessory signature.
    val address=InetAddress.getLoopbackAddress()
    ServerSocket(0,1,address).use { server->
        server.soTimeout=5000
        val tv=FakeAccessory()
        val task=FutureTask<Unit>{
            server.accept().use { socket->
                socket.soTimeout=5000
                val input=DataInputStream(socket.getInputStream())
                val output=socket.getOutputStream()
                repeat(4){ index->
                    val header=StringBuilder()
                    while(!header.endsWith("\r\n\r\n"))header.append(input.readUnsignedByte().toChar())
                    check(header.startsWith(if(index==0)"POST /pair-pin-start " else "POST /pair-setup "))
                    val size=header.toString().substringAfter("Content-Length: ").substringBefore("\r").toInt()
                    val request=mapOf("_pd" to ByteArray(size).also { input.readFully(it) })
                    val response=when(index){
                        // FakeAccessory expects the Companion envelope around the same HAP bytes.
                        1->tv.handleSetupM1(request+("_pwTy" to 1))
                        2->tv.handleSetupM3(request)
                        3->tv.handleSetupM5(request)
                        else->emptyMap<String,Any>()
                    }
                    val data=response["_pd"] as? ByteArray ?:ByteArray(0)
                    output.write(("HTTP/1.1 200 OK\r\nContent-Length: "+data.size+"\r\n\r\n").toByteArray()+data)
                }
            }
        }
        thread(isDaemon=true){task.run()}
        AirPlayMedia(address.hostAddress,server.localPort).use {
            it.begin()
            check(it.finish("3939").accessoryPublicKey.contentEquals(tv.publicKey))
        }
        task.get()
    }
}
