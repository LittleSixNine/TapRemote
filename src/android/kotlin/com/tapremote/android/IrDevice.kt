package com.tapremote.android

import android.content.Context
import android.hardware.ConsumerIrManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import org.json.JSONObject
import java.util.concurrent.Executors

internal fun RemoteKey.irVolume()=when(this){
    RemoteKey.VOLUME_UP->IrKey.UP
    RemoteKey.VOLUME_DOWN->IrKey.DOWN
    else->null
}

internal object IrDevice {
    private val sender=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private var alternate=false
    private fun prefs(context:Context)=context.getSharedPreferences("infrared",Context.MODE_PRIVATE)
    private fun manager(context:Context)=context.getSystemService(ConsumerIrManager::class.java)
    fun available(context:Context)=runCatching{manager(context)?.hasIrEmitter()==true}.getOrDefault(false)
    fun supported(context:Context,signal:IrSignal):Boolean=runCatching{
        val ir=manager(context) ?: return false
        ir.hasIrEmitter() && ir.carrierFrequencies?.any{signal.hz in it.minFrequency..it.maxFrequency}!=false
    }.getOrDefault(false)

    fun json(profile:IrProfile):String{
        val data=JSONObject()
        profile.keys.forEach{(key,s)->data.put(key.name,s.encode())}
        return JSONObject().put("title",profile.title).put("keys",data).toString()
    }
    fun parseJson(text:String):IrProfile{
        val data=JSONObject(text)
        val codes=data.getJSONObject("keys")
        val keys=IrKey.entries.filter{codes.has(it.name)}.associateWith{IrSignal.decode(codes.getString(it.name))}
        return IrProfile(data.getString("title"),keys)
    }
    fun saved(context:Context,tv:String):IrProfile?=prefs(context).getString("bound.$tv",null)?.let{
        runCatching{parseJson(it)}.getOrNull()
    }
    fun power(context:Context,tv:String)=prefs(context).getBoolean("power.$tv",false)
    fun bind(context:Context,tv:String,profile:IrProfile?,usePower:Boolean=false){
        prefs(context).edit().putString("bound.$tv",profile?.let(::json))
            .putBoolean("power.$tv",usePower && profile?.keys?.containsKey(IrKey.POWER)==true).apply()
    }
    fun custom(context:Context)=prefs(context).all.filterKeys{it.startsWith("custom.")}.values.mapNotNull{
        runCatching{parseJson(it as String)}.getOrNull()
    }.sortedBy{it.title}
    fun save(context:Context,p:IrProfile){prefs(context).edit().putString("custom."+p.title,json(p)).apply()}
    fun delete(context:Context,p:IrProfile){prefs(context).edit().remove("custom."+p.title).apply()}

    fun boundSignal(context:Context,tv:String,key:IrKey):IrSignal? {
        if(key==IrKey.POWER && !power(context,tv))return null
        val signal=saved(context,tv)?.keys?.get(key) ?: return null
        return signal.takeIf{available(context)}
    }

    // Never block the UI, never queue a train of repeats. The caller schedules
    // the next held-volume frame only after the previous transmission returns.
    fun send(context:Context,signal:IrSignal,repeat:Boolean=false,done:(Boolean)->Unit={}){
        val app=context.applicationContext
        sender.execute{
            val ok=runCatching {
                check(supported(app,signal))
                if(!repeat)alternate=!alternate
                val values=if(alternate)signal.alternate?:signal.pulses else signal.pulses
                manager(app)!!.transmit(signal.hz,values.toIntArray())
            }.isSuccess
            main.post{
                if(!ok)Toast.makeText(app,app.uiContext().getString(R.string.transmit_failed),Toast.LENGTH_SHORT).show()
                done(ok)
            }
        }
    }
}
