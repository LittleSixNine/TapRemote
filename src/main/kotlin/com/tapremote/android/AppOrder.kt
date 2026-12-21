package com.tapremote.android

internal object AppOrder {
    // Keep the persisted identifiers. Legacy modes now resolve to the editable default.
    const val DEFAULT=3
    const val FREQUENCY=4

    fun usageKey(tv:String)="appUsage.$tv"
    fun regionKey(tv:String)="appRegion.$tv"

    fun modeKey(tv:String)="appOrderMode.$tv"
    fun orderKey(tv:String)="appOrder.$tv"
    fun hiddenKey(tv:String)="hiddenApps.$tv"
    fun legacyKey(tv:String)="favorites.$tv"

    fun arrange(items:List<Pair<String,String>>,mode:Int,saved:List<String>,hidden:Set<String> = emptySet(),
                usage:Map<String,Long> = emptyMap(),region:String=""):List<Pair<String,String>> {
        val ranks=saved.withIndex().associate { it.value to it.index }
        return items.filterNot { it.first in hidden }.sortedWith(
            compareByDescending<Pair<String,String>>{if(mode==FREQUENCY)usage[it.first]?:0L else 0L}
                .thenBy{ranks[it.first]?:Int.MAX_VALUE}
                .thenBy{TvAppCatalog.priority(it.first,region)}
                .thenBy{it.second.lowercase()}.thenBy{it.first})
    }

    fun mode(value:Int)=if(value==FREQUENCY)FREQUENCY else DEFAULT

    // A drag edits only visible slots. Keep hidden items in their previous slots.
    fun mergeOrder(previous:List<String>,visible:List<String>,hidden:Set<String>):List<String>{
        val next=visible.iterator()
        return buildList {
            for(id in previous){
                if(id in hidden)add(id)
                else if(next.hasNext())add(next.next())
            }
            addAll(next.asSequence())
        }
    }

    // Keep the two partitions together so a drop cannot duplicate or lose an app.
    data class Sections(val shown:List<String>,val hidden:List<String>){
        fun follows(baseline:List<String>):Boolean{
            val excluded=hidden.toSet()
            return shown==baseline.filterNot{it in excluded}
        }
        fun drop(id:String,hide:Boolean,index:Int,automatic:List<String>?=null):Sections{
            if(id !in shown && id !in hidden)return this
            val top=shown.toMutableList()
            val bottom=hidden.toMutableList()
            top.remove(id)
            bottom.remove(id)
            val dest=if(hide)bottom else top
            dest.add(index.coerceIn(0,dest.size),id)
            if(!hide && id in hidden && automatic!=null){
                // Restoring a hidden app must not turn an automatic list into a manual one.
                val visible=top.toSet()
                return Sections(automatic.filter{it in visible},bottom)
            }
            return Sections(top,bottom)
        }
    }

    fun <T> moved(items:List<T>,from:Int,to:Int):List<T> =
        items.toMutableList().apply {add(to,removeAt(from))}
}
