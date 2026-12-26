package com.tapremote.android

import kotlin.math.abs

internal fun parseTime(input:String,duration:Double):Int? {
    val parts=input.trim().split(':')
    if(parts.size !in 1..3 || parts.any{it.isEmpty() || it.length>7 || it.any{c->!c.isDigit()}})return null
    var value=0L
    for((i,part) in parts.withIndex()){
        val n=part.toLongOrNull()?:return null
        if(i>0 && n>59)return null
        value=value*60+n
    }
    return value.takeIf{it<=Int.MAX_VALUE && it.toDouble()<=duration}?.toInt()
}

// Integrate deltas instead of scaling the absolute coordinate when the finger changes lanes.
internal class ScrubMotion(private val length:Double,private val width:Float,x:Float){
    private var last=x
    var target=(length*x/width).coerceIn(0.0,length)
        private set
    fun move(x:Float,distanceDp:Float):Double {
        val divisor=when{distanceDp>=96->50;distanceDp>=48->10;else->1}
        target=(target+length*(x-last)/width/divisor).coerceIn(0.0,length)
        last=x
        return target
    }
}

internal class SeekSession {
    private var last:NowPlaying?=null
    private val marks=sortedSetOf<Int>()
    private var origin:Double?=null
    private var deadline=0L
    private var generation=0L
    private var pending:Long?=null
    val busy get()=pending!=null
    val bookmarks get()=marks.toList()
    val canMark get()=last?.let{it.position()!=null && (it.itemId.isNotBlank() || it.title.isNotBlank())}==true

    fun update(item:NowPlaying?,nowNs:Long){
        val old=last
        if(item==null || old?.sameItem(item)!=true){
            marks.clear()
            pending=null
            origin=null
        }else if(!busy && origin!=null){
            val before=old.position(nowNs)
            val after=item.position(nowNs)
            if(before==null || after==null || abs(before-after)>3)origin=null
        }
        last=item
    }
    fun save(nowNs:Long) {
        if(canMark && !busy)last?.position(nowNs)?.toInt()?.let{marks.add(it)}
    }
    fun remove(seconds:Int){marks.remove(seconds)}
    fun undo(nowMs:Long)=origin?.takeIf{!busy && nowMs<deadline}

    data class Request(val id:Long,val item:NowPlaying,val origin:Double,val target:Double,val undo:Boolean)
    fun begin(item:NowPlaying,target:Double,nowNs:Long,nowMs:Long,undo:Boolean=false):Request? {
        val current=last?:return null
        if(busy || !current.sameItem(item) || target !in 0.0..(current.duration?:return null))return null
        val position=current.position(nowNs)?:return null
        val saved=this.undo(nowMs)
        if(undo && saved!=target)return null
        pending=++generation
        return Request(generation,current,saved?:position,target,undo)
    }
    fun finish(request:Request,ok:Boolean,nowMs:Long):Boolean{
        if(pending!=request.id || last?.sameItem(request.item)!=true)return false
        pending=null
        if(!ok){origin=null;return true}
        origin=if(!request.undo && canMark && abs(request.origin-request.target)>=30)request.origin else null
        deadline=nowMs+6000
        return true
    }
}
