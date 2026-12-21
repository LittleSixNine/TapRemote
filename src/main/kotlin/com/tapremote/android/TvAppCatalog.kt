package com.tapremote.android

// Curated priority, not a usage chart. Store IDs and evidence: docs/TV-apps.csv.
internal object TvAppCatalog {
    private val ids="""
        # 全球视频
        com.google.ios.youtube
        com.netflix.Netflix
        com.disney.disneyplus
        com.amazon.aiv.AIVApp
        com.wbd.stream
        com.wbd.hbomax
        com.hulu.plus
        com.cbsvideo.app
        com.cbs.canada.app
        com.peacocktv.peacock
        com.crunchyroll.iphone
        com.adrise.tubitv
        tv.pluto.ios
        com.google.ios.youtubekids
        com.google.ios.youtubeunplugged
        com.kanal5.play
        com.starz.starzplay
        com.skyshowtime.skyshowtime
        com.viki.viki-ios
        tv.wuaki.Wuakitv-Player
        com.mubi.mubiapp
        tv.twitch
        com.dailymotion.dailymotion
        com.vimeo
        com.justwatch.justwatch
        net.comeandsee.thechosen
        com.play.universal
        com.epix.epixnow
        tv.fubo.mobile
        com.kick.mobile
        com.vudu.VuduIosClient
        # 地区视频
        ru.rt.itv
        net.laftel.Laftel
        com.viettel.TV360
        com.vnpt.media.mobileb2c
        com.digiturk.ligtv
        com.todtv.tod
        com.BECi.ThaiTV3
        uk.co.bbc.iplayer
        com.itv.itvplayer
        com.canalplusdistrib.mycanal.prod
        de.prosiebensat1digital.seventv
        de.zdf.mediathek.universal
        com.rtlinteractive.tvnow
        com.tf1.applitf1
        de.swr.avp.ard.tablet
        fr.francetv.apps.pluzz
        com.prisatv.yomvi
        it.rainet.ipad.raitv
        com.globo.hydra
        com.univision.prendetv
        tv.abema.AbemaTV
        jp.unext.mediaplayer
        com.tving.iphone001
        kr.co.captv.pooqV2
        com.qiyi.tvos.video.tw
        com.chocolabs.dramacrazy
        net.hinet.hichannel
        tv.viu.viutv
        in.startv.hotstar
        com.msmpl.sonyliviphone
        net.mbc.shahid-iphone
        com.osn.go
        com.multichoice.dstvguideipad
        tv.sabcplus.vod
        au.com.stan
        au.net.abc.ABCiView
        ca.bellmedia.cravetv
        ca.cbc.CBCTV
        nz.co.tvnz.ondemand.iphone
        dk.dr.tv
        se.svtplay.mobil
        ru.kinopoisk
        com.coupang.play
        com.kmk.vidio
        com.tencent.qqlivei18n
        dk.tv2.play
        ie.rte.playermobile
        it.mediaset.video.iphone
        pt.rtp.rtpplay
        vn.dzones.viehub
        pl.tvp.tvpvod
        com.trt.tabii.ios
        com.ertflix.app
        cz.voyo
        nl.omroep.uitzendinggemist
        nl.nlziet.nlziet
        com.keshet.makoVODiphone
        com.mediacorp.toggle
        com.singtel.play.release
        com.abscbni.tfctv
        net.megogo.app
        vn.vtv.VTVGo
        ftel.rad.fptplay
        com.ais.mimo.AISPlaybox
        com.monofilm.doonung
        com.antena3.atresplayer
        com.tieto.yle.areena.for.ipad
        no.nrk.nrktvapp
        be.rtbf.auvio
        hr.telekom.ios.maxtvp
        cz.iprima.app
        ro.voyo
        ru.mts.tvh
        com.exxen.ios
        com.mediaworks.TV3Now
        com.taiwanmobile.myVideo1
        com.litv.mobile.as.lep
        es.rtve.HDiPad
        com.kddi.ios.videopassiphone
        au.com.streamotion.ares.prod
        com.swm.live
        au.com.ninemsn.jump-in
        com.frograms.WATCHAPLAY
        jp.hulu.atv
        be.vrt.vrtnu
        ch.zappn
        ch.srf.srfplayer
        ch.zattoo.app.iphone
        pl.cyfrowypolsat.cpgo
        dk.yousee.unifiedapp
        fr.m6.m6replay
        co.benx.weverse
        com.ptsplus.app
        tv.molotov.MolotovAppProd
        cz.t-mobile.tvgo
        tw.friday.video.iphone
        net.oqee.appleos
        uk.co.channel4.ios.4od
        com.bskyb.nowtv
        com.canalplus.canalplus
        no.get.tv.appletv
        com.gmm.one
        com.vivamax.vivamaxph
        com.vodafone.vtv.pt
        se.harbourfront.viasatondemand
        fi.mtvkatsomo.app
        com.sanomaentertainment.ruutu
        no.tv2.sumo
        com.teliasonera.playplus.telia
        se.tv4.tv4play
        com.parsifal.Starz
        co.panarabmedia.watchit
        com.airtel.wynkpremiere
        com.aha.ahaflix
        com.catchplay.AsiaPlay
        com.litv.as.ofiii
        com.tvs.truevisionsnow
        jp.co.fujitv.fujitvondemandviewer
        jp.or.nhk.nhkworld.tv
        cz.motion.ivysilani
        com.trgain.mikrogain
        io.tiv.mobile.joj
        com.tvn-2.appletv
        com.tvaa.z5weyyak
        Jokula.Spilarinn
        app.simpleplus.ve
        bo.entel.mobile.ipad.myMinerva
        com.afromobile.afromobile
        com.aljazeera360
        com.alnoor.alnoortv
        com.cisneros.venevision.app
        com.endavomedia.dmiondemand
        com.gss-media.iptv.arenacloud
        com.gto.YuppTV.iPhone
        com.mediablocks.televen
        com.melita.tveverywhere
        ru.ivi
        tv.sweet.player.SWEET.TV
        lt.lrt.epika
        si.popplus.popplus
        com.channel5.demand5
        UK.CO.UKTV.DAVE
        com.bskyb.nowtv.intl
        ie.tv3.3player
        com.tg4.tg4player
        au.com.sbs.ondemand
        com.networkten.epg
        tv.accedo.telecomNZ.Lightbox
        CA.BELL.FIBEREMOTE
        com.radiocanada.toutv
        com.videotron.clubillico
        com.videotron.helixtv
        com.rogers.ignitetv
        com.telus.nscreen
        com.canwest.GlobalVideo
        com.fox.foxone
        com.cbsbrand.video
        com.att.tv
        com.nbcuni.telemundo.tve
        br.com.netcombo.now.iphone
        com.dla.ClaroVideo
        com.directv.dtvlatam
        com.caliente.ios
        com.canela.ott
        com.rcntv.rcntv
        com.pdi.enjoy.ColombiaGo
        com.pdi.enjoy.MovistarTV-Peru
        com.pdi.enjoy.On-Video
        com.pdi.enjoy.Play
        com.eltelon.zapping
        tv.mirada.iris.izzigo
        com.toolboxott.winplay
        tv.arte.plus7
        com.bouyguestelecom.btv
        de.exaring.waipu
        de.telekom.magentatv
        de.sky.skyonline
        de.zattoo.app.iphone
        at.zappn
        at.simplitv.ott
        com.redbull.ServusTV
        ch.rts.rtsplayer
        ch.srgssr.playsuisse.tv
        com.swisscom.tv2
        com.libertyglobal.upctv.switzerland
        salt.tv.app
        com.filmin.filmin
        it.telecomitalia.cubovision
        com.homedia.sky
        pt.sapo.mobile.iphone.tmn.meomobile
        pt.zononline.iphone
        nl.rtl.videoland.v2
        # 本地影音与直播
        com.firecore.infuse
        com.plexapp.plex
        com.kimen.aptvpro
        emby.media.emby-tvos
        org.jellyfin.swiftfin
        org.videolan.vlc-ios
        com.mac.utility.media.hub
        com.mgapps.iptvx
        com.nakiostudio.uhf.ios
        com.smarters.smartiptvLite
        com.wuziqi.SenPlayer
        com.techsmarters.smarterspro
        com.fredrikburmester.streamyfin
        com.trovuplayer.Trovu
        org.bcnlab.LiquidFin
        org.moonfin.app
        # 体育
        com.espn.ScoreCenter
        com.dazn.theApp
        com.nbaimd.gametime.universal
        com.formula1.ott
        com.nfl.gamecenter
        com.mlb.AtBatUniversal
        com.nhl.gc1112.free
        com.ufc.UFCTV
        com.uie.foxsports
        H443NM7F8H.CBSSportsApp
        com.nbcuni.com.nbcsports.liveextra
        com.rogers.sportsnet.sportsnet
        ca.tsn.iphoneapp
        au.com.streamotion.kayo
        com.mlssoccer.mls
        com.generamobile.lfpiPhone
        com.icc.app
        br.com.sportv.premierefc
        ca.rds.go
        com.bt.btsport
        com.digiturk.iq
        com.ssportplus.dice
        com.sporttv.app
        com.turner.mmod2011temp
        fr.sfr.sfrsport
        de.telekom.basketball
        kr.co.spotvnow.app
        com.worldrugbypass.app
        nz.co.skytv.fanpass
        tv.willow
        # 音乐与播客
        com.spotify.client
        com.aspiro.TIDAL
        com.amazon.mp3.AmazonCloudPlayer
        com.deezer.Deezer
        com.pandora
        com.qobuz.music
        au.com.shiftyjelly.podcasts
        au.com.podcastoneaustralia
        uk.co.utvgb.talksport
        cz.rozhlas.mujrozhlas
        # 新闻
        com.cnn.iphone
        com.zumobi.msnbc
        com.H443NM7F8H.CBSNews
        com.abcnews.ABCNews
        com.foxnews.foxnews
        com.bloomberg.Bloomberg
        com.nbcuni.cnbc.cnbcrtipad
        de.tagesschau.Tagesschau
        com.msnbc.rachelmaddow.ipad
        com.newsmax.newsmaxapp
        # 游戏与工具
        com.valvesoftware.SteamLink17
        com.moonlight-stream.Moonlight
        com.ookla.speedtest
        com.nordvpn.NordVPN
        io.tailscale.ipn.ios
        com.surfshark.vpnclient.ios
        ch.protonmail.vpn
        com.calm.calmapp
        com.adobe.lrmobilephone
        eu.virtualtraining.rouvy.ios
        com.icandiapps.nightsky
    """.lineSequence().map{it.trim()}.filter{it.isNotEmpty() && !it.startsWith("#")}.toList()
    val ranks=ids.mapIndexed{i,id->id.lowercase() to (i+1)*100}.toMap()
    // Each row names installed apps to promote after Apple TV, YouTube and Netflix.
    // These are recommendations, not country restrictions.
    private val regional="""
        AE net.mbc.shahid-iphone com.osn.go com.parsifal.Starz co.panarabmedia.watchit
        AR com.directv.dtvlatam com.pdi.enjoy.On-Video com.dla.ClaroVideo com.univision.prendetv
        AT at.zappn de.sky.skyonline com.rtlinteractive.tvnow at.simplitv.ott de.swr.avp.ard.tablet de.zdf.mediathek.universal com.redbull.ServusTV com.canalplus.canalplus
        AU au.com.stan au.net.abc.ABCiView au.com.ninemsn.jump-in com.swm.live au.com.streamotion.ares.prod au.com.sbs.ondemand com.networkten.epg au.com.streamotion.kayo
        BE be.vrt.vrtnu be.rtbf.auvio com.tf1.applitf1
        BG tv.sweet.player.SWEET.TV
        BH com.parsifal.Starz net.mbc.shahid-iphone com.osn.go com.trt.tabii.ios
        BO bo.entel.mobile.ipad.myMinerva com.univision.prendetv
        BR com.globo.hydra br.com.netcombo.now.iphone br.com.sportv.premierefc
        CA ca.bellmedia.cravetv ca.cbc.CBCTV CA.BELL.FIBEREMOTE com.radiocanada.toutv ca.tsn.iphoneapp com.rogers.sportsnet.sportsnet com.videotron.clubillico com.videotron.helixtv com.rogers.ignitetv
        CH ch.srf.srfplayer com.homedia.sky com.swisscom.tv2 ch.zappn com.tf1.applitf1 ch.rts.rtsplayer tv.arte.plus7 com.libertyglobal.upctv.switzerland
        CL com.directv.dtvlatam com.univision.prendetv com.eltelon.zapping com.pdi.enjoy.Play
        CN com.firecore.infuse com.kimen.aptvpro com.plexapp.plex com.mac.utility.media.hub emby.media.emby-tvos org.jellyfin.swiftfin com.qiyi.tvos.video.tw com.tencent.qqlivei18n
        CO com.toolboxott.winplay com.rcntv.rcntv com.dla.ClaroVideo com.univision.prendetv com.directv.dtvlatam com.pdi.enjoy.ColombiaGo
        CR com.univision.prendetv com.dla.ClaroVideo
        CY com.ertflix.app
        CZ cz.voyo cz.iprima.app com.canalplusdistrib.mycanal.prod cz.motion.ivysilani cz.t-mobile.tvgo tv.sweet.player.SWEET.TV
        DE de.prosiebensat1digital.seventv com.rtlinteractive.tvnow de.zdf.mediathek.universal de.swr.avp.ard.tablet de.sky.skyonline de.telekom.magentatv de.exaring.waipu
        DK dk.dr.tv dk.tv2.play dk.yousee.unifiedapp se.harbourfront.viasatondemand
        DO com.univision.prendetv com.dla.ClaroVideo
        DZ net.mbc.shahid-iphone com.osn.go com.trt.tabii.ios com.parsifal.Starz com.tvaa.z5weyyak
        EC com.univision.prendetv com.dla.ClaroVideo com.directv.dtvlatam com.eltelon.zapping
        EE tv.sweet.player.SWEET.TV se.harbourfront.viasatondemand
        EG net.mbc.shahid-iphone co.panarabmedia.watchit com.osn.go com.parsifal.Starz com.trt.tabii.ios
        ES com.prisatv.yomvi es.rtve.HDiPad com.antena3.atresplayer com.filmin.filmin
        FI com.tieto.yle.areena.for.ipad fi.mtvkatsomo.app com.sanomaentertainment.ruutu se.harbourfront.viasatondemand
        FR com.canalplusdistrib.mycanal.prod fr.francetv.apps.pluzz com.tf1.applitf1 fr.m6.m6replay tv.molotov.MolotovAppProd tv.arte.plus7 net.oqee.appleos
        GB uk.co.bbc.iplayer com.itv.itvplayer uk.co.channel4.ios.4od com.bskyb.nowtv com.channel5.demand5 UK.CO.UKTV.DAVE
        GH com.multichoice.dstvguideipad
        GR com.ertflix.app
        GT com.univision.prendetv com.dla.ClaroVideo
        HK tv.viu.viutv com.tencent.qqlivei18n com.kimen.aptvpro com.firecore.infuse com.plexapp.plex com.qiyi.tvos.video.tw
        HR hr.telekom.ios.maxtvp
        HU tv.sweet.player.SWEET.TV com.canalplusdistrib.mycanal.prod
        ID com.kmk.vidio com.tencent.qqlivei18n com.catchplay.AsiaPlay
        IE com.bskyb.nowtv.intl ie.rte.playermobile ie.tv3.3player com.tg4.tg4player uk.co.channel4.ios.4od
        IL com.keshet.makoVODiphone net.mbc.shahid-iphone
        IN in.startv.hotstar com.msmpl.sonyliviphone com.airtel.wynkpremiere com.aha.ahaflix
        IS Jokula.Spilarinn
        IT it.rainet.ipad.raitv it.mediaset.video.iphone it.telecomitalia.cubovision
        JO net.mbc.shahid-iphone com.osn.go com.parsifal.Starz co.panarabmedia.watchit com.trt.tabii.ios com.aljazeera360
        JP jp.unext.mediaplayer tv.abema.AbemaTV jp.hulu.atv jp.co.fujitv.fujitvondemandviewer com.kddi.ios.videopassiphone jp.or.nhk.nhkworld.tv
        KE com.multichoice.dstvguideipad
        KR com.tving.iphone001 kr.co.captv.pooqV2 com.coupang.play com.frograms.WATCHAPLAY net.laftel.Laftel
        KW net.mbc.shahid-iphone com.osn.go com.parsifal.Starz co.panarabmedia.watchit com.trt.tabii.ios
        KZ ru.kinopoisk ru.ivi ru.mts.tvh net.megogo.app
        LB net.mbc.shahid-iphone co.panarabmedia.watchit com.osn.go com.trt.tabii.ios com.parsifal.Starz
        LK com.msmpl.sonyliviphone com.gto.YuppTV.iPhone
        LT lt.lrt.epika
        LU com.tf1.applitf1 com.canalplusdistrib.mycanal.prod com.rtlinteractive.tvnow
        LV net.megogo.app tv.sweet.player.SWEET.TV
        MA net.mbc.shahid-iphone com.osn.go com.parsifal.Starz com.trt.tabii.ios com.alnoor.alnoortv
        MT com.melita.tveverywhere
        MX com.univision.prendetv com.dla.ClaroVideo tv.mirada.iris.izzigo com.caliente.ios
        MY com.tencent.qqlivei18n com.kmk.vidio com.qiyi.tvos.video.tw
        NG com.multichoice.dstvguideipad
        NL nl.rtl.videoland.v2 nl.omroep.uitzendinggemist nl.nlziet.nlziet com.canalplus.canalplus
        NO no.nrk.nrktvapp no.tv2.sumo se.harbourfront.viasatondemand no.get.tv.appletv
        NZ nz.co.tvnz.ondemand.iphone com.mediaworks.TV3Now tv.accedo.telecomNZ.Lightbox nz.co.skytv.fanpass
        OM net.mbc.shahid-iphone com.osn.go com.parsifal.Starz com.trt.tabii.ios com.endavomedia.dmiondemand
        PA com.univision.prendetv com.tvn-2.appletv
        PE com.dla.ClaroVideo com.pdi.enjoy.MovistarTV-Peru com.directv.dtvlatam com.univision.prendetv
        PH com.abscbni.tfctv com.vivamax.vivamaxph
        PK com.parsifal.Starz com.msmpl.sonyliviphone
        PL com.canalplusdistrib.mycanal.prod pl.tvp.tvpvod pl.cyfrowypolsat.cpgo tv.sweet.player.SWEET.TV net.megogo.app
        PT pt.rtp.rtpplay pt.zononline.iphone com.vodafone.vtv.pt pt.sapo.mobile.iphone.tmn.meomobile
        PY com.univision.prendetv com.dla.ClaroVideo
        QA com.parsifal.Starz net.mbc.shahid-iphone com.osn.go com.msmpl.sonyliviphone co.panarabmedia.watchit
        RO ro.voyo tv.sweet.player.SWEET.TV
        RS com.gss-media.iptv.arenacloud
        RU ru.ivi ru.kinopoisk ru.mts.tvh
        SA net.mbc.shahid-iphone com.osn.go com.parsifal.Starz co.panarabmedia.watchit com.trt.tabii.ios
        SE se.svtplay.mobil se.tv4.tv4play se.harbourfront.viasatondemand com.teliasonera.playplus.telia
        SG com.mediacorp.toggle com.singtel.play.release com.tencent.qqlivei18n in.startv.hotstar
        SI si.popplus.popplus
        SK io.tiv.mobile.joj com.canalplusdistrib.mycanal.prod tv.sweet.player.SWEET.TV
        TH com.gmm.one com.tencent.qqlivei18n com.tvs.truevisionsnow com.ais.mimo.AISPlaybox com.monofilm.doonung com.BECi.ThaiTV3
        TN net.mbc.shahid-iphone com.osn.go com.trt.tabii.ios com.parsifal.Starz com.tencent.qqlivei18n co.panarabmedia.watchit
        TR com.trt.tabii.ios com.exxen.ios com.dazn.theApp
        TW com.chocolabs.dramacrazy net.hinet.hichannel com.qiyi.tvos.video.tw tw.friday.video.iphone com.taiwanmobile.myVideo1 com.litv.mobile.as.lep com.ptsplus.app com.tencent.qqlivei18n com.catchplay.AsiaPlay
        TZ com.multichoice.dstvguideipad
        UA net.megogo.app tv.sweet.player.SWEET.TV
        UG com.multichoice.dstvguideipad com.afromobile.afromobile
        US com.hulu.plus com.peacocktv.peacock com.google.ios.youtubeunplugged com.cbsvideo.app com.adrise.tubitv tv.pluto.ios com.espn.ScoreCenter com.fox.foxone com.att.tv com.cbsbrand.video
        UY com.directv.dtvlatam com.univision.prendetv com.dla.ClaroVideo
        VE app.simpleplus.ve com.cisneros.venevision.app com.mediablocks.televen com.univision.prendetv
        VN vn.vtv.VTVGo com.viettel.TV360 ftel.rad.fptplay vn.dzones.viehub com.vnpt.media.mobileb2c
        ZA com.multichoice.dstvguideipad tv.sabcplus.vod
    """.trimIndent().lines().associate{row->
        row.substringBefore(' ') to row.substringAfter(' ').lowercase().split(' ')
    }
    val regions get()=regional.keys
    fun promoted(country:String)=regional[country].orEmpty()
    fun priority(id:String,country:String):Int{
        val key=id.lowercase()
        val local=promoted(country).indexOf(key)
        if(local>=0)return 201+local
        return when(key){
            "com.apple.tvwatchlist","com.apple.tv"->0
            "com.hbo.hbonow","com.hbo.hbomax"->ranks.getValue("com.wbd.stream")
            "com.apple.tvmusic","com.apple.music"->ranks.getValue("com.spotify.client")-1
            "com.apple.podcasts"->ranks.getValue("com.spotify.client")+1
            else->ranks[key] ?: if(key.startsWith("com.apple."))100001 else 100000
        }
    }
}
