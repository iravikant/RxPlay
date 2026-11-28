package com.rxplay.app.feature.online

import com.rxplay.app.domain.YouTubeRef

/**
 * Page hosting the OFFICIAL YouTube IFrame Player. Video stays visible; nothing is extracted or hidden.
 * Values interpolated here come from [YouTubeRef], whose ids are validated against strict regexes.
 */
object YouTubeEmbedHtml {
    fun build(ref: YouTubeRef, origin: String): String {
        val vars = buildList {
            add("playsinline:1"); add("rel:0"); add("fs:0"); add("autoplay:1"); add("enablejsapi:1")
            add("origin:'$origin'")
            if (ref.startSec > 0) add("start:${ref.startSec}")
            if (ref.playlistId != null) { add("list:'${ref.playlistId}'"); add("listType:'playlist'") }
        }.joinToString(",")
        val videoLine = ref.videoId?.let { "videoId:'$it'," }.orEmpty()
        return """
<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;height:100%;background:#000;overflow:hidden}#p{position:absolute;inset:0;width:100%;height:100%}</style>
</head><body><div id="p"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var player;
function onYouTubeIframeAPIReady(){
  player = new YT.Player('p',{width:'100%',height:'100%',$videoLine playerVars:{$vars},
    events:{
      onReady:function(){Rx.onReady();report();},
      onStateChange:function(e){Rx.onState(e.data);report();},
      onError:function(e){Rx.onError(e.data);}
    }});
}
function report(){try{var d=player.getVideoData();if(d&&d.title){Rx.onTitle(d.title);}}catch(x){}}
function rxPlay(){try{if(player){player.playVideo();}}catch(x){}}
function rxPause(){try{if(player){player.pauseVideo();}}catch(x){}}
</script></body></html>
""".trimIndent()
    }

    fun errorMessage(code: Int): String = when (code) {
        2 -> "This YouTube link doesn't look valid."
        5 -> "The YouTube player hit an error. Try again."
        100 -> "This video was removed or is private."
        101, 150, 152 -> "The owner doesn't allow this video to play outside YouTube. Use “Open in YouTube”."
        153 -> "YouTube refused to embed this video (player configuration error 153). Use “Open in YouTube”."
        else -> "This video can't be played here (error $code). Use “Open in YouTube”."
    }
}
