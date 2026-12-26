package com.tapremote.android

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.CompletableFuture
import kotlin.math.abs

internal data class NowPlaying(
    val title:String="", val source:String="", val art:ByteArray?=null,
    val duration:Double?=null, val elapsed:Double?=null, val playing:Boolean?=null,
    val speed:Double=1.0, val anchor:Long=System.nanoTime(),
    val artist:String="", val album:String="", val appId:String="", val itemId:String="",
    val commands:Map<Int,Boolean> = emptyMap(), val music:Boolean=false,
    val rateKnown:Boolean=false, val mediaTypeKnown:Boolean=false, val identity:Any?=null
) {
    val hasDetails get()=title.isNotBlank() || artist.isNotBlank() || album.isNotBlank() ||
        art!=null || duration!=null || elapsed!=null
    val provider get()=source.ifBlank { appId }
    val headline get()=title.ifBlank {
        if(art==null && provider.isNotBlank())provider else album.ifBlank { artist.ifBlank { provider } }
    }

    fun sameItem(other:NowPlaying)=identity===other.identity && appId==other.appId && itemId==other.itemId &&
        title==other.title && duration==other.duration

    fun secondary(expanded:Boolean):String {
        val extra=listOf(artist,provider,album).firstOrNull { it.isNotBlank() && it!=headline }
        val timing=if(expanded && position()!=null)"" else clock()
        return listOfNotNull(timing.takeIf{it.isNotBlank()},extra).joinToString(" · ")
    }

    fun clock():String{
        val current=position()?:elapsed
        if(current==null && duration==null)return ""
        return (current?.let(::mediaTime)?:"—")+" / "+(duration?.let(::mediaTime)?:"—")
    }

    fun position(now:Long=System.nanoTime()):Double? {
        val length=duration?.takeIf { it.isFinite() && it>0 } ?: return null
        val start=elapsed?.takeIf { it.isFinite() && it>=0 } ?: return null
        val delta=if(playing==true) (now-anchor).coerceAtLeast(0)/1e9*speed else 0.0
        return (start+delta).coerceIn(0.0,length)
    }
    fun state(active:Boolean?)=if(active==playing || active==null)this
        else copy(playing=active,elapsed=position()?:elapsed,anchor=System.nanoTime())
}

// Discovery and the saved device list use different deviceId formats.
internal fun AppleTvEndpoint?.matchesTv(other:AppleTvEndpoint?)=
    this!=null && other!=null && name==other.name && host==other.host && port==other.port

// Display-only. Never let a cached item authorize a seek or extend its own deadline.
internal class PlaybackHold {
    companion object { const val GRACE_MS=30000L }
    private var tv:AppleTvEndpoint?=null
    private var frozen:NowPlaying?=null
    var until=0L
        private set
    fun clear(){tv=null;frozen=null;until=0}
    fun begin(endpoint:AppleTvEndpoint,item:NowPlaying?,nowMs:Long):Boolean{
        if(tv.matchesTv(endpoint))return false
        clear()
        tv=endpoint
        frozen=item?.copy(elapsed=item.position()?:item.elapsed,speed=0.0)
        until=nowMs+GRACE_MS
        return true
    }
    fun expired(endpoint:AppleTvEndpoint,nowMs:Long):Boolean {
        if(!tv.matchesTv(endpoint) || nowMs<until)return false
        frozen=null
        return true
    }
    fun read(endpoint:AppleTvEndpoint,nowMs:Long):NowPlaying? {
        if(!tv.matchesTv(endpoint)){clear();return null}
        return if(expired(endpoint,nowMs))null else frozen
    }
}

internal fun mediaTime(seconds:Double):String{
    val s=seconds.toInt().coerceAtLeast(0)
    val mmss=java.lang.String.format(java.util.Locale.ROOT,"%02d:%02d",s/60%60,s%60)
    return if(s>=3600)"${s/3600}:$mmss" else mmss
}

// Use the same square slot for the launcher and the settings preview.
internal class CoverFit(width:Int,height:Int,side:Int){
    val scale=side.toFloat()/maxOf(width,height)
    val left=if(width>=height)0f else (side-width*scale)/2
    val top=if(height>=width)0f else (side-height*scale)/2
    val radius=minOf(width,height)*scale*0.075f
}

internal fun showTimeline(rows:Int,position:Double?)=rows>=2 && position!=null

internal fun widgetRows(height:Int)=when{
    height in 1..91->1
    height>=164->3
    else->2
}

// Only the wire types used by MediaRemote. Never allocate a length supplied by a peer
// until it has been checked against the already bounded data frame.
private fun ByteBuffer.variable():Long {
    var result=0L
    for(shift in 0..63 step 7) {
        val b=get().toInt() and 255
        if(shift==63) require(b<=1)
        result=result or ((b and 127).toLong() shl shift)
        if(b<128)return result
    }
    error("Invalid variable integer")
}
private fun ByteBuffer.block():ByteArray {
    val n=variable()
    require(n in 0..remaining().toLong())
    return ByteArray(n.toInt()).also { get(it) }
}
private fun ByteArrayOutputStream.variable(number:Long) {
    var n=number
    while(n>=128){write(n.toInt() or 128); n=n ushr 7}
    write(n.toInt())
}
internal fun proto(vararg values:Pair<Int,Any>)=ByteArrayOutputStream().apply {
    for((field,value) in values){
        val key=field.toLong()*8
        when(value){
            is Int -> {variable(key);variable(value.toLong())}
            is Double -> {variable(key+1);write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(value).array())}
            else -> {
                val bytes=if(value is String)value.toByteArray() else value as ByteArray
                variable(key+2);variable(bytes.size.toLong());write(bytes)
            }
        }
    }
}.toByteArray()
internal fun frameMessage(bytes:ByteArray)=ByteArrayOutputStream().apply {
    variable(bytes.size.toLong());write(bytes)
}.toByteArray()

private class Fields(bytes:ByteArray) {
    val data=mutableMapOf<Int,MutableList<Any>>()
    init {
        val buf=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var count=0
        while(buf.hasRemaining()){
            require(++count<=4096)
            // Protobuf tags are unsigned, including high-numbered extension fields.
            val rawTag=buf.variable()
            require(rawTag in 8L..0xffffffffL)
            val tag=rawTag.toInt()
            val value:Any=when(tag and 7){
                0->buf.variable()
                1->buf.double
                2->buf.block()
                5->buf.float
                else->throw IllegalArgumentException("Unsupported wire type")
            }
            data.getOrPut(tag ushr 3){mutableListOf()}.add(value)
        }
    }
    fun number(id:Int)=(data[id]?.last() as? Number)?.toDouble()?.takeIf { it.isFinite() }
    fun int(id:Int)=number(id)?.toInt()
    fun bytes(id:Int)=data[id]?.last() as? ByteArray
    fun text(id:Int)=bytes(id)?.takeIf { it.size<=2048 }?.decodeToString()?.trim()
    fun nested(id:Int):Fields?=(data[id]?.last() as? Fields)?:bytes(id)?.let(::Fields)
    fun mergePatch(patch:Fields){
        patch.nested(2)?.let { delta->
            val old=nested(2)
            old?.data?.putAll(delta.data)
            data[2]=mutableListOf(old?:delta)
        }
        patch.bytes(3)?.takeIf{it.size in 1..1048576}?.let{data[3]=mutableListOf(it)}
    }
    fun entries(id:Int)=data[id].orEmpty().asSequence().filterIsInstance<ByteArray>().map(::Fields)
}

// MediaRemote fields and AirPlay transport follow pyatv's MRP definitions (see THIRD_PARTY).
internal class MediaUpdates(private val send:(ByteArray)->Unit,private val publish:(NowPlaying?)->Unit) {
    private class Player {
        var value:NowPlaying?=null
        var commands:Map<Int,Boolean> = emptyMap()
        var identity=Any()
        var item:String?=null
        var artworkId:String?=null
        var requested=false
        var location=0
        var path:ByteArray?=null
        var queue:List<Fields> = emptyList()
        fun clearItem(){
            identity=Any();commands=emptyMap();item=null;value=null;artworkId=null;requested=false
        }
    }
    private class ArtworkRequest(val owner:Player,val identity:Any,val item:String?,val artworkId:String?,val location:Int)
    private val defaults=linkedMapOf<String,Map<Int,Boolean>>()
    private fun commands(body:Fields)=body.entries(1).mapNotNull { entry->
        val code=entry.int(1)?:return@mapNotNull null
        val enabled=entry.int(2)?:return@mapNotNull null
        code to (enabled!=0)
    }.toMap()
    private val choices=linkedMapOf<String,String>()
    private val names=linkedMapOf<String,String>()
    private val requests=linkedMapOf<String,ArtworkRequest>()
    private val defaultPlayer="MediaRemote-DefaultPlayer"
    private val players=linkedMapOf<Pair<String,String>,Player>()
    private class Seek(val token:String,val item:NowPlaying,val target:Double,val result:CompletableFuture<Boolean>){
        val origin=checkNotNull(item.position())
        fun matches(reported:Double):Boolean {
            // An unchanged paused position cannot confirm a one-second jog.
            val distance=abs(origin-target)
            val tolerance=if(item.playing==false)minOf(.5,distance*.5) else minOf(3.0,distance*.5)
            return abs(reported-target)<=tolerance
        }
    }
    private val pending=java.util.concurrent.atomic.AtomicReference<Seek?>()
    @Volatile private var latest:NowPlaying?=null

    // MRP SeekToPlaybackPosition uses seconds from the start, including when paused.
    fun seek(item:NowPlaying,seconds:Double,result:CompletableFuture<Boolean> = CompletableFuture()):CompletableFuture<Boolean>{
        val current=checkNotNull(latest)
        require(current.sameItem(item) && current.commands[MediaAction.SEEK.code]!=false && current.position()!=null && seconds in 0.0..checkNotNull(current.duration))
        val request=Seek(id(),current,seconds,result)
        if(result.isDone)return result
        pending.getAndSet(request)?.result?.complete(false)
        request.result.whenComplete { _,_->pending.compareAndSet(request,null) }
        try {
            if(!result.isDone)message(1,6,proto(1 to 45,2 to proto(9 to seconds)),request.token)
        }catch(e:Exception){
            request.result.complete(false)
            throw e
        }
        return request.result
    }

    private var client:String?=null
    private var selected=false
    var subscribed=false
        private set
    private fun id()=UUID.randomUUID().toString().uppercase()
    private fun message(type:Int,field:Int,body:ByteArray,request:String=id())=
        send(proto(1 to type,2 to request,85 to id(),field to body))
    fun start(identifier:String)=message(15,20,proto(1 to identifier,2 to "TapRemote",3 to "Android",
        4 to "1",5 to "com.tapremote.android",6 to "1",7 to 1,8 to 108,9 to 1,13 to 1,14 to 1,17 to 2,22 to 1))

    // A data frame may carry multiple independently length-delimited messages.
    // Never guess a new boundary after a truncated length. The next frame is independent.
    fun receive(bytes:ByteArray):Int {
        val buffer=ByteBuffer.wrap(bytes)
        var count=0
        var rejected=0
        while(buffer.hasRemaining()){
            if(++count>256)return rejected+1
            val start=buffer.position()
            val raw=buffer.get(start).toInt()==8 &&
                (buffer.remaining()<9 || buffer.get(start+1).toInt()!=8)
            val message=try {
                if(raw)ByteArray(buffer.remaining()).also{buffer.get(it)} else buffer.block()
            }catch(_:IllegalArgumentException){return rejected+1}
             catch(_:java.nio.BufferUnderflowException){return rejected+1}
            try {
                accept(Fields(message))
            }catch(_:IllegalArgumentException){rejected++}
             catch(_:java.nio.BufferUnderflowException){rejected++}
        }
        return rejected
    }
    private fun active():Player? {
        val app=client?:return null
        val chosen=choices[app]
        if(chosen!=null)return players[app to chosen]
        val candidates=players.filterKeys{it.first==app}.values
        return players[app to defaultPlayer]?.takeIf{it.value!=null}
            ?:candidates.lastOrNull{it.value?.playing==true}
            ?:candidates.lastOrNull{it.value!=null}
    }

    private fun remember(app:Fields?):String? {
        val key=app?.text(2)?.takeIf{it.isNotBlank()}?:return null
        app.text(7)?.takeIf{it.isNotBlank()}?.let {
            names[key]=it
            if(names.size>32)names.remove(names.keys.first())
        }
        return key
    }

    private fun emit(positionReported:Boolean=false){
        val p=active()
        val value=p?.value
        val app=client.orEmpty()
        val current=value?.copy(source=names[app]?:value.source,appId=app,itemId=p.item.orEmpty(),
            identity=p.identity,commands=defaults[app].orEmpty()+p.commands)
        latest=current
        publish(current)
        pending.get()?.let { request->
            if(current==null || !current.sameItem(request.item))request.result.complete(false)
            else if(positionReported && current.elapsed!=null && request.matches(current.elapsed))
                request.result.complete(true)
        }
        if(p==null || value==null)return
        if(p.requested || value.art!=null || (p.item==null && p.artworkId==null))return
        p.requested=true
        val token=id()
        if(requests.size>=8)requests.remove(requests.keys.first())
        requests[token]=ArtworkRequest(p,p.identity,p.item,p.artworkId,p.location)
        val fields=mutableListOf<Pair<Int,Any>>(1 to p.location,2 to 1,3 to 1,
            4 to -1.0,5 to 600.0,11 to token,13 to 1)
        p.path?.let{fields.add(14 to it)}
        message(32,37,proto(*fields.toTypedArray()),token)
    }

    private fun artworkReply(request:ArtworkRequest,queue:Fields?){
        val p=request.owner
        if(p.identity!==request.identity || p.item!=request.item || p.artworkId!=request.artworkId || p.location!=request.location)return
        val items=queue?.entries(2)?.toList()?:return
        val reply=items.firstOrNull{request.item!=null && it.text(1)==request.item}
            ?:items.getOrNull(request.location)?:items.singleOrNull()?:return
        val itemId=reply.text(1)
        if(!itemId.isNullOrBlank() && request.item!=null && itemId!=request.item)return
        val meta=reply.nested(2)
        val old=p.value?:return
        p.value=old.copy(art=reply.cover()?:old.art,
            title=old.title.ifBlank{meta?.text(1).orEmpty()},
            artist=old.artist.ifBlank{meta?.text(7).orEmpty()},
            duration=old.duration?:meta?.number(14)?.takeIf{it>0})
        if(active()===p)emit()
    }

    private fun Fields.cover()=bytes(3)?.takeIf{it.size in 1..1048576}

    private fun accept(msg:Fields){
        when(msg.int(1)){
            2->{
                val request=pending.get()?:return
                if(msg.text(2)!=request.token)return
                val reply=msg.nested(7)?:return
                val result=reply.nested(6)
                if((reply.int(1)?:0)!=0 || (reply.int(2)?:0)!=0 || (result?.int(2)?:0)!=0 ||
                    result?.entries(3)?.any{(it.int(1)?:0)!=0}==true){
                    if(reply.int(1)==10 || result?.int(2)==10)(request.result as? SeekResult)?.unsupported=true
                    request.result.complete(false)
                }
                // A successful acknowledgement alone does not establish the new position.
                return
            }
            15->{
                if(!subscribed){
                    subscribed=true
                    message(38,42,proto(1 to 2))
                    message(16,21,proto(1 to 1,2 to 1,3 to 0,4 to 0,5 to 0))
                }
                return
            }
            46->{
                client=remember(msg.nested(50)?.nested(1))
                selected=true
                emit()
                return
            }
            47->{
                val path=msg.nested(51)?.nested(1)
                val app=remember(path?.nested(2))?:client?:return
                val name=path?.nested(3)?.text(1)
                if(name.isNullOrBlank())choices.remove(app) else choices[app]=name
                if(choices.size>32)choices.remove(choices.keys.first())
                if(!selected)client=app
                if(app==client)emit()
                return
            }
            53->{
                val app=msg.nested(57)?.nested(1)?.text(2)?:return
                players.keys.removeAll{it.first==app}
                choices.remove(app);names.remove(app);defaults.remove(app)
                if(client==app){client=null;selected=false;emit()}
                return
            }
            54->{
                val path=msg.nested(58)?.nested(1)?:return
                val app=path.nested(2)?.text(2)?:client?:return
                val name=path.nested(3)?.text(1)?:return
                players.remove(app to name)
                if(choices[app]==name)choices.remove(app)
                if(client==app)emit()
                return
            }
            55->{if(remember(msg.nested(59)?.nested(1))==client)emit();return}
            72->{
                val body=msg.nested(75)?:return
                val app=remember(body.nested(9)?.nested(2))?:client?:return
                defaults[app]=body.nested(2)?.let(::commands).orEmpty()
                if(defaults.size>32)defaults.remove(defaults.keys.first())
                if(app==client)emit()
                return
            }
            4,56,57->Unit
            else->return
        }
        val state=msg.nested(9)
        val update=msg.nested(60)?:msg.nested(61)
        val queue=state?.nested(3)
        val token=msg.text(2)?.takeIf{it in requests}?:queue?.text(4)?:state?.nested(10)?.text(11)
        if(token!=null){
            val request=requests.remove(token)
            if(request!=null){artworkReply(request,queue);return}
        }
        if(state?.bytes(10)!=null)return
        val pathBytes=state?.bytes(9)?:update?.bytes(2)
        val path=pathBytes?.let(::Fields)
        val app=remember(path?.nested(2))?:client?:return
        val name=path?.nested(3)?.text(1)?.takeIf{it.isNotBlank()}?:choices[app]?:defaultPlayer
        val key=app to name
        if(key !in players && players.size>=8){
            val current=active()
            players.remove(players.entries.first{it.value!==current}.key)
        }
        val p=players.getOrPut(key){Player()}
        val previous=active()
        if(pathBytes!=null)p.path=pathBytes
        if(queue!=null){
            val incoming=queue.entries(2).toList()
            if(incoming.isNotEmpty() || queue.int(1)==null)p.queue=incoming
            p.location=(queue.int(1)?:if(incoming.isEmpty())p.location else 0).coerceAtLeast(0)
        }
        val current=if(queue!=null)p.queue.getOrNull(p.location)?:p.queue.singleOrNull() else null
        val patches=update?.entries(1)?.filter{!it.text(1).isNullOrBlank()}?.associateBy{it.text(1)}
        if(!patches.isNullOrEmpty()){
            for(entry in p.queue)patches[entry.text(1)]?.let{entry.mergePatch(it)}
        }
        val patch=patches?.get(p.item)
        if(update!=null && patch==null)return
        val item=current?:patch
        val itemId=item?.text(1)?.takeIf{it.isNotBlank()}
        val meta=item?.nested(2)
        val legacy=state?.nested(1)
        val title=meta?.text(1)?.takeIf{it.isNotBlank()}?:legacy?.text(9)?.takeIf{it.isNotBlank()}
        if((current!=null && itemId!=p.item) ||
            (itemId==null && title!=null && p.value?.title?.takeIf{it.isNotEmpty()}?.let{it!=title}==true)){
            p.clearItem()
        }
        if(itemId!=null)p.item=itemId
        val rate=meta?.number(39)?:legacy?.number(5)
        val playing=when(state?.int(6)){1->true;2->false;else->rate?.let{it>0}}
        var positionReported=false
        if(state?.int(6)==3 || (queue!=null && current==null && legacy==null)){
            p.clearItem();p.queue=emptyList()
        }else{
            state?.nested(2)?.let{p.commands=commands(it)}
            val artId=meta?.text(80)?.takeIf{it.isNotBlank()}
            if(artId!=null && artId!=p.artworkId){
                p.artworkId=artId;p.requested=false;p.value=p.value?.copy(art=null)
            }
            val old=(p.value?:NowPlaying()).state(playing)
            val speed=rate?.takeIf{it>0 && it<=16}?:old.speed
            val stamp=meta?.number(74)
            val offset=if(old.playing==true && stamp!=null)
                (System.currentTimeMillis()/1000.0-978307200-stamp).takeIf{it in 0.0..86400.0}?:0.0 else 0.0
            val elapsed=(meta?.number(35)?:legacy?.number(4))?.takeIf{it>=0}?.let{it+offset*speed}
            positionReported=elapsed!=null
            p.value=old.copy(title=title?:old.title,
                music=when {
                    meta?.int(64)==2->false
                    meta?.int(65)!=null->meta.int(65)==1
                    meta?.int(64)==1->!meta.text(7).isNullOrBlank() && !meta.text(6).isNullOrBlank()
                    else->old.music
                },
                mediaTypeKnown=old.mediaTypeKnown || (meta?.int(64)?:0) in 1..2 || meta?.int(65)==1,
                rateKnown=old.rateKnown || (rate!=null && rate>0 && rate<=16),
                artist=meta?.text(7)?:legacy?.text(2)?:meta?.text(8)?:old.artist,
                album=meta?.text(63)?:meta?.text(6)?:legacy?.text(1)?:old.album,
                art=item?.cover()?:old.art,
                duration=(meta?.number(14)?:legacy?.number(3))?.takeIf{it>0}?:old.duration,
                elapsed=elapsed?:old.position()?:old.elapsed,anchor=System.nanoTime(),speed=speed)
        }
        if(!selected && (client==null || playing==true))client=app
        if(previous===p || active()===p)emit(positionReported && active()===p)
    }
}
