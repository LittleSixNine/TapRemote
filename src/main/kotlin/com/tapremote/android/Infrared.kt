package com.tapremote.android

import kotlin.math.roundToInt

internal enum class IrKey(val title:String){
    UP("音量＋"), DOWN("音量－"), MUTE("静音"), POWER("电源");
    companion object {
        fun from(raw:String):IrKey? {
            val k=raw.lowercase().replace("−","-").replace("＋","+").replace("－","-")
                .replace(Regex("[ _./]"),"").removePrefix("key").removePrefix("master")
            return when(k){
                "vol+","voll+","v+","vup","rightvol+","vol+rightarrow","volume+","volup","volumeup","volplus","volumeplus","volinc","volu","upvol","音量+","音量加","音量上"->UP
                "vol-","voll-","v-","vdwn","vdown","voldonw","leftvol-","vol-leftarrow","voldwn","volumedwn","volume-","voldn","volumedn","voldown","volumedown","volminus","volumeminus","voldec","vold","downvol","音量-","音量减","音量下"->DOWN
                "mute","muteing","muting","mut","muteunmute","volmute","volumemute","audiomute","静音"->MUTE
                "power","powertcl","powerseiki","pwr","onoff","poweronoff","poweroffon","powertoggle","togglepower","standby","电源","开关","开关机"->POWER
                else->null
            }
        }
    }
}

internal data class IrSignal(val hz:Int,val pulses:List<Int>,val alternate:List<Int>?=null){
    init {
        require(hz in 10000..100000){"载波频率应为 10000 至 100000 Hz"}
        for(p in listOfNotNull(pulses,alternate)){
            require(p.size in 2..4096 && p.all{it in 1..500000} &&
                p.sumOf{it.toLong()}<2_000_000){"脉冲时长无效，单次发送须短于 2 秒"}
        }
    }
    fun encode()=listOfNotNull(hz.toString(),pulses.joinToString(","),alternate?.joinToString(",")).joinToString(":")
    companion object {
        fun decode(s:String):IrSignal {
            val parts=s.split(':')
            require(parts.size in 2..3)
            fun values(s:String)=s.split(',').map{it.toInt()}
            return IrSignal(parts[0].toInt(),values(parts[1]),parts.getOrNull(2)?.let(::values))
        }
    }
}

internal data class IrProfile(val title:String,val keys:Map<IrKey,IrSignal>){
    init {require(title.isNotBlank() && title.length<=180 && keys.isNotEmpty())}
    val hasVolume get()=IrKey.UP in keys && IrKey.DOWN in keys
    fun export():String=buildString {
        appendLine("Filetype: IR signals file")
        appendLine("Version: 1")
        for((key,signal) in keys){
            appendLine("#")
            appendLine("name: "+listOf("Vol_up","Vol_dn","Mute","Power")[key.ordinal])
            appendLine("type: raw")
            appendLine("frequency: "+signal.hz)
            appendLine("duty_cycle: 0.330000")
            appendLine("data: "+signal.pulses.joinToString(" "))
            signal.alternate?.let{appendLine("# TapRemote-alternate: "+it.joinToString(" "))}
        }
    }
}

internal object IrCodec {
    private val gap=Regex("[,\\s]+")
    private fun numbers(s:String,radix:Int=10)=s.trim().split(gap).map{it.toInt(radix)}
    private fun field(s:String):Int {
        val bytes=numbers(s,16)
        require(bytes.size in 1..4 && bytes.all{it in 0..255})
        return bytes.withIndex().fold(0){acc,(i,v)->acc or (v shl (8*i))}
    }
    fun manual(text:String):IrSignal {
        val s=text.trim()
        if(!s.startsWith("0000")){
            val parts=s.split(":",limit=2)
            require(parts.size==2){"请输入 Hz:脉冲序列或 Pronto 0000"}
            return IrSignal(parts[0].trim().toInt(),numbers(parts[1]))
        }
        val w=numbers(s,16)
        require(w.size>=6 && w.all{it in 0..65535} && w[1]>0 && w.size==4+2*(w[2]+w[3]))
        val period=w[1]*0.241246
        val count=2*(if(w[2]>0)w[2] else w[3])
        return IrSignal((1_000_000/period).roundToInt(),w.drop(4).take(count).map{(it*period).roundToInt()})
    }
    fun parse(text:String,problem:(String)->Unit={}):Map<IrKey,IrSignal>{
        require(text.length<=524288)
        val out=linkedMapOf<IrKey,IrSignal>()
        val fields=mutableMapOf<String,String>()
        fun finish(){
            val key=IrKey.from(fields["name"] ?: return) ?: return
            if(key in out)return
            fun value(k:String)=fields.getValue(k)
            try {
                val signal=when(value("type").lowercase()){
                    "raw"->IrSignal(value("frequency").toInt(),numbers(value("data")),fields["alternate"]?.let{numbers(it)})
                    "parsed"->parsed(value("protocol"),field(value("address")),field(value("command")))
                    else->error("type")
                }
                out[key]=signal
            } catch(_:Exception){problem(key.title+" "+(fields["protocol"]?:fields["type"]?:"?"))}
        }
        for(line in text.lineSequence()){
            val part=line.trim().removePrefix("# TapRemote-")
            if(':' !in part || part.startsWith("#"))continue
            val key=part.substringBefore(':').trim().lowercase()
            if(key=="name"){finish();fields.clear()}
            if(key in setOf("name","type","frequency","data","alternate","protocol","address","command"))
                fields[key]=part.substringAfter(':').trim()
        }
        finish()
        return out
    }

    // Flipper stores the address and command as little-endian bytes.
    fun parsed(protocol:String,a:Int,c:Int):IrSignal {
        fun fits(ab:Int,cb:Int){require(a in 0 until (1 shl ab) && c in 0 until (1 shl cb))}
        fun bits(value:Int,width:Int)=List(width){(value ushr it) and 1}
        fun bytes(vararg values:Int)=values.flatMap{bits(it,8)}
        fun distance(data:List<Int>,lead:Int=9000,space:Int=4500,mark:Int=560,
                     one:Int=1690,zero:Int=mark,hz:Int=38000)=IrSignal(hz,buildList {
            add(lead);add(space)
            for(bit in data){add(mark);add(if(bit==1)one else zero)}
            add(mark)
        })
        val p=protocol.lowercase()
        return when(p){
            "nec","pioneer"->{
                fits(8,8)
                val data=bytes(a,a.inv(),c,c.inv())
                if(p=="nec")distance(data) else distance(data,8500,4225,500,1500,500,40000)
            }
            "necext"->{fits(16,16);distance(bits(a,16)+bits(c,16))}
            "nec42"->{fits(13,8);distance(bits(a,13)+bits(a.inv(),13)+bytes(c,c.inv()))}
            "nec42ext"->{fits(26,16);distance(bits(a,26)+bits(c,16))}
            "samsung32"->{fits(8,8);distance(bytes(a,a,c,c.inv()),4500,4500,550,1650)}
            "sirc","sirc15","sirc20"->{
                val n=when(p){"sirc"->5;"sirc15"->8;else->13}
                fits(n,7)
                val frame=mutableListOf(2400,600)
                for(b in bits(c,7)+bits(a,n)){frame.add(600+600*b);frame.add(600)}
                frame[frame.lastIndex]+=maxOf(0,45000-frame.sum())
                IrSignal(40000,frame+frame+frame)
            }
            "rc5","rc5x","rc6"->{
                val rc6=p=="rc6"
                if(rc6)fits(8,8) else fits(5,if(p=="rc5x")7 else 6)
                fun frame(toggle:Int):List<Int>{
                    val data=if(rc6)listOf(1,0,0,0,toggle)+bits(a,8).reversed()+bits(c,8).reversed()
                        else listOf(1,if(p=="rc5")1 else 0,toggle)+bits(a,5).reversed()+bits(c,6).reversed()
                    val pulses=if(rc6)mutableListOf(2666,889) else mutableListOf()
                    for((i,bit) in data.withIndex()){
                        val half=if(!rc6)888 else if(i==4)888 else 444
                        repeat(2){j->
                            // RC6 sends mark first for a one; RC5 sends space first.
                            val on=(bit!=j)==rc6
                            if(on==(pulses.size%2==0))pulses.add(half)
                            else if(pulses.isNotEmpty())pulses[pulses.lastIndex]+=half
                        }
                    }
                    return pulses
                }
                IrSignal(36000,frame(0),frame(1))
            }
            "kaseikyo"->{
                fits(26,10)
                val vendor=(a ushr 8) and 65535
                val parity=vendor xor (vendor ushr 8)
                val x=(a and 240) or ((parity xor (parity ushr 4)) and 15)
                val y=(a and 15) or ((c and 15) shl 4)
                val z=((a ushr 24) shl 6) or (c ushr 4)
                distance(bytes(vendor,vendor ushr 8,x,y,z,x xor y xor z),3456,1728,432,1296)
            }
            "rca"->{fits(4,8);distance(bits(a,4)+bits(c,8)+bits(a.inv(),4)+bits(c.inv(),8),4000,4000,500,2000,1000)}
            else->error("不支持的协议 $protocol")
        }
    }
}
