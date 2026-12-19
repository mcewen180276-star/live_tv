package com.mike.mylivetv;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class Store {
    final Context context;
    Store(Context c){context=c;}
    List<Stream> read(String name){
        try(FileInputStream in=new AtomicFile(new File(context.getFilesDir(),name+".json")).openRead()){return Net.streams(new String(Net.bytes(in,Net.MAX_LIST*3,false),StandardCharsets.UTF_8));}catch(Exception e){return new ArrayList<>();}
    }
    synchronized boolean write(String name,Collection<Stream> items){
        AtomicFile f=new AtomicFile(new File(context.getFilesDir(),name+".json"));FileOutputStream out=null;
        try{byte[] b=Net.json(items).toString().getBytes(StandardCharsets.UTF_8);out=f.startWrite();out.write(b);f.finishWrite(out);return true;}
        catch(Exception e){if(out!=null)f.failWrite(out);return false;}
    }
    static List<Stream> seed(){
        List<Stream> s=new ArrayList<>();
        add(s,"BBC iPlayer","https://www.bbc.co.uk/iplayer","UK","UK");
        add(s,"BBC News","https://www.bbc.co.uk/news","News","UK");
        add(s,"ITVX","https://www.itv.com/watch","UK","UK");
        add(s,"Channel 4","https://www.channel4.com/","UK","UK");
        add(s,"5","https://www.channel5.com/","UK","UK");
        add(s,"STV Player","https://player.stv.tv/","UK","UK");
        add(s,"Sky News","https://news.sky.com/watch-live","News","UK");
        add(s,"BBC Sport","https://www.bbc.co.uk/sport","Sport","UK");
        add(s,"FIFA+","https://www.plus.fifa.com/","Sport","World");
        add(s,"Pluto TV","https://pluto.tv/","Free TV","World");
        add(s,"Rakuten TV","https://www.rakuten.tv/","Films","World");
        add(s,"Plex Free TV","https://watch.plex.tv/live-tv","Free TV","World");
        add(s,"GB News","https://www.youtube.com/@GBNewsOnline/live","News","UK");
        add(s,"Euronews","https://www.euronews.com/live","News","Europe");
        add(s,"ABC News Australia","https://iview.abc.net.au/show/abc-news-24","News","Australia");
        add(s,"France 24","https://www.france24.com/en/live","News","France");
        add(s,"DW English","https://www.dw.com/en/live-tv/channel-english","News","Germany");
        add(s,"Al Jazeera English","https://www.aljazeera.com/live","News","Qatar");
        add(s,"NHK World Japan","https://www3.nhk.or.jp/nhkworld/en/live/","News","Japan");
        add(s,"NASA Live","https://www.nasa.gov/live/","Science","USA");
        add(s,"EarthCam","https://www.earthcam.com/","Webcams","World");
        add(s,"BBC Sounds","https://www.bbc.co.uk/sounds","Radio","UK");
        return s;
    }
    static void add(List<Stream> list,String name,String url,String group,String country){list.add(new Stream(name,url,group,"Broadcaster / provider","",""+country,"","PAGE"));}
}
