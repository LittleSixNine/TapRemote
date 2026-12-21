package com.tapremote.android

import com.dd.plist.*
import com.jrs8205.appletvremote.protocol.crypto.*
import com.jrs8205.appletvremote.protocol.pairing.*
import java.io.*
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.UUID
import kotlin.concurrent.thread

private const val MAX_FRAME=2*1024*1024
private fun DataInputStream.exact(n:Int)=ByteArray(n).also(::readFully)
private fun dict(vararg fields:Pair<String,Any>)=NSDictionary().apply {
    fields.forEach { (key,value)->put(key,value) }
}
private fun NSDictionary.encode()=BinaryPropertyListWriter.writeToArray(this)
private fun ByteArray.plist()=BinaryPropertyListParser.parse(this) as NSDictionary
private fun NSDictionary.port(key:String)=objectForKey(key).toString().toInt().also { require(it in 1..65535) }
private fun uuid()=UUID.randomUUID().toString().uppercase()

// HAP uses four zero bytes followed by a little-endian 64-bit counter.
// Companion uses a different byte layout. Each socket has separate RX and TX counters.
private fun hapNonce(counter:Long)=ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
    .putInt(0).putLong(counter).array()

internal class AirResponse(val code:Int):IOException()

internal class DetailRetry {
    private var delay=2L
    var waiting=false
        private set
    private var networkRetry=false
    fun reset(){waiting=false;networkRetry=false;delay=2}
    fun wake():Boolean {
        if(!waiting || !networkRetry)return false
        resume()
        return true
    }
    fun failed(error:Exception):Long? {
        waiting=true
        networkRetry=false
        if(error is PairingException.CredentialsRejected || error is PairingException.SignatureInvalid ||
            error is PairingException.WrongPin || error is PairingException.MaxTries ||
            error is PairingException.MaxPeers || error is java.security.GeneralSecurityException ||
            (error is AirResponse && error.code in listOf(401,403,470)))return null
        networkRetry=error is IOException && error !is AirResponse
        val seconds=maxOf(delay,(error as? PairingException.Backoff)?.retryDelaySeconds?.toLong()?:0)
        delay=minOf(60,delay*2)
        return seconds
    }
    fun resume(){waiting=false}
}


internal class AirStream(input:InputStream,private val output:OutputStream) {
    private val raw=DataInputStream(input.buffered())
    var source=raw
        private set
    private var writer:ChaChaBox?=null
    private var tx=0L
    fun secure(keys:SessionKeys){
        writer=ChaChaBox(keys.encryptKey)
        val reader=ChaChaBox(keys.decryptKey)
        source=DataInputStream(object:InputStream(){
            var rx=0L
            var block=ByteArrayInputStream(ByteArray(0))
            override fun read():Int {
                // The 1024-byte chunk size is our transmit policy. The peer supplies
                // a bounded unsigned 16-bit length. Authenticate even empty records.
                while(block.available()==0){
                    val aad=raw.exact(2)
                    val size=(aad[0].toInt() and 255) or ((aad[1].toInt() and 255) shl 8)
                    val plain=reader.open(hapNonce(rx),raw.exact(size+16),aad)
                    rx++
                    block=ByteArrayInputStream(plain)
                }
                return block.read()
            }
            override fun read(b:ByteArray,off:Int,len:Int):Int {
                if(len==0)return 0
                b[off]=read().toByte()
                return 1+if(len>1 && block.available()>0)block.read(b,off+1,len-1) else 0
            }
        })
    }
    @Synchronized fun write(bytes:ByteArray){
        val box=writer
        if(box==null)output.write(bytes)
        else for(i in bytes.indices step 1024){
            val n=minOf(1024,bytes.size-i)
            val aad=byteArrayOf(n.toByte(),(n shr 8).toByte())
            output.write(aad)
            output.write(box.seal(hapNonce(tx++),bytes.copyOfRange(i,i+n),aad))
        }
        output.flush()
    }
    fun readPacket(event:Boolean=false):ByteArray {
        val header=StringBuilder()
        while(!header.endsWith("\r\n\r\n")){
            require(header.length<16384)
            header.append(source.readUnsignedByte().toChar())
        }
        val lines=header.toString().split("\r\n")
        if(!event){
            val code=lines.first().split(' ').getOrNull(1)?.toIntOrNull()?:error("Invalid response")
            if(code!=200)throw AirResponse(code)
        }
        fun field(key:String)=lines.firstOrNull { it.startsWith(key+":",true) }?.substringAfter(':')?.trim()
        val size=field("Content-Length")?.toInt()?:0
        require(size in 0..MAX_FRAME)
        val body=source.exact(size)
        if(event){
            val seq=field("CSeq")?.toIntOrNull()?:0
            write("RTSP/1.0 200 OK\r\nCSeq: $seq\r\nAudio-Latency: 0\r\nContent-Length: 0\r\n\r\n".toByteArray())
        }
        return body
    }
    fun post(path:String,data:Map<String,Any?> = emptyMap()):Map<String,Any?> {
        val bytes=data["_pd"] as? ByteArray ?:ByteArray(0)
        write(("POST /$path HTTP/1.1\r\nUser-Agent: AirPlay/320.20\r\nConnection: keep-alive\r\n"+
            "X-Apple-HKP: 3\r\nContent-Type: application/octet-stream\r\nContent-Length: "+bytes.size+"\r\n\r\n").toByteArray()+bytes)
        return mapOf("_pd" to readPacket())
    }
}

// Explicit pair setup is separate from passive, read-only reconnects.
internal class AirPlayMedia(private val host:String,private val port:Int=7000):Closeable {
    @Volatile var stage="AirPlay"
        private set
    @Volatile var rejected:String?=null
        private set
    @Volatile var backgroundError:Exception?=null
        private set
    private val sockets=mutableListOf<Socket>()
    @Volatile private var closed=false
    @Volatile private var commands:MediaUpdates?=null

    fun seek(item:NowPlaying,seconds:Double,result:java.util.concurrent.CompletableFuture<Boolean>){
        check(!closed)
        checkNotNull(commands).seek(item,seconds,result)
    }
    private lateinit var control:AirStream
    private lateinit var setup:PairSetup
    private lateinit var challenge:Map<String,Any?>
    private fun connect(port:Int,timeout:Int=6000):AirStream {
        val socket=Socket()
        synchronized(sockets){check(!closed);sockets.add(socket)}
        socket.connect(InetSocketAddress(host,port),4000)
        socket.soTimeout=timeout
        socket.tcpNoDelay=true
        return AirStream(socket.getInputStream(),socket.getOutputStream().buffered())
    }
    override fun close(){
        synchronized(sockets){
            closed=true
            commands=null
            sockets.forEach { runCatching { it.close() } }
        }
    }
    fun begin(){
        control=connect(port)
        val identity=ControllerIdentity(uuid(),Ed25519KeyPair.generate(SecureRandomSource),"TapRemote")
        setup=PairSetup(identity,SecureRandomSource)
        control.post("pair-pin-start")
        challenge=control.post("pair-setup",setup.m1())
    }
    fun finish(pin:String):Credentials {
        require(pin.matches(Regex("[0-9]{4}")))
        val m4=control.post("pair-setup",setup.m3(challenge,pin))
        return setup.finish(control.post("pair-setup",setup.m5(m4)))
    }
    private fun background(name:String,work:()->Unit)=thread(name=name,isDaemon=true){
        try {work()}catch(e:Exception){
            synchronized(sockets){
                if(!closed){
                    backgroundError=e
                    stage=name.removePrefix("TapRemote ")
                    close()
                }
            }
        }
    }
    fun listen(keys:Credentials,ready:()->Unit,publish:(NowPlaying?)->Unit){
        control=connect(port)
        stage="Pair-Verify"
        val verify=PairVerify(keys,SecureRandomSource)
        val m2=control.post("pair-verify",verify.m1())
        val m4=control.post("pair-verify",verify.m3(m2))
        control.secure(verify.finish(m4,"Control-Salt","Control-Write-Encryption-Key","Control-Read-Encryption-Key"))
        val random=SecureRandom()
        val local=sockets.first().localAddress.hostAddress
        val url="rtsp://$local/"+(random.nextInt() and Int.MAX_VALUE)
        val client=keys.controller.pairingId.replace("-","").take(16).uppercase()
        val mac="02:"+client.takeLast(10).chunked(2).joinToString(":")
        var sequence=0
        fun rtsp(method:String,uri:String=url,body:ByteArray=ByteArray(0)):ByteArray {
            val header="$method $uri RTSP/1.0\r\nCSeq: "+(++sequence)+"\r\nUser-Agent: AirPlay/550.10\r\n"+
                "DACP-ID: $client\r\nClient-Instance: $client\r\nActive-Remote: 1\r\n"+
                (if(body.isEmpty())"" else "Content-Type: application/x-apple-binary-plist\r\n")+
                "Content-Length: "+body.size+"\r\n\r\n"
            control.write(header.toByteArray()+body)
            return control.readPacket()
        }
        stage="RTSP SETUP"
        val eventPort=rtsp("SETUP",body=dict("isRemoteControlOnly" to true,"osName" to "Android",
            "sourceVersion" to "550.10","timingProtocol" to "None","model" to "Android",
            "deviceID" to mac,"osVersion" to "1","osBuildVersion" to "1","macAddress" to mac,
            "sessionUUID" to uuid(),"name" to "TapRemote").encode()).plist().port("eventPort")
        stage="Events"
        val events=connect(eventPort,0)
        events.secure(verify.finish(m4,"Events-Salt","Events-Read-Encryption-Key","Events-Write-Encryption-Key"))
        background("TapRemote events"){while(!closed)events.readPacket(true)}
        stage="RTSP RECORD"
        rtsp("RECORD")
        val seed=random.nextLong() and Long.MAX_VALUE
        val streams=NSArray(1)
        streams.setValue(0,dict("controlType" to 2,"channelID" to uuid(),"seed" to seed,
            "clientUUID" to uuid(),"type" to 130,"wantsDedicatedSocket" to true,
            "clientTypeUUID" to "1910A70F-DBC0-4242-AF95-115DB30604E1"))
        stage="RTSP DataStream"
        val result=rtsp("SETUP",body=dict("streams" to streams).encode()).plist()
        val dataPort=((result.objectForKey("streams") as NSArray).objectAtIndex(0) as NSDictionary).port("dataPort")
        stage="DataStream"
        val data=connect(dataPort,10000)
        val dataSocket=sockets.last()
        data.secure(verify.finish(m4,"DataStream-Salt$seed","DataStream-Output-Encryption-Key","DataStream-Input-Encryption-Key"))
        background("TapRemote feedback"){
            while(!closed){Thread.sleep(2000);if(!closed)rtsp("POST","/feedback")}
        }
        var seq=0x100000000L+(random.nextInt() and Int.MAX_VALUE)
        fun frame(number:Long,body:ByteArray?=null){
            val header=ByteBuffer.allocate(32).putInt(32+(body?.size?:0))
            header.put((if(body==null)"rply" else "sync").toByteArray())
            header.position(16)
            if(body==null)header.putInt(0) else header.put("comm".toByteArray())
            header.putLong(number)
            data.write(header.array()+(body?:ByteArray(0)))
        }
        stage="MRP DeviceInfo"
        val updates=MediaUpdates({ message->
            synchronized(data){
                frame(seq++,dict("params" to dict("data" to NSData(frameMessage(message)))).encode())
            }
        },publish)
        updates.start(keys.controller.pairingId)
        while(!closed){
            stage=if(updates.subscribed)"MRP header" else "MRP DeviceInfo"
            val header=ByteBuffer.wrap(data.source.exact(32))
            val size=header.int
            require(size in 32..8*1024*1024)
            stage="MRP payload"
            // Drain oversized artwork without allocating a multi-megabyte protobuf.
            if(size>MAX_FRAME){
                val scratch=ByteArray(8192)
                var left=size-32
                while(left>0){
                    val chunk=minOf(left,scratch.size)
                    data.source.readFully(scratch,0,chunk)
                    left-=chunk
                }
                if(header.int==0x73796e63)frame(header.getLong(20))
                rejected="MRP > 2 MiB"
                continue
            }
            val body=data.source.exact(size-32)
            if(header.int==0x73796e63)frame(header.getLong(20))
            if(body.isEmpty())continue
            stage="MRP plist"
            val envelope=try{BinaryPropertyListParser.parse(body) as? NSDictionary}
                catch(_:IllegalArgumentException){null}
                catch(_:PropertyListFormatException){null}
            if(envelope==null){rejected=stage;continue}
            val params=envelope.objectForKey("params") as? NSDictionary ?: continue
            val bytes=(params.objectForKey("data") as? NSData)?.bytes()?:continue
            stage="MRP protobuf"
            if(updates.receive(bytes)>0)rejected=stage
            if(updates.subscribed && dataSocket.soTimeout!=0){
                commands=updates
                dataSocket.soTimeout=0
                stage="MRP"
                ready()
            }
        }
    }
}
