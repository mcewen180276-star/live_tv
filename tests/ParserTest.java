package com.mike.mylivetv;
import java.util.*;
public class ParserTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        String input="\uFEFF#EXTM3U\r\n#EXTINF:-1 tvg-id=\"tv.one\" group-title=\"News, TV\" tvg-country=\"UK\",News One\r\nhttps://example.com/live.m3u8?x=1\r\n#EXTINF:-1 tvg-id=\"tv.one\",News One HD\nhttps://example.org/live.mpd\n#EXTINF:-1,Site\nhttps://www.youtube.com/watch?v=1\n#EXTINF:-1,Invalid\nfile:///etc/passwd\n";
        List<Stream> p=Playlist.parse(input,"Test",null,false);
        check(p.size()==3,"3 valid streams");check(p.get(0).group.equals("News, TV"),"quoted comma");check(p.get(0).type.equals("HLS"),"HLS query");check(p.get(1).type.equals("DASH"),"DASH");
        check(p.get(2).page(),"platform page");check(Playlist.group(p).size()==2,"ID grouping");
        check(p.get(0).matches("news uk"),"multi-term search");
        String hls="#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1920x1080\nvariant.m3u8\n";
        check(Playlist.parse(hls,"User","https://example.org/main.m3u8",false).size()==1,"HLS is one stream not channels");
        check(Playlist.maxHeight(hls)==1080,"height");check(Playlist.parse("#EXTM3U\n#EXTINF:-1,Local\nstream.m3u8","User","https://example.com/list.m3u",false).get(0).url.equals("https://example.com/stream.m3u8"),"relative");
        check(!Stream.web("https://user:secret@example.com"),"reject embedded userinfo");
        System.out.println("Parser, grouping, filters and quality tests passed.");
    }
}
