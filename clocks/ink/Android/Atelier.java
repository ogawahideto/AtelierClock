package art.hideto.inkclock;

import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import android.os.*;
import android.content.*;
import android.graphics.*;
import java.io.*;
import java.util.*;
import java.text.SimpleDateFormat;

public class Atelier extends WallpaperService {
 public Engine onCreateEngine(){return new Studio();}
 static final class Stroke {
  int color,n;
  float[] xy;Path reserve;
  Stroke(DataInputStream in)throws IOException{
   int count=in.readInt();
   if(count>0){
    reserve=new Path();
    for(int j=0;j<count;j++){
     float x=in.readFloat(),y=in.readFloat();
     if(j==0)reserve.moveTo(x,y);else reserve.lineTo(x,y);
    }
    reserve.close();
   }
   color=0xff000000|in.readInt();n=in.readInt();
   xy=new float[4*n];
   for(int i=0;i<xy.length;i++)xy[i]=in.readFloat();
  }
 }
 static final class Mark {
  Stroke s;float x,y;int start,end,done;
  Mark(Stroke a,float b,float c,int d){s=a;x=b;y=c;start=d+25;end=start+36+a.n;}
 }
 final class Studio extends Engine implements Runnable {
  final HandlerThread thread=new HandlerThread("InkClock",android.os.Process.THREAD_PRIORITY_BACKGROUND);
  Handler h;
  PowerManager power;
  volatile boolean visible,ready,alive=true;
  volatile int width,height;
  Stroke[][] data;
  Bitmap landscape,sheet,sign,old,fude;
  int[] slots=new int[4];int sheetCount;
  Canvas page;
  Paint pen=new Paint(3);
  float zoom;
  int w,H,total,lastW,lastH;
  long minute=-1,started;
  String previous="";
  ArrayList<Mark> work=new ArrayList<>();
  final BroadcastReceiver changes=new BroadcastReceiver(){
   public void onReceive(Context c,Intent i){refresh();}
  };
  public void onCreate(SurfaceHolder surface){
   super.onCreate(surface);
   setTouchEventsEnabled(false);
   power=getSystemService(PowerManager.class);
   thread.start();h=new Handler(thread.getLooper());
   IntentFilter f=new IntentFilter();
   for(String a:new String[]{Intent.ACTION_SCREEN_OFF,Intent.ACTION_SCREEN_ON,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,PowerManager.ACTION_POWER_SAVE_MODE_CHANGED})f.addAction(a);
   registerReceiver(changes,f);
  }
  boolean running(){return alive&&visible&&ready&&power.isInteractive();}
  void refresh(){
   if(h==null||!alive)return;
   h.removeCallbacksAndMessages(null);
   h.post(new Runnable(){public void run(){
    h.removeCallbacks(Studio.this);minute=-1;previous="";old=null;
    if(running())Studio.this.run();
    else{sheet=null;page=null;work.clear();}
   }});
  }
  public void onSurfaceChanged(SurfaceHolder s,int fmt,int x,int y){
   super.onSurfaceChanged(s,fmt,x,y);width=x;height=y;ready=x>0&&y>0;refresh();
  }
  public void onVisibilityChanged(boolean v){visible=v;refresh();}
  public void onSurfaceDestroyed(SurfaceHolder s){ready=false;refresh();super.onSurfaceDestroyed(s);}
  public void onDestroy(){
   alive=false;unregisterReceiver(changes);h.removeCallbacksAndMessages(null);thread.quitSafely();super.onDestroy();
  }
  Typeface script;
  boolean dayChanged;
  String numeral(int n){
   String digits="〇一二三四五六七八九";
   if(n>=100){
    String result="";
    for(char v:String.valueOf(n).toCharArray())result+=digits.charAt(v-'0');
    return result;
   }
   return n<10?digits.substring(n,n+1):(n>=20?numeral(n/10):"")+"十"+(n%10==0?"":numeral(n%10));
  }
  String dayLine(Date date){
   Calendar d=Calendar.getInstance(Locale.JAPAN);d.setTime(date);
   int y=d.get(Calendar.YEAR),m=d.get(Calendar.MONTH)+1;
   String year=y>2019||y==2019&&m>=5?"令和"+(y==2019?"元":numeral(y-2018)):numeral(y);
   return year+"年"+numeral(m)+"月"+numeral(d.get(Calendar.DAY_OF_MONTH))+"日　"+"日月火水木金土".charAt(d.get(Calendar.DAY_OF_WEEK)-1)+"曜日";
  }
  void load()throws IOException{
   script=Typeface.createFromAsset(getAssets(),"yuji.ttf");
   try(DataInputStream in=new DataInputStream(new BufferedInputStream(getAssets().open("paint.bin")))){
    data=new Stroke[40][];
    for(int i=0;i<40;i++){
     data[i]=new Stroke[in.readInt()];
     for(int j=0;j<data[i].length;j++)data[i][j]=new Stroke(in);
    }
   }
   try(InputStream in=getAssets().open("fuji.jpg")){landscape=BitmapFactory.decodeStream(in);}
   try(InputStream in=getAssets().open("fude.png")){fude=BitmapFactory.decodeStream(in);}
   try(InputStream in=getAssets().open("sign.png")){sign=BitmapFactory.decodeStream(in);}
  }
  void paper(Date date){
   lastW=width;lastH=height;
   float quality=Math.min(1,2160f/Math.max(lastW,lastH));
   w=Math.max(1,Math.round(lastW*quality));H=Math.max(1,Math.round(lastH*quality));
   if(sheet==null||sheet.getWidth()!=w||sheet.getHeight()!=H){
    sheet=Bitmap.createBitmap(w,H,Bitmap.Config.ARGB_8888);page=new Canvas(sheet);
   }
   boolean tall=H>w;
   zoom=Math.min(w/(tall?1060f:2280f),H/(tall?1800f:1190f));
   pen.reset();pen.setFlags(3);
   if(tall){
    int X=landscape.getWidth(),Y=landscape.getHeight(),a=Y/4,b=Y*2/3;
    int sky=w*a/X,lake=H-w*(Y-b)/X;
    page.drawBitmap(landscape,new Rect(0,0,X,a),new Rect(0,0,w,sky),pen);
    page.drawBitmap(landscape,new Rect(0,a,X,b),new Rect(0,sky,w,lake),pen);
    page.drawBitmap(landscape,new Rect(0,b,X,Y),new Rect(0,lake,w,H),pen);
   }else page.drawBitmap(landscape,null,new Rect(0,0,w,H),pen);
   pen.setColor(0xff393735);pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(script);
   String day=dayLine(date);
   pen.setTextSize(zoom*(tall?49:55));
   if(pen.measureText(day)>w*.87f)pen.setTextSize(pen.getTextSize()*w*.87f/pen.measureText(day));
   page.drawText(day,w*.5f,H*.5f-zoom*(tall?542:304),pen);
   float size=tall?.067f*w:Math.min(.05f*w,.09f*H);
   float right=w*(tall?.985f:.96f),top=H*(tall?.68f:.35f);
   page.drawBitmap(sign,null,new RectF(right-size,top,right,top+size*sign.getHeight()/sign.getWidth()),pen);
   pen.setColor(0xff252526);
   for(int j:new int[]{-1,1})page.drawCircle(w*.5f+(tall?j*29*zoom:0),H*.5f+(tall?0:(j*76+25)*zoom),zoom*(tall?9:20),pen);
  }
  void plan(long now){
   Date date=new Date(now);
   dayChanged=minute>=0&&!dayLine(new Date(minute*60000L)).equals(dayLine(date));
   sheetCount=0;
   if(previous.length()==4&&!power.isPowerSaveMode()&&lastW==width&&lastH==height){
    old=sheet;sheet=null;
   }else old=null;
   paper(date);
   String time=new SimpleDateFormat("HHmm",Locale.UK).format(date);
   Calendar cal=Calendar.getInstance();cal.setTime(date);
   int day=cal.get(Calendar.DAY_OF_YEAR),hour=cal.get(Calendar.HOUR_OF_DAY),m=cal.get(Calendar.MINUTE);
   int[] styles={day,day+hour/10+1,day+hour+2,day+hour*6+m/10+3};
   boolean tall=H>w;
   total=0;work.clear();
   for(int i=0;i<4;i++){
    int used=0;
    for(int j=0;j<i;j++)if(time.charAt(j)==time.charAt(i))used|=1<<styles[j];
    styles[i]%=4;while((used&(1<<styles[i]))!=0)styles[i]=(styles[i]+1)%4;
    float x=w*.5f+zoom*(tall?(i%2==0?-398:43):new int[]{-859,-447,92,504}[i]);
    float y=H*.5f+zoom*(tall?(i<2?-467:34):-195);
    if(old!=null&&previous.charAt(i)!=time.charAt(i))slots[sheetCount++]=i;
    Stroke[] art=data[styles[i]*10+time.charAt(i)-48];
    for(Stroke s:art){
     Mark mark=new Mark(s,x,y,total);
     if(previous.length()==4&&previous.charAt(i)==time.charAt(i))paint(mark,s.n-1);
     else{work.add(mark);total=mark.end;}
    }
   }
   previous=time;minute=now/60000;started=SystemClock.uptimeMillis();
  }
  final Path ribbon=new Path();
  void paint(Mark m,int stop){
   if(stop<=m.done)return;
   float[] a=m.s.xy;
   page.save();page.translate(m.x,m.y);page.scale(zoom,zoom);
   if(m.s.reserve!=null)page.clipOutPath(m.s.reserve);
   pen.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DARKEN));
   pen.setStyle(Paint.Style.FILL);
   for(int band=-1;band<12;band++){
    float offset=band<0?-1:band/6f-1;
    ribbon.rewind();
    for(int side=0;side<2;side++){
     for(int t=m.done;t<=stop;t++){
      int k=4*(side==0?t:stop-t+m.done);
      float r=a[k+2]*(offset+side*(band<0?2.18f:.15f)+.047f*(float)Math.sin(k*3.1+band));
      float x=a[k]-(float)Math.sin(a[k+3])*r,y=a[k+1]+(float)Math.cos(a[k+3])*r;
      if(side==0&&t==m.done)ribbon.moveTo(x,y);else ribbon.lineTo(x,y);
     }
    }
    ribbon.close();
    pen.setColor(m.s.color);pen.setAlpha(band<0?103:band%3==0?65:band<6?185:98);
    page.drawPath(ribbon,pen);
   }
   pen.setXfermode(null);pen.setAlpha(255);page.restore();m.done=stop;
  }
  void brush(Canvas c,Mark m){
   int k=m.done*4;float[] a=m.s.xy;
   c.save();c.translate(m.x+a[k]*zoom,m.y+a[k+1]*zoom);c.scale(zoom,zoom);
   float heading=a[k+3];
   c.rotate((float)Math.toDegrees(heading+.24*Math.sin(heading+1.1)-.006)-90);
   pen.setShader(null);pen.setAlpha(255);pen.setFilterBitmap(true);
   c.drawBitmap(fude,null,new RectF(-30,-8f/3,30,390-8f/3),pen);
   c.restore();
  }
  void pasteSheet(Canvas c,float x,float y,float width,float height,float u){
   u=Math.min(1,Math.max(0,u));
   u=u*u*(3-2*u);
   float lift=(float)Math.sin(Math.PI*u),edge=y+height*u,bow=Math.min(18*zoom,height*.12f)*lift;
   Path line=new Path();
   line.moveTo(x,edge);line.quadTo(x+width*.57f,edge+bow,x+width,edge-bow*.34f);
   Path exposed=new Path(line);
   exposed.lineTo(x+width,y+height);exposed.lineTo(x,y+height);exposed.close();
   c.save();c.clipPath(exposed);c.drawBitmap(old,0,0,null);c.restore();
   if(lift<=0)return;
   line.lineTo(x+width,y);line.lineTo(x,y);line.close();
   Paint fresh=new Paint(Paint.ANTI_ALIAS_FLAG);
   fresh.setColor(0xfffff5d9);fresh.setAlpha((int)(170*lift));
   fresh.setShadowLayer(12*zoom,0,7*zoom,0x88432809);
   c.drawPath(line,fresh);
   fresh.clearShadowLayer();fresh.setStyle(Paint.Style.STROKE);
   fresh.setColor(0xff997b49);fresh.setAlpha((int)(56*lift));fresh.setStrokeWidth(1.6f*zoom);
   c.drawPath(line,fresh);
  }
  void pasteSheets(Canvas c,float progress){
   boolean tall=H>w;
   float pass=progress*(1+.16f*(sheetCount-1));
   if(dayChanged){
    float half=Math.min(.46f*w,550*zoom);
    pasteSheet(c,w*.5f-half,H*.5f-zoom*(tall?604:366),2*half,80*zoom,pass);
   }
   for(int j=0;j<sheetCount;j++){
    int i=slots[j];
    float x=w*.5f+zoom*(tall?(i%2==0?-398:43):new int[]{-859,-447,92,504}[i]);
    float y=H*.5f+zoom*(tall?(i<2?-467:34):-195);
    pasteSheet(c,x-11*zoom,y-51*zoom,376*zoom,530*zoom,pass-.16f*j);
   }
  }
  public void run(){
   if(!running())return;
   try{if(data==null)load();}catch(IOException e){android.util.Log.e("InkClock","assets",e);return;}
   long now=System.currentTimeMillis();
   if(now/60000!=minute||lastW!=width||lastH!=height)plan(now);
   float progress=power.isPowerSaveMode()?1:Math.min(1,(SystemClock.uptimeMillis()-started)/10000f);
   float pasteDuration=.09f*sheetCount;
   boolean pasting=old!=null&&progress<pasteDuration;
   if(!pasting)old=null;
   int cursor=progress==1?total:(int)(Math.max(0,(progress-pasteDuration)/(1-pasteDuration))*total);
   Mark active=null;
   for(Mark mark:work){
    if(cursor<mark.start)break;
    int end=mark.s.n-1;
    if(cursor<mark.end){active=mark;end=(int)(end*((cursor-mark.start)/(float)(mark.end-mark.start)));}
    paint(mark,end);
    if(active!=null)break;
   }
   if(!running())return;
   SurfaceHolder holder=getSurfaceHolder();
   Canvas c=null;
   try{
    c=holder.lockCanvas();
    if(c!=null){
     c.save();c.scale(c.getWidth()/(float)w,c.getHeight()/(float)H);
     c.drawBitmap(sheet,0,0,null);if(pasting)pasteSheets(c,progress/pasteDuration);else if(active!=null)brush(c,active);
     c.restore();
    }
   }finally{if(c!=null)holder.unlockCanvasAndPost(c);}
   if(running()){
    long delay=60000-System.currentTimeMillis()%60000;
    if(minute!=System.currentTimeMillis()/60000)delay=1;
    h.removeCallbacks(this);
    h.postDelayed(this,progress<1||c==null?Math.min(55,delay):delay);
   }
  }
 }
}
