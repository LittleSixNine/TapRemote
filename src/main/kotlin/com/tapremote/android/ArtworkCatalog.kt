package com.tapremote.android

import java.io.File
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

internal object ArtworkCatalog {
    private val assets=setOf(
        "arcade","fitness","sing","tvappstore","tvhomesharing","tvmusic","tvphotos",
        "tvsearch","tvsettings","tvwatchlist","campo","facetime","podcasts"
    )
    fun system(id:String):String? {
        val key=id.lowercase(Locale.ROOT)
        if(!key.startsWith("com.apple."))return null
        val name=when(val suffix=key.removePrefix("com.apple.")){
            "music"->"tvmusic"
            "tv"->"tvwatchlist"
            "mobileslideshow"->"tvphotos"
            else->suffix
        }
        if(name !in assets)return null
        val ending=when(name){
            "tvappstore","tvsettings","arcade"->"-large.png"
            "sing","tvhomesharing","tvsearch","campo"->".png"
            else->".jpg"
        }
        return "tv-art/$name$ending"
    }

    fun tvVariant(path:String):String =
        path.substringAfterLast('/').substringBeforeLast('.').removeSuffix("-large")+".webp"

    fun bundled(id:String,title:String,storeArt:Boolean):String? {
        system(id)?.let{return it}
        if(!storeArt)return null
        val key=id.lowercase(Locale.ROOT)
        return if(key=="com.wbd.stream" || key=="com.hbo.hbonow" || key=="com.hbo.hbomax" ||
            title.trim().equals("HBO Max",true) || title.trim().equals("HBOMax",true))
            "tv-art/hbomax.jpg" else null
    }

    private val size=Regex("/[0-9]+x[0-9]+bb[.](jpg|jpeg|png|webp)$",RegexOption.IGNORE_CASE)
    fun banner(url:URL):URL? {
        if(url.protocol!="https" || url.port != -1 || url.userInfo!=null ||
            !url.host.endsWith(".mzstatic.com",true))return null
        return URL("https",url.host,size.replace(url.path,"/400x240bb.jpg")+
            (url.query?.let{"?"+it} ?: ""))
    }
}

internal class ArtworkCache(private val dir:File, private val limit:Long=32L*1024*1024){
    private fun file(key:String):File {
        val hex=MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString(""){"%02x".format(it)}
        return File(dir,hex+".art")
    }
    fun read(key:String,age:Long):ByteArray? {
        val f=file(key)
        if(!f.isFile)return null
        if(f.length()>2_000_000 || System.currentTimeMillis()-f.lastModified() !in 0L..age){
            f.delete()
            return null
        }
        return f.readBytes()
    }
    fun remove(key:String){file(key).delete()}
    @Synchronized fun write(key:String,bytes:ByteArray){
        dir.mkdirs()
        val tmp=File.createTempFile("art",".part",dir)
        try {
            tmp.writeBytes(bytes)
            Files.move(tmp.toPath(),file(key).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        }finally{tmp.delete()}
        val entries=dir.listFiles()?.filter{it.extension=="art"}?.sortedBy{it.lastModified()} ?: return
        var total=entries.sumOf{it.length()}
        for((index,entry) in entries.withIndex()){
            if(total<=limit && entries.size-index<=512)break
            val length=entry.length()
            if(entry.delete())total-=length
        }
    }
}
