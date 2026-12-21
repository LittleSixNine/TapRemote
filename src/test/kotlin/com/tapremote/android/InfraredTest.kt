package com.tapremote.android

import java.io.File

object InfraredTest {
    @JvmStatic fun main(args:Array<String>){
        val nec=IrCodec.parsed("NEC",0,1)
        check(nec.pulses.take(4)==listOf(9000,4500,560,560))
        check(nec.pulses.size==67 && nec.pulses[35]==1690)
        check(nec==IrCodec.parsed("NECext",0xff00,0xfe01))
        check(IrCodec.parsed("SIRC",1,18).pulses.sum()==135000)
        check(IrCodec.parsed("RC5",2,3).let{it.alternate!=null && it.pulses!=it.alternate})
        check(IrCodec.parsed("RC6",0,0).pulses.take(4)==listOf(2666,889,444,888))
        check(IrCodec.parsed("RC5",0,0).pulses.take(3)==listOf(888,888,1776))
        val profile=IrProfile("Demo",mapOf(IrKey.UP to nec,IrKey.DOWN to IrCodec.parsed("RC6",1,4)))
        check(IrCodec.parse(profile.export())==profile.keys)
        val parsed=IrCodec.parse("name: Vol_dn\ntype: parsed\nprotocol: NECext\naddress: 00 FF 00 00\ncommand: 01 FE 00 00")
        check(parsed[IrKey.DOWN]==nec)
        check(IrCodec.manual("0000 006D 0000 0001 0015 0016").hz in 37000..39000)
        check(IrCodec.manual("38000:9000 4500 560").pulses.last()==560)
        listOf("0:1 2","38000:-1 3","38000:500000 500000 500000 500000","0000 006D 0002 0000 0001 0001").forEach{
            check(runCatching{IrCodec.manual(it)}.isFailure)
        }
        val lib=IrLibrary(File("ir/catalog.gz").inputStream())
        check(lib.models.size>1000)
        val brands=lib.byBrand
        check(brands.keys.map(IrBrands::id).distinct().size==brands.size)
        val merged=brands.values.flatten()
        fun aliases(rows:List<IrLibrary.Model>)=rows.flatMap{m->
            m.name.split(" / ").map{Triple(IrBrands.id(m.brand),m.index,it)}
        }.toSet()
        check(aliases(merged)==aliases(lib.models))
        check(brands.values.all{rows->rows.distinctBy{it.index}.size==rows.size})
        println("PASS IR unified ${brands.size} brands, ${merged.size} entries, all model aliases retained")
        val sample=listOf("Skyworth","Xiaomi","Changhong","Coocaa","Hisense","Huawei")
        check(sample.sortedBy{IrBrands.order(it,true)}==listOf("Changhong","Skyworth","Hisense","Huawei","Coocaa","Xiaomi"))
        check(sample.sortedBy{IrBrands.order(it,false)}==sample.sorted())
        check(listOf("酷开","酷開","kukai","Coocaa").all{IrBrands.matches("Coocaa",it)})
        check(IrBrands.title("Coocaa",true,true)=="酷開")
        check(IrBrands.title("Coocaa",true)=="酷开")
        check(IrBrands.sections(listOf("3M","Changhong","Skyworth","Coocaa"),true)==
            mapOf('#' to 0,'C' to 1,'K' to 3))
        check(IrBrands.sections(listOf("Changhong","Coocaa","Skyworth"),false)==mapOf('C' to 0,'S' to 2))
        check(IrBrands.sections(emptyList(),true).isEmpty())
        for((name,cn,py) in listOf(Triple("10moons","天敏","tianmin"),Triple("Medion","麦迪龙","maidilong"),
            Triple("TECO","东元","dongyuan"),Triple("Tatung","大同","datong"),Triple("Shinco","新科","xinke"))){
            check(IrBrands.title(name,true)==cn && IrBrands.title(name,false)==name)
            check(IrBrands.order(name,true)==py && IrBrands.matches(name,py))
        }
        check(IrBrands.initial("10moons",false)=='#' && IrBrands.initial("10moons",true)=='T')
        check(IrBrands.matches("Amoi","厦新") && IrBrands.title("Amoi",true)=="夏新")
        check(IrBrands.matches("Prima","xoceco") && IrBrands.matches("Letv","LeEco"))
        check(IrBrands.matches("Conrowa","高路华") && IrBrands.order("Conrowa",true)=="gaoluhua")
        check(IrBrands.title("HPP",true)=="锋派" && IrBrands.title("HPP",false)=="HPP")
        check(!IrBrands.matches("HPC","海普"))
        check(IrBrands.title("Goldstar",true)=="金星社" && IrBrands.title("Jinxing",true)=="金星")
        check(IrBrands.matches("Goldstar","高士达") && !IrBrands.matches("Jinxing","高士达"))
        check(IrBrands.title("Jean",true)=="美齐" && IrBrands.matches("Heran","禾聯碩"))
        check(IrBrands.matches("Chunghsin","zhongxinkeji") && IrBrands.matches("Xinmengban","鑫萌板"))
        check(IrBrands.isTransliterated("Tevion") && IrBrands.matches("Tevion","teweiang"))
        check(!IrBrands.isTransliterated("Heran") && IrBrands.title("Tevion",false)=="Tevion")
        val logoIds=File("ir/brands").listFiles().orEmpty().filter{it.extension=="png"}.map{it.nameWithoutExtension}.toSet()
        val grid=IrBrands.split(brands.keys.sorted(),logoIds).first
        for(zh in listOf(false,true)){
            val sorted=grid.sortedWith(compareBy({IrBrands.initial(it,zh)},{IrBrands.order(it,zh)}))
            val (rows,jumps)=IrBrands.grid(sorted,zh)
            check(rows[0].isEmpty() && rows[5].isEmpty() && jumps['★']==0)
            val featured=rows.subList(1,5).flatten()
            check(featured.distinct().size==12 && featured.take(3).map(IrBrands::id)==listOf("samsung","hisense","tcl"))
            check(rows.drop(6).flatten()==sorted)
            check(featured.all{brand->rows.flatten().count{it==brand}==2})
            IrBrands.sections(sorted,zh).forEach{(letter,index)->
                check(rows[jumps.getValue(letter)][index%3]==sorted[index])
            }
            check(sorted.filter{IrBrands.id(it)=="samsung" && IrBrands.matches(it,"Samsung")}.size==1)
        }
        check(IrBrands.grid(listOf("B","LG","TCL","Z"),false).second['T']==3)
        check(IrBrands.grid(listOf("B","Z"),false).second==mapOf('B' to 0,'Z' to 0))
        check(IrBrands.grid(emptyList(),true).first.isEmpty())
        println("PASS 12 brand shortcuts, complete Chinese and English grids, index offsets and search")
        for(group in lib.models.groupBy{it.type}.values){
            val brands=group.map{it.brand}.distinct().sortedBy{IrBrands.order(it,true)}
            val (tiles,more)=IrBrands.split(brands,logoIds)
            check(tiles==brands.filter{IrBrands.id(it) in logoIds})
            check(more==brands.filterNot{IrBrands.id(it) in logoIds})
            check((tiles+more).toSet()==brands.toSet())
        }
        check(IrBrands.split(sample,emptySet()).second==sample)
        val mi=lib.models.filter{it.type=="电视" && it.brand.equals("Xiaomi",true)}
        val four=lib.profile(mi.first{it.name.contains("Mi TV 4S")})
        for((key,expected) in IrKey.entries.zip(listOf(0x860e0,0x860f1,0x86a15,0x3cccf))){
            val wave=four.keys.getValue(key)
            check(wave.hz==36000 && wave.pulses.size==72 && wave.pulses.sum()==90000)
            for(frame in wave.pulses.chunked(24)){
                check(frame.sum()==30000 && frame.take(2)==listOf(1000,580))
                val value=(3..21 step 2).fold(0){n,i->n*4+(frame[i]/290-2)}
                check(value==expected)
            }
        }
        for(src in listOf("IRext","SmartIR")){
            val p=lib.profile(mi.first{it.name.contains(src)})
            check(p.hasVolume && IrKey.POWER in p.keys && IrKey.MUTE !in p.keys)
        }
        lib.models.forEach{m->
            val p=lib.profile(m)
            check(p.keys.values.distinct().size==p.keys.size)
            check(p.keys.values.all{it==IrSignal.decode(it.encode())})
        }
        for(group in lib.models.groupBy{it.type to it.brand}.values)check(group.distinctBy{it.index}.size==group.size)
        check(lib.models.any{it.brand=="Hisense" && lib.profile(it).hasVolume})
        println("PASS IR protocols, imports, validation, ${lib.models.size} offline entries and per-brand deduplication")
    }
}
