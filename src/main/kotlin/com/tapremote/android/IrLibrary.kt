package com.tapremote.android

import java.io.InputStream
import java.util.zip.GZIPInputStream

internal class IrLibrary(input:InputStream){
    internal data class Model(val type:String,val brand:String,val name:String,val index:Int)
    private val waves:List<String>
    private val groups:List<List<Int>>
    val models:List<Model>
    init{
        GZIPInputStream(input).bufferedReader().use{reader->
            waves=List(reader.readLine().toInt()){reader.readLine()}
            groups=List(reader.readLine().toInt()){reader.readLine().split(',').map(String::toInt)}
            models=reader.readLines().map{
                val (type,brand,name,index)=it.split('\t')
                Model(type,brand,name,index.toInt())
            }
        }
    }
    // The catalog index represents the complete key set, shared across brands.
    val byBrand:Map<String,List<Model>> by lazy {
        models.groupBy{IrBrands.id(it.brand)}.values.associate{rows->
            val ordered=rows.sortedBy{it.type!="电视"}
            val brand=ordered.first().brand
            brand to ordered.groupBy{it.index}.values.map{same->
                val names=same.flatMap{it.name.split(" / ")}.distinct().joinToString(" / ")
                same.first().copy(brand=brand,name=names)
            }
        }
    }
    fun keys(model:Model)=IrKey.entries.filter{groups[model.index][it.ordinal]>=0}
    fun profile(model:Model)=IrProfile(model.name.substringBefore(" / ").let{if(it.startsWith(model.brand,true))it else model.brand+" · "+it}.take(160),
        keys(model).associateWith{IrSignal.decode(waves[groups[model.index][it.ordinal]])})
}
