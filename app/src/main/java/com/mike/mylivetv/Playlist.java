package com.mike.mylivetv;

import java.net.URI;
import java.util.*;
import java.util.regex.*;

final class Playlist {
    static final Pattern ATTR=Pattern.compile("([a-zA-Z0-9_-]+)\\s*=\\s*\"([^\"]*)\"|([a-zA-Z0-9_-]+)\\s*=\\s*([^\\s,]+)");
    static final Pattern RES=Pattern.compile("RESOLUTION=\\d+x(\\d+)",Pattern.CASE_INSENSITIVE);
    static Map<String,String> attributes(String s) {
        HashMap<String,String> out=new HashMap<>(); Matcher m=ATTR.matcher(s);
        while(m.find())out.put((m.group(1)!=null?m.group(1):m.group(3)).toLowerCase(Locale.ROOT),m.group(2)!=null?m.group(2):m.group(4));
        return out;
    }
    static int outsideComma(String line){boolean quote=false; for(int i=0;i<line.length();i++){char c=line.charAt(i);if(c=='"')quote=!quote;if(c==','&&!quote)return i;}return -1;}
    static boolean hls(String s){return s.contains("#EXT-X-STREAM-INF")||s.contains("#EXT-X-TARGETDURATION")||s.contains("#EXT-X-MEDIA-SEQUENCE")||s.contains("#EXT-X-VERSION");}
    static int maxHeight(String s){Matcher m=RES.matcher(s);int h=0;while(m.find())try{h=Math.max(h,Integer.parseInt(m.group(1)));}catch(NumberFormatException ignored){}return h;}
    static String resolve(String base,String path){
        try{return base==null||base.isEmpty()?path:URI.create(base).resolve(path).toString();}catch(Exception e){return "";}
    }
    static List<Stream> parse(String s,String source,String base,boolean radio) {
        LinkedHashMap<String,Stream> out=new LinkedHashMap<>();
        if(s.replace("\uFEFF","").trim().toLowerCase(Locale.ROOT).startsWith("[playlist]"))return parsePls(s,source,base,radio);
        boolean relativeAllowed=s.contains("#EXTM3U")||s.contains("#EXTINF:");
        if(hls(s)){if(Stream.web(base))out.put(base,new Stream("Live stream",base,radio?"Radio":"TV",source,"","","","HLS"));return new ArrayList<>(out.values());}
        String pending=null;Map<String,String> a=Collections.emptyMap();
        for(String raw:s.replace("\uFEFF","").split("\\r?\\n")){
            String line=raw.trim(); if(line.isEmpty())continue;
            if(line.startsWith("#EXTINF:")){
                int comma=outsideComma(line); a=attributes(comma<0?line:line.substring(0,comma));
                pending=comma<0?a.get("tvg-name"):line.substring(comma+1).trim();
            }else if(!line.startsWith("#")){
                String url=Stream.media(line)?line:relativeAllowed?resolve(base,line):"";
                if(Stream.web(url)||(source.startsWith("My ")&&Stream.rtsp(url))){
                    String name=Stream.clean(pending,Stream.clean(a.get("tvg-name"),URI.create(url).getHost()));
                    String group=radio?"Radio":Stream.clean(a.get("group-title"),"TV");
                    String type=Stream.infer(url,false);
                    // Known video-platform pages go to their own player rather than being scraped.
                    String host=URI.create(url).getHost().toLowerCase(Locale.ROOT);
                    if(host.equals("youtu.be")||host.endsWith(".youtube.com")||host.equals("youtube.com")||host.endsWith(".twitch.tv")||host.equals("twitch.tv")||host.endsWith(".dailymotion.com")||host.equals("dailymotion.com")||host.equals("vimeo.com")||host.endsWith(".vimeo.com")||host.endsWith(".youtube-nocookie.com"))type="PAGE";
                    out.putIfAbsent(url,new Stream(name,url,group,source,a.get("tvg-id"),country(a,group),a.get("tvg-language"),type));
                    if(out.size()>=25000)break;
                }
                pending=null;a=Collections.emptyMap();
            }
        }
        return new ArrayList<>(out.values());
    }
    static List<Stream> parsePls(String text,String source,String base,boolean radio){
        Map<Integer,String> files=new TreeMap<>(), titles=new HashMap<>();
        Pattern entry=Pattern.compile("(?i)^(file|title)([0-9]+)=(.*)$");
        for(String raw:text.split("\\r?\\n")){
            Matcher m=entry.matcher(raw.trim());if(!m.matches())continue;
            int n;try{n=Integer.parseInt(m.group(2));}catch(Exception e){continue;}
            if(n<1||n>25000)continue;
            (m.group(1).equalsIgnoreCase("file")?files:titles).put(n,m.group(3).trim());
        }
        LinkedHashMap<String,Stream> out=new LinkedHashMap<>();
        for(Map.Entry<Integer,String> e:files.entrySet()){
            String u=resolve(base,e.getValue());
            if(!Stream.web(u)&&!(source.startsWith("My ")&&Stream.rtsp(u)))continue;
            String title=Stream.clean(titles.get(e.getKey()),URI.create(u).getHost());
            out.putIfAbsent(u,new Stream(title,u,radio?"Radio":"TV",source,"","","",Stream.infer(u,false)));
        }
        return new ArrayList<>(out.values());
    }
    static String country(Map<String,String> a,String group) {
        String known=Stream.clean(a.get("tvg-country"),"");
        if(!known.isEmpty())return known;
        String id=Stream.clean(a.get("tvg-id"),""); int dot=id.lastIndexOf('.');
        if(dot>=0&&id.length()-dot==3){String code=id.substring(dot+1).toUpperCase(Locale.ROOT);
            if(!code.equals("TV")&&Arrays.asList(Locale.getISOCountries()).contains(code))return new Locale("",code).getDisplayCountry(Locale.ENGLISH);
        }
        String g=group.toLowerCase(Locale.ROOT);
        if(g.contains("reino unido")||g.contains("united kingdom")||g.contains("🇬🇧"))return "United Kingdom";
        if(g.contains("españa")||g.contains("spain")||g.contains("🇪🇸"))return "Spain";
        if(g.contains("estados unidos")||g.contains("🇺🇸"))return "United States";
        return "";
    }
    static List<List<Stream>> group(Collection<Stream> items) {
        LinkedHashMap<String,List<Stream>> grouped=new LinkedHashMap<>();Set<String> seen=new HashSet<>();
        for(Stream s:items)if(seen.add(s.url)){grouped.computeIfAbsent(s.key(),k->new ArrayList<>()).add(s);}
        return new ArrayList<>(grouped.values());
    }
}
