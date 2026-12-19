package com.mike.mylivetv;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

final class Stream {
    final String name, url, group, source, id, country, language, type;
    Stream(String name,String url,String group,String source,String id,String country,String language,String type) {
        this.name = clean(name,"Untitled stream"); this.url=url.trim(); this.group=clean(group,"TV");
        this.source=clean(source,"Personal"); this.id=clean(id,""); this.country=clean(country,"");
        this.language=clean(language,""); this.type=clean(type,"AUTO");
    }
    static String clean(String s,String fallback){ return s==null||s.trim().isEmpty()?fallback:s.trim(); }
    static boolean web(String url) {
        try { URI u=URI.create(url); return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme())) && u.getHost()!=null && u.getUserInfo()==null; } catch(Exception e){return false;}
    }
    static boolean rtsp(String url) {
        try { URI u=URI.create(url); return "rtsp".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null && u.getUserInfo()==null; } catch(Exception e){return false;}
    }
    static boolean media(String url){return web(url)||rtsp(url);}
    static String path(String url) { try{return URI.create(url).getPath().toLowerCase(Locale.ROOT);}catch(Exception ex){return "";} }
    static String infer(String url,boolean pageByDefault) {
        if(rtsp(url))return "RTSP";
        String p=path(url);
        if(p.endsWith(".m3u8")||p.endsWith(".m3u")) return "HLS";
        if(p.endsWith(".mpd")) return "DASH";
        if(p.endsWith(".html")||p.endsWith(".htm"))return "PAGE";
        if(p.endsWith(".mp4")||p.endsWith(".webm")||p.endsWith(".mp3")||p.endsWith(".aac")||p.endsWith(".ts")||p.endsWith(".ogg")||p.endsWith(".m4a"))return "AUTO";
        if(p.endsWith(".flv")||p.endsWith(".mkv")||p.endsWith(".flac")||p.endsWith(".wav")||p.endsWith(".mpeg")||p.endsWith(".mpg"))return "AUTO";
        return pageByDefault?"PAGE":"AUTO";
    }
    boolean page(){return "PAGE".equals(type);}
    boolean matches(String q){
        String all=(name+" "+group+" "+source+" "+country+" "+language+" "+type).toLowerCase(Locale.ROOT);
        for(String part:q.toLowerCase(Locale.ROOT).trim().split("\\s+")) if(!all.contains(part))return false;
        return true;
    }
    String key(){
        if(!id.isEmpty()) return "id:"+id.toLowerCase(Locale.ROOT);
        String normalized=name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
        // Unknown country: group only exact labelled names in the same category.
        return normalized+"|"+country.toLowerCase(Locale.ROOT)+"|"+group.toLowerCase(Locale.ROOT);
    }
    @Override public boolean equals(Object other){return other instanceof Stream && url.equals(((Stream)other).url);}
    @Override public int hashCode(){return Objects.hash(url);}
}
