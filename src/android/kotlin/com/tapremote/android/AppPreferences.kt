package com.tapremote.android

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

internal fun SharedPreferences.savedIds(television:String):List<String>{
    val raw=getString(AppOrder.orderKey(television),null)
        ?: return getString(AppOrder.legacyKey(television),"").orEmpty().lines().filter{it.isNotBlank()}
    return runCatching{
        val ids=JSONArray(raw)
        List(ids.length()){ids.getString(it)}
    }.getOrDefault(emptyList())
}

internal fun SharedPreferences.hiddenIds(tv:String):List<String>{
    val raw=getString(AppOrder.hiddenKey(tv),null)?:return emptyList()
    return runCatching{val ids=JSONArray(raw); List(ids.length()){ids.getString(it)}}.getOrDefault(emptyList())
}

internal fun SharedPreferences.saveHidden(tv:String,hidden:List<String>){
    edit().putString(AppOrder.hiddenKey(tv),JSONArray(hidden).toString()).apply()
}

internal fun SharedPreferences.saveOrder(tv:String,ids:List<String>,hidden:List<String>?=null){
    val merged=AppOrder.mergeOrder(savedIds(tv),ids,(hidden?:hiddenIds(tv)).toSet())
    edit().putInt(AppOrder.modeKey(tv),AppOrder.DEFAULT)
        .putString(AppOrder.orderKey(tv),JSONArray(merged).toString())
        .remove(AppOrder.legacyKey(tv))
        .also{if(hidden!=null)it.putString(AppOrder.hiddenKey(tv),JSONArray(hidden).toString())}.apply()
}

internal fun SharedPreferences.orderMode(tv:String)=AppOrder.mode(getInt(AppOrder.modeKey(tv),AppOrder.DEFAULT))

internal fun SharedPreferences.usage(tv:String):Map<String,Long>{
    val raw=getString(AppOrder.usageKey(tv),null)?:return emptyMap()
    return runCatching{
        val data=JSONObject(raw)
        data.keys().asSequence().associateWith{data.optLong(it).coerceAtLeast(0L)}
    }.getOrDefault(emptyMap())
}

// Only after the Companion launch request has returned successfully.
internal fun SharedPreferences.recordLaunch(tv:String,id:String):Unit=synchronized(this){
    val counts=usage(tv)
    val value=counts[id]?:0L
    if(value<Long.MAX_VALUE)edit().putString(AppOrder.usageKey(tv),JSONObject(counts).put(id,value+1).toString()).apply()
}

internal fun SharedPreferences.orderedApps(tv:String,apps:List<Pair<String,String>>):List<Pair<String,String>>{
    val mode=orderMode(tv)
    return AppOrder.arrange(apps,mode,savedIds(tv),
        hiddenIds(tv).toSet(),if(mode==AppOrder.FREQUENCY)usage(tv) else emptyMap(),systemCountry())
}

internal fun confirmCustomOrder(context:Context,accept:()->Unit){
    AlertDialog.Builder(context,android.R.style.Theme_Material_Dialog_Alert)
        .setTitle(context.getString(R.string.use_custom))
        .setMessage(context.getString(R.string.custom_hint))
        .setPositiveButton(context.getString(R.string.switch_save)){_,_->accept()}.setNegativeButton(context.getString(R.string.cancel),null).show()
}
