package com.tapremote.android

import java.io.File
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipFile

// No approximation by timing tolerance: near matches can be different commands.
private class Brand(val category:String,val name:String){
    val sources=IntArray(6)
    val groups=linkedMapOf<List<Int>,MutableSet<String>>()
    var baseline=0
    var previous=0
    var empty=0
    var errors=0
    var conflicts=0
}

fun main(args:Array<String>){
    val types=mapOf("TVs" to "电视","Universal_TV_Remotes" to "通用电视遥控器",
        "A_V_receiver" to "功放","Audio_and_Video_Receivers" to "功放",
        "SoundBars" to "回音壁","Speakers" to "音箱")
    val brands=sortedMapOf<String,Brand>()
    val signals=linkedMapOf<String,Int>()
    val log=mutableListOf<String>()
    val files=mutableListOf<String>()
    val commits=listOf("f7b15366521cc81ba11b341538f0097bddbb748b","677dcea60a8bcfb4071062bbb6bf518768505628","7d5801af6b29e381ec027323864f370cc4d896aa")
    var initial=0
    var keys=0
    val mit=System.getenv("IR_MIT_ONLY")=="1"
    val output=File(if(mit)"build/ir-mit" else ".")
    listOf("ir","docs","build").forEach{output.resolve(it).mkdirs()}
    fun register(source:Int,rel:String,brand:Brand,model:String,parsed:Map<IrKey,IrSignal>){
        // A power signal labelled as volume can switch a TV off. Omit ambiguous profiles.
        if(parsed.values.toSet().size!=parsed.size){
            brand.conflicts++
            files.add("$source\t$rel\tconflict")
            return
        }
        val ids=IrKey.entries.map{key->
            parsed[key]?.let{signal->
                keys++
                signals.getOrPut(signal.encode()){signals.size}
            } ?: -1
        }
        files.add("$source\t$rel\t"+ids.joinToString(","))
        if(parsed.isEmpty()){brand.empty++;return}
        initial++
        brand.groups.getOrPut(ids){linkedSetOf()}.add(model)
    }
    fun archive(index:Int,source:Int){
        val path=args[index]
        ZipFile(path).use{zip->
            val entries=zip.entries().asSequence().sortedBy{it.name}.toList()
            require(entries.first().name.substringBefore('/').endsWith(commits[index]))
            for(entry in entries){
                val rel=entry.name.substringAfter('/').removePrefix("database/categories/")
                if(rel=="LICENSE" && source<2){
                    zip.getInputStream(entry).use{File("licenses/Flipper-$source.txt").writeBytes(it.readBytes())}
                    continue
                }
                if(!rel.endsWith(".ir",true))continue
                val bits=rel.split('/')
                val category=types[bits[0]] ?: continue
                if(bits.size<3)continue // unbranded power-off sweep, not a device profile
                val label=bits[1].replace('_',' ').trim()
                val id=category+"/"+label.lowercase().filter{it.isLetterOrDigit()}
                val brand=brands.getOrPut(id){Brand(category,label)}
                brand.sources[source]++
                val text=zip.getInputStream(entry).bufferedReader().use{it.readText()}
                val parsed=IrCodec.parse(text){
                    log.add("$rel\t$it")
                    brand.errors++
                }
                register(source,rel,brand,(if(source==5)"NOXCIS " else "")+bits.last().dropLast(3).replace('_',' ').replace('\t',' ').trim(),parsed)
            }
        }
    }
    archive(0,0)
    if(!mit)archive(1,1)
    brands.values.forEach{it.baseline=it.groups.size}
    java.util.zip.GZIPInputStream(File("ir/additions.tsv.gz").inputStream()).bufferedReader().useLines{rows->
        rows.forEach{line->
            val cols=line.split('\t')
            val (src,category,label,model)=cols
            val source=src.toInt()
            require(cols.size==8 && source in 2..3)
            val id=category+"/"+label.lowercase().filter{it.isLetterOrDigit()}
            val brand=brands.getOrPut(id){Brand(category,label)}
            brand.sources[source]++
            val parsed=IrKey.entries.mapNotNull{k->
                cols[4+k.ordinal].takeUnless{it=="-"}?.let{k to IrSignal.decode(it)}
            }.toMap()
            register(source,"$category/$label/$model",brand,model,parsed)
        }
    }
    // Generate Mi TV 4S from protocol parameters, not recorded samples.
    // https://www.hifi-remote.com/forums/viewtopic.php?t=102671
    fun miFrame(device:Int,key:Int):IrSignal {
        val check=(device xor (device shr 4) xor key xor (key shr 4)) and 15
        val payload=(device shl 12) or (key shl 4) or check
        val frame=mutableListOf(1000,580)
        for(shift in 18 downTo 0 step 2){
            frame.add(580)
            frame.add(290*(2+((payload shr shift) and 3)))
        }
        frame.add(580)
        frame.add(30000-frame.sum())
        return IrSignal(36000,frame+frame+frame)
    }
    val mi=brands.getValue("电视/xiaomi")
    mi.sources[4]++
    register(4,"电视/Xiaomi/Mi TV 4S",mi,"Mi TV 4S · 协议生成",mapOf(
        IrKey.UP to miFrame(0x86,0x0e),IrKey.DOWN to miFrame(0x86,0x0f),
        IrKey.MUTE to miFrame(0x86,0xa1),IrKey.POWER to miFrame(0x3c,0xcc)))
    brands.values.forEach{it.previous=it.groups.size}
    if(!mit)archive(2,5)
    val csv=mutableListOf("品类,品牌,官方文件,社区文件,去重后方案,音量加减齐全,有静音,有电源,四键齐全,无可用键文件,解析异常键数,冲突文件,IRext记录,SmartIR记录,新增组数,协议生成,NOXCIS文件,本次净增")
    var count=0
    val allGroups=linkedMapOf<List<Int>,Int>()
    val index=mutableListOf<String>()
    for(b in brands.values){
        val groups=b.groups.keys
        val volume=groups.count{it[0]>=0 && it[1]>=0}
        val complete=groups.count{-1 !in it}
        csv+=listOf(b.category,"\""+b.name.replace("\"","\"\"")+"\"",b.sources[0],b.sources[1],
            groups.size,volume,groups.count{it[2]>=0},groups.count{it[3]>=0},complete,b.empty,b.errors,b.conflicts,b.sources[2],b.sources[3],groups.size-b.baseline,b.sources[4],b.sources[5],groups.size-b.previous).joinToString(",")
        for((ids,models) in b.groups.entries.sortedBy{it.key.count{n->n<0}}){
            val idx=allGroups.getOrPut(ids){allGroups.size}
            index.add(listOf(b.category,b.name,models.joinToString(" / "),idx).joinToString("\t"))
            count++
        }
    }
    GZIPOutputStream(output.resolve("ir/catalog.gz").outputStream()).bufferedWriter().use{out->
        out.appendLine(signals.size.toString())
        signals.keys.forEach{out.appendLine(it)}
        out.appendLine(allGroups.size.toString())
        allGroups.keys.forEach{out.appendLine(it.joinToString(","))}
        index.forEach{out.appendLine(it)}
    }
    output.resolve("docs/IR-coverage.csv").writeText("\uFEFF"+csv.joinToString("\n")+"\n")
    output.resolve("build/ir-problems.tsv").writeText(log.joinToString("\n"))
    output.resolve("build/ir-files.tsv").writeText(files.joinToString("\n"))
    println("files=${files.size} usable=$initial distinct per brand=$count global=${allGroups.size} signals=$keys unique=${signals.size} errors=${log.size}")
    println(log.take(3))
}
