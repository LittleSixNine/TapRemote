package com.tapremote.android

import java.net.URL
import java.nio.file.Files

object ArtworkTest {
    @JvmStatic fun main(args:Array<String>){
        val names="Arcade Fitness Sing TVAppStore TVHomeSharing TVMusic TVPhotos TVSearch TVSettings TVWatchList campo facetime podcasts"
        val paths=names.split(" ").map{checkNotNull(ArtworkCatalog.system("com.apple.$it"))}
        check(paths.toSet().size==13)
        check(paths.map(ArtworkCatalog::tvVariant)==names.split(" ").map{it.lowercase()+".webp"})
        val hbo="tv-art/hbomax.jpg"
        check(ArtworkCatalog.bundled("com.wbd.stream","Max",true)==hbo)
        check(ArtworkCatalog.bundled("com.hbo.hbonow","Max",true)==hbo)
        check(ArtworkCatalog.bundled("other.id","HBO Max",true)==hbo)
        check(ArtworkCatalog.bundled("other.id","Max",true)==null)
        check(ArtworkCatalog.bundled("com.wbd.stream","HBO Max",false)==null)
        check(ArtworkCatalog.bundled("com.apple.TVSettings","Settings",false)=="tv-art/tvsettings-large.png")
        check(paths.toSet()+hbo==java.io.File("dependencies.lock").readLines().map{it.split(" ")[1]}.filter{it.startsWith("tv-art/")}.toSet())
        check(ArtworkCatalog.system("com.apple.Music")=="tv-art/tvmusic.jpg")
        check(ArtworkCatalog.system("other.tvphotos")==null)
        check(ArtworkCatalog.system("com.apple.tv")=="tv-art/tvwatchlist.jpg")
        check(paths.count{it.endsWith(".jpg")}==6 && paths.count{it.endsWith("-large.png")}==3)
        check(ArtworkCatalog.banner(URL("https://is1.mzstatic.com/ab/512x512bb.png?v=1"))?.file=="/ab/400x240bb.jpg?v=1")
        check(ArtworkCatalog.banner(URL("https://wrongmzstatic.com/a"))==null)
        check(ArtworkCatalog.banner(URL("http://is1.mzstatic.com/a"))==null)
        val dir=Files.createTempDirectory("tap-art").toFile()
        try{
            val cache=ArtworkCache(dir,6)
            val bytes=byteArrayOf(1,2,3,4)
            cache.write("a",bytes)
            check(ArtworkCache(dir).read("a",60000)!!.contentEquals(bytes))
            cache.write("a",bytes)
            check(dir.listFiles()!!.single().setLastModified(1))
            cache.write("b",bytes)
            check(cache.read("a",Long.MAX_VALUE)==null && cache.read("b",60000)!=null)
            check(dir.listFiles()!!.single().setLastModified(1))
            check(cache.read("b",60000)==null)
        }finally{dir.deleteRecursively()}
        println("PASS 13 system icons, HBO Max aliases and opt-out, 400x240 CDN addresses, disk restart, replacement, eviction and expiry")
    }
}
