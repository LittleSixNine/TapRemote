package com.tapremote.android

internal object AppOrderTest {
    fun run(){
        check(TvAppCatalog.ranks.size==300)
        check(TvAppCatalog.regions.size==88)
        val ids=TvAppCatalog.ranks.keys
        val apple="com.apple.TVWatchList"
        val netflix="com.netflix.Netflix"
        val youtube="com.google.ios.youtube"
        val local="uk.co.bbc.iplayer"
        val other="example.not.catalogued"
        val items=listOf(other,local,"com.disney.disneyplus",apple,youtube,netflix).map{it to it}
        val saved=listOf(other,local,netflix,youtube,apple,"com.disney.disneyplus")
        for(region in TvAppCatalog.regions){
            val promoted=TvAppCatalog.promoted(region)
            check(promoted.isNotEmpty() && promoted.all{it in ids} && promoted.distinct()==promoted){region}
            val all=(ids+apple).map{it to it}
            val sorted=AppOrder.arrange(all,AppOrder.DEFAULT,emptyList(),region=region)
            check(sorted.first().first==apple && sorted.drop(3).take(promoted.size).map{it.first}==promoted){region}
            check(sorted.toSet()==all.toSet())
        }
        fun ordered(mode:Int,counts:Map<String,Long>,hide:Set<String> = emptySet(),region:String="GB")=
            AppOrder.arrange(items,mode,emptyList(),hide,counts,region).map{it.first}
        val base=ordered(AppOrder.DEFAULT,emptyMap())
        check(base.take(4)==listOf(apple,youtube,netflix,local))
        check(base==ordered(AppOrder.FREQUENCY,emptyMap()))
        check(ordered(AppOrder.DEFAULT,emptyMap(),region="ZZ")[3]=="com.disney.disneyplus")
        val usage=mapOf(other to 20L,local to 12L,netflix to 12L)
        val ranked=ordered(AppOrder.FREQUENCY,usage)
        check(ranked.take(3)==listOf(other,netflix,local))
        val start=AppOrder.Sections(ranked,emptyList())
        val hidden=start.drop(other,true,0,ranked)
        check(hidden.follows(ranked) && hidden.shown==ordered(AppOrder.FREQUENCY,usage,setOf(other)))
        check(hidden.drop(other,false,999,ranked)==start)
        check(!start.drop(netflix,false,0,ranked).follows(ranked))
        check((0..3).all{AppOrder.mode(it)==AppOrder.DEFAULT})
        check(AppOrder.mode(4)==AppOrder.FREQUENCY)
        check(AppOrder.arrange(items,AppOrder.DEFAULT,saved,setOf(other)).map{it.first}==saved.drop(1))
        check(AppOrder.arrange(items,AppOrder.DEFAULT,saved).map{it.first}==saved)
        check(AppOrder.arrange(items,AppOrder.FREQUENCY,saved,usage=usage).map{it.first}==saved)
        check(AppOrder.arrange(items,AppOrder.FREQUENCY,saved,usage=mapOf(apple to 1L)).first().first==apple)
        check(AppOrder.mergeOrder(listOf("a","b","c"),listOf("c","a","d"),setOf("b"))==listOf("c","b","a","d"))
        check(AppOrder.mergeOrder(emptyList(),saved,emptySet())==saved)
        check(ordered(AppOrder.DEFAULT,usage)==base)
        check(AppOrder.usageKey("A")!=AppOrder.usageKey("B"))
        check(AppOrder.regionKey("A")!=AppOrder.regionKey("B"))
        println("PASS 300 TV IDs, 88 profiles, regional ties, hidden and restored counts, custom order")
    }
}
