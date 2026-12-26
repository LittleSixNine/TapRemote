package com.tapremote.android

internal enum class Shortcut { TIMER, NIGHT, LOCK, KEYBOARD, AWAKE, FEEDBACK }
internal enum class ControlSlot { PLAY, BACK, HOME, VOLUME }
internal object RemoteOptions {
    val defaults=Shortcut.entries.take(3)
    val standard=ControlSlot.entries.toList()
    val turns=listOf(30,60,120)
    val thresholds=listOf(14.0,8.0,5.0)
    fun pins(saved:String?)=saved?.split(',')?.mapNotNull { name->
        Shortcut.entries.find{it.name==name}
    }?.distinct()?.take(3)?.ifEmpty{defaults}?:defaults

    fun keys(saved:String?)=saved?.split(',')?.mapNotNull { name->
        ControlSlot.entries.find{it.name==name}
    }?.distinct()?.takeIf{it.size==standard.size}?:standard
}

internal data class SleepPlan(
    val id:String,val tv:AppleTvEndpoint,val due:Long,val boot:Int,val pause:Boolean,val exact:Boolean
){
    fun valid(selected:AppleTvEndpoint?,bootCount:Int,now:Long)=
        tv.matchesTv(selected) && bootCount==boot && now<=due+60_000L
    fun ready(token:String,selected:AppleTvEndpoint?,bootCount:Int,now:Long)=
        token==id && now>=due && valid(selected,bootCount,now)
    fun secondsLeft(now:Long)=((due-now+999)/1000).coerceAtLeast(0)
}
