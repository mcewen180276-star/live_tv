package com.mike.mylivetv;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.text.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

@androidx.media3.common.util.UnstableApi
public class MainActivity extends Activity {
    static final int BG=0xff101827,PANEL=0xff1B293B,TEXT=0xffF2F5FA,MUTED=0xffA6B6CC,ACCENT=0xff43D8C1;
    static final String[] DIR_NAMES={"Teleonline","TDTChannels"};
    static final String[] DIR_URLS={"https://teleonline.github.io/listas/tv.m3u8","https://www.tdtchannels.com/lists/tv_mpd.m3u8"};
    static final String[] FILTERS={"All","UK","TV","News","Sport","Films","Radio","Webcams","Live events","Favourites","Recent","My sources","Web pages","Untested","Responding","Unavailable","Unconfirmed"};
    static final String[] QUALITIES={"Auto","480p","720p","1080p","2160p"};
    final ExecutorService io=Executors.newFixedThreadPool(3);
    final android.os.Handler handler=new android.os.Handler(Looper.getMainLooper());
    final Map<String,String> health=new HashMap<>();
    final Map<String,String> guide=new HashMap<>();
    final List<Stream> listings=new ArrayList<>(),favs=new ArrayList<>(),recent=new ArrayList<>(),personal=new ArrayList<>(),found=new ArrayList<>();
    final List<List<Stream>> rows=new ArrayList<>();
    Store store; SharedPreferences prefs; ExoPlayer player; PlayerView playerView;
    LinearLayout root,header,body,viewPane,listPane,controls,searchLine,filterLine;
    TextView status,now,playing,summary; EditText search; Spinner mode,quality; ListView list;
    ChannelAdapter adapter; Button discover,full; Stream active;
    List<Stream> candidates=new ArrayList<>(); int attempt=0,searchEpoch=0; boolean ready=false,refreshing=false,fullScreen=false,closing=false;
    final List<String> playlistUrls=new ArrayList<>();
    String foundQuery="";
    volatile int batchEpoch=0; boolean batchChecking=false;
    boolean broad(){return prefs.getBoolean("broadDiscovery",true);}
    static boolean success(String health){return health!=null&&(health.startsWith("Playback verified")||health.contains("responding"));}
    static boolean failure(String health){return health!=null&&(health.startsWith("Unavailable")||health.startsWith("Playback failed")||health.startsWith("Empty response"));}
    int healthRank(Stream s){String h=health.get(s.url);return success(h)?0:h==null?1:failure(h)?3:2;}
    String streamStatus(Stream s){
        String h=health.get(s.url);if(h!=null)return h;
        if(s.page())return "Web player • untested";
        if(s.source.contains("reported offline"))return "Directory reports offline • untested here";
        return s.type+" • untested";
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);store=new Store(this);prefs=getSharedPreferences("settings",MODE_PRIVATE);
        favs.addAll(store.read("favourites"));recent.addAll(store.read("recent"));personal.addAll(store.read("personal"));playlistUrls.addAll(Arrays.asList(prefs.getString("playlists","").split("\\n")));playlistUrls.removeIf(String::isEmpty);
        rebuildCatalog();
        player=new ExoPlayer.Builder(this).build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){
                if(active==null)return;
                if(state==Player.STATE_BUFFERING){playing.setText("Connecting…");ready=false;}
                if(state==Player.STATE_READY){ready=true;health.put(active.url,"Playback verified");playing.setText("Playing • "+active.source);render();}
                if(state==Player.STATE_ENDED)playing.setText("Stream ended");
            }
            @Override public void onVideoSizeChanged(VideoSize v){if(active!=null&&v.height>0)playing.setText("Playing • "+v.height+"p • "+active.source);}
            @Override public void onPlayerError(PlaybackException e){
                if(active==null)return;health.put(active.url,"Playback failed • "+e.getErrorCodeName());render();
                if(attempt+1<candidates.size()){playing.setText("Trying backup source…");handler.post(()->{if(!closing&&attempt+1<candidates.size())playAt(attempt+1);});}
                else playing.setText("Unable to play • "+e.getErrorCodeName()+" • try Sources / browser");
            }
        });
        buildUi();applyQuality();render();
        if(System.currentTimeMillis()-prefs.getLong("lastRefresh",0)>86400000L)refresh(false);
    }
    int dp(float v){return (int)(getResources().getDisplayMetrics().density*v+.5f);}
    GradientDrawable rounded(int color,int r){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));return d;}
    LinearLayout stack(boolean vertical){LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);return l;}
    TextView label(String s,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    Button btn(String s,Runnable fn,boolean primary){
        Button b=new Button(this);b.setText(s);b.setTextSize(12);b.setAllCaps(false);b.setMinHeight(dp(40));b.setMinimumHeight(dp(40));b.setPadding(dp(9),0,dp(9),0);
        b.setTextColor(primary?BG:TEXT);b.setBackground(rounded(primary?ACCENT:PANEL,9));b.setOnClickListener(v->fn.run());return b;
    }
    void fill(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void item(LinearLayout l,View v,int width,float weight){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width,dp(44),weight);p.setMargins(dp(2),dp(3),dp(2),dp(3));l.addView(v,p);}
    Spinner spinner(String[] values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setBackground(rounded(PANEL,9));s.setPadding(dp(6),0,dp(6),0);return s;}
    void buildUi(){
        root=stack(true);root.setBackgroundColor(BG);root.setPadding(dp(10),dp(6),dp(10),dp(6));
        if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets ins=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(ins.left+(fullScreen?0:dp(10)),ins.top+(fullScreen?0:dp(6)),ins.right+(fullScreen?0:dp(10)),ins.bottom+(fullScreen?0:dp(6)));return in;});
        setContentView(root);
        header=stack(true);fill(root,header);
        LinearLayout top=stack(false);top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=label("MY LIVE TV",23,TEXT,true);top.addView(title,new LinearLayout.LayoutParams(0,dp(44),1));title.setGravity(Gravity.CENTER_VERTICAL);
        item(top,btn("Sources",this::manageSources,false),-2,0);item(top,btn("⋮",this::more,false),dp(44),0);fill(header,top);
        searchLine=stack(false);searchLine.setGravity(Gravity.CENTER_VERTICAL);search=new EditText(this);search.setSingleLine(true);search.setTextSize(15);search.setTextColor(TEXT);search.setHintTextColor(MUTED);search.setHint("Search channels, sport, country…");search.setSelectAllOnFocus(false);search.setPadding(dp(12),0,dp(6),0);search.setBackground(rounded(PANEL,9));search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        item(searchLine,search,0,1);discover=btn(broad()?"Deep search":"Discover",this::discover,true);item(searchLine,discover,-2,0);fill(header,searchLine);
        search.setOnEditorActionListener((v,id,e)->{if(id==EditorInfo.IME_ACTION_SEARCH){discover();return true;}return false;});
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int st,int before,int count){render();}public void afterTextChanged(Editable e){}});
        filterLine=stack(false);mode=spinner(FILTERS);mode.setSelection(Math.max(0,Math.min(FILTERS.length-1,prefs.getInt("filter",0))));item(filterLine,mode,0,1);item(filterLine,btn("Web search",this::webSearch,false),-2,0);item(filterLine,btn("🎙",this::voice,false),dp(46),0);fill(header,filterLine);
        mode.setOnItemSelectedListener(new Selected(()->{prefs.edit().putInt("filter",mode.getSelectedItemPosition()).apply();render();}));status=label("Search or discover • "+listings.size()+" saved sources",12,MUTED,false);status.setPadding(dp(4),dp(2),0,dp(4));fill(header,status);
        body=stack(false);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        viewPane=stack(true);viewPane.setPadding(dp(2),dp(2),dp(2),dp(2));
        playerView=new PlayerView(this);playerView.setPlayer(player);playerView.setUseController(true);playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);playerView.setBackgroundColor(Color.BLACK);playerView.setKeepScreenOn(true);
        viewPane.addView(playerView,new LinearLayout.LayoutParams(-1,dp(185)));
        now=label("Choose a live channel",17,TEXT,true);now.setPadding(dp(4),dp(6),dp(4),0);now.setMaxLines(2);fill(viewPane,now);
        playing=label("Official pages open in your browser",12,MUTED,false);playing.setPadding(dp(4),dp(2),dp(4),dp(5));fill(viewPane,playing);
        controls=stack(false);item(controls,btn("Stop",()->stopPlayback(),false),0,1);quality=spinner(QUALITIES);quality.setSelection(Math.max(0,Math.min(4,prefs.getInt("quality",0))));item(controls,quality,0,1);full=btn("Full screen",this::toggleFull,true);item(controls,full,0,1);fill(viewPane,controls);
        quality.setOnItemSelectedListener(new Selected(()->applyQuality()));
        listPane=stack(true);summary=label("",13,MUTED,true);summary.setPadding(dp(4),dp(5),0,dp(5));fill(listPane,summary);
        list=new ListView(this);list.setDivider(new android.graphics.drawable.ColorDrawable(BG));list.setDividerHeight(dp(5));list.setCacheColorHint(Color.TRANSPARENT);adapter=new ChannelAdapter();list.setAdapter(adapter);listPane.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        list.setOnItemClickListener((p,v,pos,id)->{if(pos<rows.size())select(new ArrayList<>(rows.get(pos)));});
        list.setOnItemLongClickListener((p,v,pos,id)->{if(pos<rows.size())channelMenu(new ArrayList<>(rows.get(pos)));return true;});
        layoutBody();root.requestApplyInsets();
    }
    class Selected implements AdapterView.OnItemSelectedListener {final Runnable run;Selected(Runnable r){run=r;}public void onItemSelected(AdapterView<?> a,View v,int i,long l){run.run();}public void onNothingSelected(AdapterView<?> a){}}
    void layoutBody(){
        if(body==null)return;body.removeAllViews();boolean wide=getResources().getConfiguration().screenWidthDp>=620;
        header.setVisibility(fullScreen?View.GONE:View.VISIBLE);now.setVisibility(fullScreen?View.GONE:View.VISIBLE);playing.setVisibility(fullScreen?View.GONE:View.VISIBLE);
        if(fullScreen){body.setOrientation(LinearLayout.VERTICAL);body.addView(viewPane,new LinearLayout.LayoutParams(-1,-1));playerView.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));full.setText("Exit full screen");}
        else if(wide){body.setOrientation(LinearLayout.HORIZONTAL);body.addView(viewPane,new LinearLayout.LayoutParams(0,-1,1.15f));body.addView(listPane,new LinearLayout.LayoutParams(0,-1,1));playerView.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));full.setText("Full screen");}
        else {body.setOrientation(LinearLayout.VERTICAL);body.addView(viewPane,new LinearLayout.LayoutParams(-1,-2));body.addView(listPane,new LinearLayout.LayoutParams(-1,0,1));int w=getResources().getDisplayMetrics().widthPixels-dp(24);playerView.setLayoutParams(new LinearLayout.LayoutParams(-1,Math.min(dp(220),w*9/16)));full.setText("Full screen");}
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);layoutBody();}
    void toggleFull(){fullScreen=!fullScreen;layoutBody();if(Build.VERSION.SDK_INT>=30){WindowInsetsController c=getWindow().getInsetsController();if(c!=null){if(fullScreen){c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);c.hide(WindowInsets.Type.systemBars());}else c.show(WindowInsets.Type.systemBars());}}else getWindow().getDecorView().setSystemUiVisibility(fullScreen?5894:0);root.requestApplyInsets();}
    void applyQuality(){if(quality==null||player==null)return;int p=quality.getSelectedItemPosition();prefs.edit().putInt("quality",p).apply();int[] h={Integer.MAX_VALUE,480,720,1080,2160},w={Integer.MAX_VALUE,854,1280,1920,3840};player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setMaxVideoSize(w[p],h[p]).build());}
    void rebuildCatalog(){listings.clear();listings.addAll(Store.seed());for(int i=0;i<DIR_NAMES.length;i++)listings.addAll(store.read("directory"+i));for(String url:playlistUrls)listings.addAll(store.read(cacheName(url)));listings.addAll(personal);}
    String cacheName(String u){return "userlist_"+Integer.toHexString(u.hashCode());}
    void render(){
        if(adapter==null||search==null||mode==null)return;
        String q=search.getText().toString().trim();String filter=String.valueOf(mode.getSelectedItem());
        HashSet<Stream> online=new HashSet<>(found);
        Collection<Stream> base;
        if(filter.equals("Favourites"))base=favs;else if(filter.equals("Recent"))base=recent;else {List<Stream> all=new ArrayList<>(listings);all.addAll(found);base=all;}
        List<Stream> matching=new ArrayList<>();
        for(Stream s:base){
            if(!s.matches(q)&&!(q.equalsIgnoreCase(foundQuery)&&online.contains(s)))continue;String g=s.group.toLowerCase(Locale.ROOT),name=s.name.toLowerCase(Locale.ROOT);
            boolean keep=true;
            switch(filter){
                case "UK":keep=s.country.equalsIgnoreCase("GB")||s.country.toLowerCase(Locale.ROOT).contains("uk")||s.country.toLowerCase(Locale.ROOT).contains("united kingdom")||g.equals("uk");break;
                case "TV":keep=!g.equals("radio")&&!g.equals("webcams")&&!g.equals("live events");break;
                case "News":keep=g.contains("news")||name.contains("news")||g.contains("noticias")||g.contains("informativ");break;
                case "Sport":keep=g.contains("sport")||name.contains("sport")||g.contains("deporte");break;
                case "Films":keep=g.contains("film")||g.contains("movie")||g.contains("cine");break;
                case "Radio":keep=g.contains("radio");break;
                case "Webcams":keep=g.contains("webcam");break;
                case "Live events":keep=g.contains("live events");break;
                case "My sources":keep=s.source.startsWith("My ");break;
                case "Web pages":keep=s.page();break;
                case "Untested":keep=health.get(s.url)==null;break;
                case "Responding":keep=success(health.get(s.url));break;
                case "Unavailable":keep=failure(health.get(s.url))||s.source.contains("reported offline");break;
                case "Unconfirmed":keep=health.get(s.url)!=null&&!success(health.get(s.url))&&!failure(health.get(s.url));break;
            }
            if(keep)matching.add(s);
        }
        rows.clear();rows.addAll(Playlist.group(matching));
        if(!filter.equals("Recent")&&!filter.equals("Favourites"))rows.sort((a,b)->{
            Stream x=a.get(0),y=b.get(0);
            if(q.isEmpty()&&filter.equals("All")){int rank=Boolean.compare(!x.source.equals("Broadcaster / provider"),!y.source.equals("Broadcaster / provider"));if(rank!=0)return rank;}
            return x.name.compareToIgnoreCase(y.name);
        });
        int streams=0;for(List<Stream> row:rows)streams+=row.size();
        summary.setText(rows.size()+" channels / "+streams+" sources"+(rows.isEmpty()?" • try Discover or Web search":" • hold for options"));adapter.notifyDataSetChanged();
    }
    boolean starred(Stream s){return favs.stream().anyMatch(f->f.key().equals(s.key()));}
    class ChannelAdapter extends BaseAdapter {
        public int getCount(){return rows.size();}public Object getItem(int p){return rows.get(p);}public long getItemId(int p){return p;}
        public View getView(int pos,View old,android.view.ViewGroup parent){
            List<Stream> options=rows.get(pos);Stream s=options.get(0);
            LinearLayout row=stack(false);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(8),dp(6),dp(7),dp(6));row.setBackground(rounded(PANEL,10));row.setMinimumHeight(dp(64));
            TextView icon=label(s.page()?"WEB":s.group.equalsIgnoreCase("Radio")?"FM":"TV",11,ACCENT,true);icon.setGravity(Gravity.CENTER);icon.setBackground(rounded(0xff264959,8));row.addView(icon,new LinearLayout.LayoutParams(dp(44),dp(42)));
            LinearLayout info=stack(true);info.setPadding(dp(9),0,dp(4),0);TextView title=label(s.name,15,TEXT,true);title.setMaxLines(2);fill(info,title);
            String meta=s.group+" • "+s.source+(s.country.isEmpty()?"":" • "+s.country)+(options.size()>1?" • "+options.size()+" sources":"");
            TextView sub=label(meta,11,MUTED,false);sub.setMaxLines(2);fill(info,sub);
            String detail=streamStatus(s);
            int stateColor=success(health.get(s.url))?ACCENT:failure(health.get(s.url))?0xffFA9C9C:0xffE8BD82;
            TextView detailView=label(detail,11,stateColor,false);detailView.setMaxLines(2);fill(info,detailView);
            String epg=guide.get(s.id);if(epg!=null){TextView guideView=label(epg,11,MUTED,false);guideView.setMaxLines(2);fill(info,guideView);}
            row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            Button star=btn(starred(s)?"★":"☆",()->toggleFav(options),false);star.setFocusable(false);star.setTextSize(22);row.addView(star,new LinearLayout.LayoutParams(dp(43),dp(42)));return row;
        }
    }
    void toggleFav(List<Stream> options){
        boolean removing=starred(options.get(0));if(removing)favs.removeIf(s->s.key().equals(options.get(0).key()));else favs.addAll(options);
        if(!store.write("favourites",favs))toast("Could not save favourites");render();
    }
    void remember(Stream s){recent.removeIf(r->r.url.equals(s.url));recent.add(0,s);while(recent.size()>80)recent.remove(recent.size()-1);store.write("recent",recent);}
    void select(List<Stream> options){
        // Prefer playable streams, then offer page alternatives manually.
        List<Stream> direct=new ArrayList<>();for(Stream s:options)if(!s.page())direct.add(s);
        if(direct.isEmpty()){openPage(options.get(0));return;}direct.sort(Comparator.comparingInt(this::healthRank));candidates=direct;playAt(0);
    }
    void playAt(int index){
        if(index<0||index>=candidates.size())return;attempt=index;active=candidates.get(index);ready=false;
        now.setText(active.name);playing.setText("Connecting • "+active.source);remember(active);
        MediaItem.Builder m=new MediaItem.Builder().setUri(active.url);
        String checked=health.getOrDefault(active.url,"");
        if(active.type.equals("HLS")||checked.startsWith("HLS responding"))m.setMimeType(MimeTypes.APPLICATION_M3U8);
        else if(active.type.equals("DASH")||checked.startsWith("DASH responding"))m.setMimeType(MimeTypes.APPLICATION_MPD);
        player.setMediaItem(m.build());player.prepare();player.play();
    }
    void stopPlayback(){active=null;candidates=new ArrayList<>();player.stop();player.clearMediaItems();now.setText("Choose a live channel");playing.setText("Stopped");}
    void channelMenu(List<Stream> options){
        new AlertDialog.Builder(this).setTitle(options.get(0).name)
            .setItems(new String[]{"Choose source","Check stream availability","Open link in browser","Copy source link",""+(starred(options.get(0))?"Remove favourite":"Add favourite"),"Open with another player"},(d,n)->{
                if(n==0)chooseSource(options,false);else if(n==1)check(options);else if(n==2)chooseSource(options,true);else if(n==3){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Stream URL",options.get(0).url));toast("Copied");}else if(n==4)toggleFav(options);else chooseExternal(options);
            }).show();
    }
    void chooseSource(List<Stream> options,boolean web){
        String[] labels=new String[options.size()];for(int i=0;i<options.size();i++){Stream s=options.get(i);labels[i]=s.source+" • "+s.type+"\n"+Uri.parse(s.url).getHost()+" • "+streamStatus(s);}
        new AlertDialog.Builder(this).setTitle("Available sources").setItems(labels,(d,i)->{Stream s=options.get(i);if(web||s.page())openPage(s);else{candidates=new ArrayList<>();candidates.add(s);for(Stream x:options)if(!x.page()&&!x.url.equals(s.url))candidates.add(x);playAt(0);}}).show();
    }
    void chooseExternal(List<Stream> options){
        List<Stream> directs=new ArrayList<>();for(Stream s:options)if(!s.page())directs.add(s);
        if(directs.isEmpty()){toast("No direct media link; open the provider page instead");return;}
        String[] names=new String[directs.size()];for(int i=0;i<directs.size();i++)names[i]=directs.get(i).source+" • "+directs.get(i).type;
        new AlertDialog.Builder(this).setTitle("Select a stream for an external player").setItems(names,(d,i)->{
            Stream s=directs.get(i);try{
                Intent intent=new Intent(Intent.ACTION_VIEW);intent.setDataAndType(Uri.parse(s.url),s.group.equalsIgnoreCase("Radio")?"audio/*":"video/*");
                player.pause();startActivity(Intent.createChooser(intent,"Open with media player"));
            }catch(Exception e){toast("No compatible external media player installed");}
        }).show();
    }
    void check(List<Stream> options){
        status.setText("Checking up to 5 sources…");io.execute(()->{Map<String,String> results=new LinkedHashMap<>();for(Stream s:options.subList(0,Math.min(5,options.size())))results.put(s.url,Net.probe(s));
            ui(()->{health.putAll(results);render();status.setText("Checks complete • playback is the final test");StringBuilder b=new StringBuilder();for(Stream s:options)if(results.containsKey(s.url))b.append(s.source).append(": ").append(results.get(s.url)).append("\n\n");new AlertDialog.Builder(this).setTitle("Stream check").setMessage(b.toString().trim()).setPositiveButton("OK",null).show();});
        });
    }
    void checkVisible(){
        if(batchChecking){batchEpoch++;batchChecking=false;status.setText("Batch check stopped");return;}
        LinkedHashSet<Stream> unique=new LinkedHashSet<>();
        int first=list.getFirstVisiblePosition();
        boolean retry="Unavailable".equals(String.valueOf(mode.getSelectedItem()))||"Unconfirmed".equals(String.valueOf(mode.getSelectedItem()));
        for(int i=Math.max(0,first);i<rows.size()&&unique.size()<15;i++)for(Stream s:rows.get(i)){
            if(!s.page()&&Stream.web(s.url)&&(health.get(s.url)==null||retry))unique.add(s);
            if(unique.size()>=15)break;
        }
        if(unique.isEmpty()){toast("No eligible HTTP(S) streams from this position");return;}
        final List<Stream> work=new ArrayList<>(unique); final int epoch=++batchEpoch;
        batchChecking=true;status.setText("Checking "+work.size()+" results • 0/"+work.size());
        io.execute(()->{
            int completed=0;
            for(Stream s:work){
                if(batchEpoch!=epoch||Thread.currentThread().isInterrupted())break;
                String result=Net.probe(s); final int n=++completed;
                ui(()->{if(batchEpoch!=epoch)return;health.put(s.url,result);render();status.setText("Checking results • "+n+"/"+work.size());});
            }
            ui(()->{if(batchEpoch!=epoch)return;batchChecking=false;status.setText("Batch check complete • use status filters");});
        });
    }
    void ui(Runnable r){runOnUiThread(()->{if(!closing&&!isFinishing())r.run();});}
    void openPage(Stream s){remember(s);player.pause();open(s.url);render();}
    void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("No browser or app can open this link");}}
    void webSearch(){
        String query=search.getText().toString().trim();
        String q=query.isEmpty()?"free live television":query;
        new AlertDialog.Builder(this).setTitle("Search the web").setItems(new String[]{"Public live streams","Official broadcaster websites","YouTube live search"},(d,i)->{
            if(i==2)open("https://www.youtube.com/results?search_query="+Net.encode(q+" live"));
            else open("https://www.google.com/search?q="+Net.encode(q+(i==0?" public live stream":" official broadcaster live watch")));
        }).show();
    }
    void voice(){try{Intent i=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,"Search live channels");startActivityForResult(i,93);}catch(Exception e){toast("Voice search is unavailable on this device");}}
    void discover(){
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);search.clearFocus();
        String q=search.getText().toString().trim();String filter=String.valueOf(mode.getSelectedItem());int epoch=++searchEpoch;
        final boolean wideSearch=broad();foundQuery=q;
        found.clear();render();status.setText(wideSearch?"Deep search • including untested public listings…":"Searching public live sources…");discover.setEnabled(false);
        if(q.isEmpty()&&!filter.equals("Radio")){discover.setEnabled(true);refresh(true);return;}
        io.execute(()->{List<Stream> result=new ArrayList<>();List<String> errors=new ArrayList<>();
            if(filter.equals("Radio")||filter.equals("All"))try{result.addAll(Net.radio(q,wideSearch));}catch(Exception e){errors.add("radio");}
            if(!q.isEmpty()&&!filter.equals("Radio"))try{result.addAll(Net.liveSearch(q,wideSearch));}catch(Exception e){errors.add("live index");}
            ui(()->{if(epoch!=searchEpoch)return;found.clear();found.addAll(result);render();discover.setEnabled(true);status.setText(result.size()+" online listings"+(errors.isEmpty()?"":" • unavailable: "+String.join(", ",errors))+" • Web search for more");if(System.currentTimeMillis()-prefs.getLong("lastRefresh",0)>3600000L)refresh(false);});
        });
    }
    void refresh(boolean manual){
        if(refreshing){if(manual)toast("Already updating directories");return;}refreshing=true;status.setText("Updating live TV directories…");
        List<String> added=new ArrayList<>(playlistUrls);
        io.execute(()->{
            List<String> result=new ArrayList<>();int successes=0;
            for(int i=0;i<DIR_NAMES.length;i++){try{List<Stream> data=Playlist.parse(Net.read(DIR_URLS[i],Net.MAX_LIST),DIR_NAMES[i],DIR_URLS[i],false);if(data.isEmpty())throw new IOException("No channels returned");if(!store.write("directory"+i,data))throw new IOException("Save failed");result.add(DIR_NAMES[i]+": "+data.size());successes++;}catch(Exception e){result.add(DIR_NAMES[i]+": kept cache");}}
            for(String url:added){try{List<Stream> data=Playlist.parse(Net.read(url,Net.MAX_LIST),"My playlist",url,false);if(data.isEmpty())throw new IOException("No channels");store.write(cacheName(url),data);}catch(Exception ignored){}}
            final int ok=successes;
            ui(()->{refreshing=false;if(ok==DIR_NAMES.length)prefs.edit().putLong("lastRefresh",System.currentTimeMillis()).apply();rebuildCatalog();render();status.setText(String.join(" • ",result));if(manual&&ok==0)toast("Could not refresh directories; saved channels retained");});
        });
    }
    void manageSources(){new AlertDialog.Builder(this).setTitle("TV sources").setItems(new String[]{"Refresh online directories","Add playlist URL","Import M3U / PLS / text file","Add direct stream or page URL","Manage my saved sources","TV guide (XMLTV)",(broad()?"Deep search: ON":"Deep search: OFF")},(d,i)->{
        if(i==0)refresh(true);if(i==1)addUrl(true);if(i==2){Intent in=new Intent(Intent.ACTION_OPEN_DOCUMENT);in.addCategory(Intent.CATEGORY_OPENABLE);in.setType("*/*");startActivityForResult(in,94);}if(i==3)addUrl(false);if(i==4)removeSource();if(i==5)guideDialog();if(i==6)discoverySettings();
    }).show();}
    void addUrl(boolean playlist){
        LinearLayout form=stack(true);form.setPadding(dp(21),dp(4),dp(21),0);EditText title=new EditText(this),address=new EditText(this);title.setSingleLine();title.setHint("Name (optional)");address.setSingleLine();address.setHint(playlist?"https://…":"https://… or rtsp://…");address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);if(!playlist)fill(form,title);fill(form,address);
        Spinner type=spinner(new String[]{"Auto / media","HLS","DASH","Website","RTSP"});if(!playlist)fill(form,type);
        CheckBox consent=new CheckBox(this);consent.setText("I have permission to access this source.");fill(form,consent);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(playlist?"Add playlist":"Add stream or page").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{String url=address.getText().toString().trim();if(!(playlist?Stream.web(url):Stream.media(url))){address.setError(playlist?"Enter an HTTP(S) URL":"Enter an HTTP(S) or RTSP URL");return;}if(!consent.isChecked()){toast("Confirm authorised access");return;}
            if(playlist){importRemote(url);}else{String[] types={"AUTO","HLS","DASH","PAGE","RTSP"};String t=types[type.getSelectedItemPosition()];if(Stream.rtsp(url))t="RTSP";else if(t.equals("RTSP")){address.setError("Use an rtsp:// URL");return;}else if(t.equals("AUTO"))t=Stream.infer(url,false);personal.add(new Stream(Stream.clean(title.getText().toString(),Uri.parse(url).getHost()),url,"TV","My stream","","","",t));store.write("personal",personal);rebuildCatalog();render();toast("Source saved");}d.dismiss();
        }));d.show();
    }
    void importRemote(String url){
        status.setText("Downloading playlist…");io.execute(()->{try{List<Stream> data=Playlist.parse(Net.read(url,Net.MAX_LIST),"My playlist",url,false);if(data.isEmpty())throw new IOException("No valid streams found");if(!store.write(cacheName(url),data))throw new IOException("Save failed");
                ui(()->{if(!playlistUrls.contains(url))playlistUrls.add(url);prefs.edit().putString("playlists",String.join("\n",playlistUrls)).apply();rebuildCatalog();mode.setSelection(11);search.setText("");render();status.setText(data.size()+" playlist streams imported");});
            }catch(Exception e){ui(()->{status.setText("Playlist import failed");toast(e.getMessage());});}});
    }
    void removeSource(){
        List<String> names=new ArrayList<>();for(int i=0;i<playlistUrls.size();i++)names.add("Playlist "+(i+1)+" • "+Uri.parse(playlistUrls.get(i)).getHost());for(Stream s:personal)names.add(s.name);
        if(names.isEmpty()){toast("No personal sources saved");return;}new AlertDialog.Builder(this).setTitle("Remove a personal source").setItems(names.toArray(new String[0]),(d,i)->{
            new AlertDialog.Builder(this).setMessage("Remove "+names.get(i)+"?").setNegativeButton("Cancel",null).setPositiveButton("Remove",(a,b)->{if(i<playlistUrls.size()){playlistUrls.remove(i);prefs.edit().putString("playlists",String.join("\n",playlistUrls)).apply();}else{personal.remove(i-playlistUrls.size());store.write("personal",personal);}rebuildCatalog();render();}).show();}).show();
    }
    void guideDialog(){EditText e=new EditText(this);e.setSingleLine();e.setHint("XMLTV URL (.xml or .xml.gz)");e.setText(prefs.getString("epg","https://www.tdtchannels.com/epg/TV.xml.gz"));new AlertDialog.Builder(this).setTitle("Load now & next guide").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Load",(d,i)->{String url=e.getText().toString().trim();if(!Stream.web(url)){toast("Invalid URL");return;}status.setText("Loading programme guide…");io.execute(()->{try{Map<String,String> g=Net.guide(url);ui(()->{guide.clear();guide.putAll(g);prefs.edit().putString("epg",url).apply();render();status.setText(g.size()+" programme listings • matched by TV guide ID");});}catch(Exception ex){ui(()->status.setText("Guide unavailable • "+ex.getMessage()));}});}).show();}
    void discoverySettings(){
        new AlertDialog.Builder(this).setTitle("Discovery mode").setSingleChoiceItems(
            new String[]{"Standard • curated lists and open-licence creator pages","Deep • include untested public creator pages and reported-offline radio"},broad()?1:0,(d,i)->{
                prefs.edit().putBoolean("broadDiscovery",i==1).apply();searchEpoch++;discover.setEnabled(true);discover.setText(i==1?"Deep search":"Discover");found.clear();render();d.dismiss();
            }).setNegativeButton("Cancel",null).show();
    }
    void more(){new AlertDialog.Builder(this).setTitle("My Live TV 1.1").setItems(new String[]{"Refresh directories","Check playing stream","Open playing link in browser","Help / about","Check for updates",batchChecking?"Stop batch check":"Check up to 15 visible / next results","Discovery mode"},(d,i)->{
        if(i==0)refresh(true);if(i==1){if(active!=null)check(Collections.singletonList(active));else toast("Choose a channel first");}
        if(i==2){if(active!=null)openPage(active);else toast("Choose a channel first");}
        if(i==3)new AlertDialog.Builder(this).setTitle("My Live TV").setMessage("Deep search includes untested public listings, not just confirmed working streams. Public creator links are labelled when rights are unverified and open the creator page. Web search opens an ordinary internet search. Use only authorised streams. Availability, accounts and location restrictions are set by the provider. Live TV licensing rules apply.\n\nHold a channel for alternate sources, stream checks and favourites. Official pages open in their own player. A reachable stream may still fail playback. Auto takes the best available quality; other choices cap the quality.\n\nThe app has no paid API or adverts of its own. Providers may show ads. No casting is included.").setPositiveButton("OK",null).show();
        if(i==4)updateDialog();if(i==5)checkVisible();if(i==6)discoverySettings();
    }).show();}
    void updateDialog(){EditText e=new EditText(this);e.setSingleLine();e.setHint("GitHub owner/repository");e.setText(prefs.getString("repo",""));new AlertDialog.Builder(this).setTitle("Check GitHub releases").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Open",(d,i)->{String repo=e.getText().toString().trim();if(!repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")){toast("Enter owner/repository");return;}prefs.edit().putString("repo",repo).apply();open("https://github.com/"+repo+"/releases");}).show();}
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null)return;
        if(req==93){ArrayList<String> words=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);if(words!=null&&!words.isEmpty()){search.setText(words.get(0));discover();}}
        if(req==94&&data.getData()!=null){
            Uri uri=data.getData();new AlertDialog.Builder(this).setTitle("Import your playlist").setMessage("Only import playlists you are authorised to use. Continue?").setNegativeButton("Cancel",null).setPositiveButton("Import",(d,i)->{
                status.setText("Importing file…");io.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("File unavailable");String text=new String(Net.bytes(in,Net.MAX_LIST,false),StandardCharsets.UTF_8);List<Stream> items=Playlist.parse(text,"My file",null,false);if(items.isEmpty())throw new IOException("No valid absolute stream URLs");ui(()->{LinkedHashSet<Stream> set=new LinkedHashSet<>(personal);set.addAll(items);personal.clear();personal.addAll(set);store.write("personal",personal);rebuildCatalog();mode.setSelection(11);search.setText("");render();status.setText(items.size()+" file streams imported");});}catch(Exception ex){ui(()->{status.setText("Import failed");toast(ex.getMessage());});}});
            }).show();
        }
    }
    void toast(String s){Toast.makeText(this,s==null?"Something went wrong":s,Toast.LENGTH_SHORT).show();}
    @Override public void onBackPressed(){if(fullScreen)toggleFull();else super.onBackPressed();}
    @Override protected void onStop(){super.onStop();if(player!=null)player.pause();}
    @Override protected void onDestroy(){closing=true;handler.removeCallbacksAndMessages(null);io.shutdownNow();if(player!=null){playerView.setPlayer(null);player.release();}super.onDestroy();}
}
