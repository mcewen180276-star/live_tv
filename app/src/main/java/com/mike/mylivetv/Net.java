package com.mike.mylivetv;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import org.json.*;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.util.*;
import java.text.SimpleDateFormat;

final class Net {
    static final int MAX_LIST=12*1024*1024;
    static String encode(String q){try{return URLEncoder.encode(q,"UTF-8");}catch(Exception e){return "";}}
    static HttpURLConnection open(String address) throws IOException {
        if(!Stream.web(address))throw new IOException("Not an HTTP(S) address");
        URL url=new URL(address);
        for(int i=0;i<5;i++){
            HttpURLConnection c=(HttpURLConnection)url.openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(9000);c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent","MyLiveTV/1.1 (Android; personal live media player)");
            int status=c.getResponseCode();
            if(status==301||status==302||status==303||status==307||status==308){
                String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("Redirect has no destination");
                url=new URL(url,loc);if(!Stream.web(url.toString()))throw new IOException("Unsupported redirect");continue;
            }
            if(status<200||status>=300){c.disconnect();throw new IOException("HTTP "+status);}
            return c;
        }
        throw new IOException("Too many redirects");
    }
    static byte[] bytes(InputStream in,int limit,boolean truncate)throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int size=0;
        while(size<limit){int n=in.read(buf,0,Math.min(buf.length,limit-size));if(n<0)return out.toByteArray();out.write(buf,0,n);size+=n;}
        if(!truncate&&in.read()!=-1)throw new IOException("Source exceeds size limit");return out.toByteArray();
    }
    static String read(String url,int limit)throws IOException{
        HttpURLConnection c=open(url);try(InputStream in=c.getInputStream()){return new String(bytes(in,limit,false),StandardCharsets.UTF_8);}finally{c.disconnect();}
    }
    static String probe(Stream s){
        if(s.page())return "Web page • open to check";
        if(Stream.rtsp(s.url))return "RTSP • test playback directly";
        HttpURLConnection c=null;
        try{
            c=open(s.url);String ct=String.valueOf(c.getContentType()).toLowerCase(Locale.ROOT);
            try(InputStream in=c.getInputStream()){
                if(ct.contains("text/html"))return "Web page • use browser";
                if(ct.startsWith("video/")||ct.startsWith("audio/")||ct.equals("application/octet-stream")&&!("HLS".equals(s.type)||"DASH".equals(s.type)))return in.read()<0?"Empty response":"Stream responding • play to verify";
                byte[] prefix=bytes(in,65536,true);String sample=new String(prefix,StandardCharsets.UTF_8);
                if(sample.contains("#EXTM3U")&&Playlist.hls(sample)){int h=Playlist.maxHeight(sample);return h>0?"HLS responding • up to "+h+"p":"HLS responding • play to verify";}
                if(sample.contains("<MPD"))return "DASH responding • play to verify";
                if(sample.toLowerCase(Locale.ROOT).contains("<html"))return "Web page • use browser";
                if(prefix.length>0&&ct.contains("mpegurl"))return "Playlist responding • play to verify";
                return "Response received • format unconfirmed";
            }
        }catch(Exception e){return "Unavailable • "+(e instanceof SocketTimeoutException?"Timed out":e.getMessage());}finally{if(c!=null)c.disconnect();}
    }
    static JSONArray json(Collection<Stream> items)throws JSONException{
        JSONArray a=new JSONArray();for(Stream s:items){JSONObject o=new JSONObject();o.put("n",s.name);o.put("u",s.url);o.put("g",s.group);o.put("s",s.source);o.put("i",s.id);o.put("c",s.country);o.put("l",s.language);o.put("t",s.type);a.put(o);}return a;
    }
    static List<Stream> streams(String data)throws JSONException{
        JSONArray a=new JSONArray(data);List<Stream> list=new ArrayList<>();
        for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);String u=o.optString("u");if(Stream.media(u))list.add(new Stream(o.optString("n"),u,o.optString("g"),o.optString("s"),o.optString("i"),o.optString("c"),o.optString("l"),o.optString("t")));}return list;
    }
    static List<Stream> radio(String q,boolean broad)throws Exception{
        List<Stream> out=new ArrayList<>();int pages=broad?2:1,limit=broad?100:70;
        for(int p=0;p<pages;p++){
            String address="https://de1.api.radio-browser.info/json/stations/search?hidebroken="+(!broad)+"&limit="+limit+"&offset="+(p*limit)+"&order=clickcount&reverse=true&name="+encode(q);
            JSONArray a;
            try{a=new JSONArray(read(address,2*1024*1024));}catch(Exception e){if(p==0)throw e;break;}
            for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);
                String url=Stream.clean(o.optString("url_resolved"),o.optString("url"));
                String label=o.optInt("lastcheckok",1)==0?"Radio Browser • reported offline":"Radio Browser";
                if(Stream.web(url))out.add(new Stream(o.optString("name"),url,"Radio",label,o.optString("stationuuid"),o.optString("country"),o.optString("language"),o.optInt("hls")==1?"HLS":Stream.infer(url,false)));
            }
            if(a.length()<limit)break;
        }
        return new ArrayList<>(new LinkedHashSet<>(out));
    }
    static List<Stream> liveSearch(String q,boolean broad)throws Exception{
        // Public creator pages only. No extraction of protected players or access tokens.
        List<Stream> out=new ArrayList<>();int pages=broad?3:1,limit=50;
        for(int p=0;p<pages;p++){
            String url="https://sepiasearch.org/api/v1/search/videos?start="+(p*limit)+"&count="+limit+"&nsfw=false&isLive=true&search="+encode(q);
            JSONArray a;try{a=new JSONObject(read(url,3*1024*1024)).optJSONArray("data");}catch(Exception e){if(p==0)throw e;break;}
            if(a==null)break;
            for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);
                if(!o.optBoolean("isLive",false)||o.optBoolean("nsfw",false))continue;
                JSONObject priv=o.optJSONObject("privacy");if(priv!=null&&priv.optInt("id",1)!=1)continue;
                JSONObject lic=o.optJSONObject("licence");boolean open=lic!=null&&lic.optInt("id",0)>=1&&lic.optInt("id",0)<=7;
                // Public creators may reserve rights while allowing viewing through their own page.
                if(!broad&&!open)continue;
                String page=o.optString("url");JSONObject lang=o.optJSONObject("language");
                if(Stream.web(page))out.add(new Stream(o.optString("name"),page,"Live events",open?"PeerTube • open licence":"PeerTube • rights unverified",o.optString("uuid"),"",lang==null?"":lang.optString("label"),"PAGE"));
            }
            if(a.length()<limit)break;
        }
        return new ArrayList<>(new LinkedHashSet<>(out));
    }
    static Map<String,String> guide(String url)throws Exception{
        HttpURLConnection c=open(url);
        try(InputStream raw=c.getInputStream();BufferedInputStream buf=new BufferedInputStream(raw)){
            buf.mark(2);int b1=buf.read(),b2=buf.read();buf.reset();
            InputStream unpacked=b1==31&&b2==139?new GZIPInputStream(buf):buf;
            byte[] data=bytes(unpacked,32*1024*1024,false);
            XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setInput(new ByteArrayInputStream(data),"UTF-8");
            Map<String,String> now=new HashMap<>(),next=new HashMap<>();Map<String,Long> nextTime=new HashMap<>();
            long time=System.currentTimeMillis();
            int event=p.getEventType();String channel=null,title=null;long start=0,stop=0;
            while(event!=XmlPullParser.END_DOCUMENT){
                if(event==XmlPullParser.START_TAG){
                    if("programme".equals(p.getName())){channel=p.getAttributeValue(null,"channel");title=null;start=xmlTime(p.getAttributeValue(null,"start"));stop=xmlTime(p.getAttributeValue(null,"stop"));}
                    else if("title".equals(p.getName())&&channel!=null&&title==null)title=p.nextText();
                }else if(event==XmlPullParser.END_TAG&&"programme".equals(p.getName())){
                    if(channel!=null&&title!=null&&start>0){if(start<=time&&stop>time)now.put(channel,title);else if(start>time&&start<nextTime.getOrDefault(channel,Long.MAX_VALUE)){nextTime.put(channel,start);next.put(channel,title);}}channel=null;
                }event=p.next();
            }
            Map<String,String> output=new HashMap<>();Set<String> keys=new HashSet<>(now.keySet());keys.addAll(next.keySet());
            for(String k:keys)output.put(k,(now.containsKey(k)?"Now: "+now.get(k):"No current listing")+(next.containsKey(k)?"  •  Next: "+next.get(k):""));return output;
        }finally{c.disconnect();}
    }
    static long xmlTime(String s){if(s==null)return 0;try{
        SimpleDateFormat f=new SimpleDateFormat(s.trim().length()>14?"yyyyMMddHHmmss Z":"yyyyMMddHHmmss",Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));f.setLenient(false);return f.parse(s.trim()).getTime();
    }catch(Exception e){return 0;}}
}
