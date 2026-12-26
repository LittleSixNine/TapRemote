package com.tapremote.android

import com.jrs8205.appletvremote.protocol.companion.MediaCapabilities
import java.util.concurrent.CompletableFuture

internal enum class Availability { AVAILABLE, TEMPORARY, UNSUPPORTED, UNKNOWN }
internal enum class MediaAction(val code:Int) {
    PLAY(1), PAUSE(2), NEXT(5), PREVIOUS(6), FORWARD(18), BACK(19), RATE(20), SEEK(45)
}

// Only a protocol-level NotSupported result is conclusive. Timeout is not a refusal.
internal class SeekResult : CompletableFuture<Boolean>() {
    @Volatile var unsupported=false
}

internal data class PlaybackCapabilities(
    val item:NowPlaying?, val connected:Boolean, val flags:MediaCapabilities?,
    val seekResult:Availability=Availability.UNKNOWN
) {
    val playing:Boolean? get()=item?.playing ?: when(flags?.flags?.and(3L)){
        1L->false
        2L->true
        else->null
    }
    fun status(action:MediaAction):Availability {
        if(!connected)return Availability.TEMPORARY
        val announced=item?.commands?.get(action.code)
        if(action==MediaAction.SEEK){
            if(item?.position()==null)return Availability.TEMPORARY
            if(seekResult==Availability.UNSUPPORTED)return seekResult
            if(announced==false)return Availability.TEMPORARY
            if(announced==true)return Availability.AVAILABLE
            return seekResult
        }
        if(announced==false)return Availability.TEMPORARY
        val offered=when(action){
            MediaAction.PLAY->flags?.let{it.flags and 1L != 0L}
            MediaAction.PAUSE->flags?.let{it.flags and 2L != 0L}
            MediaAction.NEXT->flags?.canNext
            MediaAction.PREVIOUS->flags?.canPrevious
            MediaAction.FORWARD->flags?.canSkipForward
            MediaAction.BACK->flags?.canSkipBackward
            else->null
        }
        return when {
            offered==true || announced==true->Availability.AVAILABLE
            offered==false->Availability.TEMPORARY
            else->Availability.UNKNOWN
        }
    }

    // Keep the existing user-initiated slider for players that omit their command list.
    val canSeek get()=when(status(MediaAction.SEEK)){
        Availability.AVAILABLE,Availability.UNKNOWN->true
        else->false
    }
    val canFineSeek get()=status(MediaAction.SEEK)==Availability.AVAILABLE
    fun canSkip(next:Boolean):Boolean {
        val action=if(next)MediaAction.FORWARD else MediaAction.BACK
        return when(status(action)){
            Availability.AVAILABLE,Availability.UNKNOWN->true
            else->false
        }
    }
    fun canChange(next:Boolean)=status(if(next)MediaAction.NEXT else MediaAction.PREVIOUS)==Availability.AVAILABLE
}

// A paused item or a guessed rate has no trustworthy wall-clock end time.
internal fun NowPlaying.endMillis(wall:Long,now:Long):Long? {
    if(playing!=true || !rateKnown || !speed.isFinite() || speed<=0)return null
    val left=(duration?:return null)-(position(now)?:return null)
    val ms=left*1000/speed
    return if(ms>0 && ms<86400000)wall+ms.toLong() else null
}

internal val NowPlaying.showSummary get()=hasDetails &&
    (title.isNotBlank() || artist.isNotBlank() || album.isNotBlank() || art!=null)
